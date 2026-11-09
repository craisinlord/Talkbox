package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.JsonFields;
import com.craisinlord.talkbox.core.api.sequence.SequenceStep;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepContext;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepFields;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepParser;
import com.craisinlord.talkbox.core.api.sequence.StepPosition;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.SequenceParser;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

public final class AddonStep {
    public static final String IF_MISSING = "if_missing";
    private static final String SKIP = "skip";
    private static final String TIMEOUT = "timeout";
    private static final String TYPE = "type";
    private static final Set<String> OWN_FIELDS = Set.of(TYPE, "at", "async", TIMEOUT, IF_MISSING);

    private AddonStep() {}

    public static StepAction parse(TbId type, JsonObject json, ParseContext ctx) throws ContentException {
        boolean skipMissing = skipsWhenMissing(json, ctx);
        double timeout = JsonFields.optDouble(json, TIMEOUT, 0, ctx);
        if (!(timeout >= 0) || Double.isInfinite(timeout)) {
            throw ctx.at(TIMEOUT).fail("Must be 0 (no timeout) or a number of seconds");
        }
        Optional<SequenceStepParser> parser = AddonTypes.SEQUENCE_STEPS.get(type);
        if (parser.isEmpty()) {
            if (!skipMissing) {
                throw ctx.at(TYPE).fail("Unknown step type '" + type + "'; is the mod '" + type.namespace() + "' installed? (\""
                        + IF_MISSING + "\": \"" + SKIP + "\" leaves the step out without it)");
            }
            ctx.at(TYPE).info("Step type '" + type + "' is not available; the step is left out");
            return new StepAction.Wait(0, null, 0);
        }
        Fields fields = new Fields(json, ctx);
        SequenceStep logic;
        double duration;
        boolean waits;
        try {
            logic = AddonLogic.parsed(type, parser.get().parse(fields), ctx);
            waits = logic.waits();
            duration = waits ? 0 : logic.durationSeconds();
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.SEQUENCE_STEP, type, e);
            throw ctx.fail("The step type " + type + " of the mod '" + type.namespace() + "' could not read this step: " + e);
        }
        if (!(duration >= 0) || Double.isInfinite(duration)) {
            throw ctx.fail("The step type " + type + " of the mod '" + type.namespace() + "' gave the duration " + duration);
        }
        if (!waits && timeout > 0) {
            ctx.at(TIMEOUT).warn("\"" + TIMEOUT + "\" has no effect on a step that does not wait");
        }
        return new StepAction.Addon(type, logic, duration, waits, timeout, fields.participants, fields.positions);
    }

    private static boolean skipsWhenMissing(JsonObject json, ParseContext ctx) throws ContentException {
        if (!JsonFields.has(json, IF_MISSING)) {
            return false;
        }
        if (!SKIP.equals(JsonFields.requireToken(json, IF_MISSING, ctx))) {
            throw ctx.at(IF_MISSING).fail("Expected \"" + SKIP + "\"");
        }
        return true;
    }

    public static boolean start(StepAction.Addon step, Run run) {
        return call(step, () -> step.logic().start(run.context(step)));
    }

    public static boolean tick(StepAction.Addon step, Run run) {
        return call(step, () -> step.logic().tick(run.context(step)));
    }

    public static void skipped(StepAction.Addon step, Run run) {
        call(step, () -> step.logic().skipped(run.context(step)));
    }

    public static void cancelled(StepAction.Addon step, Run run) {
        call(step, () -> step.logic().cancelled(run.context(step)));
    }

    public static boolean isFinished(StepAction.Addon step, Run run) {
        boolean[] finished = {true};
        call(step, () -> finished[0] = step.logic().isFinished(run.context(step)));
        return finished[0];
    }

    private static boolean call(StepAction.Addon step, Runnable body) {
        try {
            body.run();
            return true;
        } catch (RuntimeException | LinkageError e) {
            AddonErrors.report(AddonErrors.SEQUENCE_STEP, step.kind(), e);
            return false;
        }
    }

    public record Run(UUID id, TbId sequence, ActionContext actions, double elapsed, Map<String, NpcHandle> cast,
            Function<Anchor, Optional<Vec3>> positions) {
        private SequenceStepContext context(StepAction.Addon step) {
            return new Context(step, this);
        }
    }

    private static final class Context extends AddonContext.Acting implements SequenceStepContext {
        private final StepAction.Addon step;
        private final Run run;

        private Context(StepAction.Addon step, Run run) {
            super(run.actions());
            this.step = step;
            this.run = run;
        }

        @Override
        public UUID run() {
            return run.id();
        }

        @Override
        public TbId sequence() {
            return run.sequence();
        }

        @Override
        public double elapsedSeconds() {
            return run.elapsed();
        }

        @Override
        public Optional<TbId> participant(String field) {
            return handle(field).map(NpcHandle::npc);
        }

        @Override
        public Optional<UUID> participantEntity(String field) {
            return handle(field).filter(npc -> npc.kind() == NpcHandle.Kind.ENTITY).flatMap(npc -> uuid(npc.handle()));
        }

        @Override
        public Optional<StepPosition> position(String field) {
            Anchor anchor = step.positions().get(field);
            return anchor == null ? Optional.empty() : run.positions().apply(anchor).map(at -> new StepPosition(at.x(), at.y(), at.z()));
        }

        private Optional<NpcHandle> handle(String field) {
            String alias = step.participants().get(field);
            return alias == null ? Optional.empty() : Optional.ofNullable(run.cast().get(alias));
        }

        private static Optional<UUID> uuid(String text) {
            try {
                return Optional.of(UUID.fromString(text));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
    }

    private static final class Fields implements SequenceStepFields {
        private final JsonObject json;
        private final ParseContext ctx;
        private final Map<String, String> participants = new LinkedHashMap<>();
        private final Map<String, Anchor> positions = new LinkedHashMap<>();

        private Fields(JsonObject json, ParseContext ctx) {
            this.json = json;
            this.ctx = ctx;
        }

        @Override
        public JsonObject json() {
            JsonObject copy = json.deepCopy();
            for (String field : OWN_FIELDS) {
                if (!field.equals(TYPE)) {
                    copy.remove(field);
                }
            }
            return copy;
        }

        @Override
        public ParseContext context() {
            return ctx;
        }

        @Override
        public void requireParticipant(String field) throws ContentException {
            require(field, optionalParticipant(field));
        }

        @Override
        public boolean optionalParticipant(String field) throws ContentException {
            JsonElement value = value(field);
            if (value != null) {
                participants.put(field, SequenceParser.participant(value, ctx.at(field)));
            }
            return value != null;
        }

        @Override
        public void requirePosition(String field) throws ContentException {
            require(field, optionalPosition(field));
        }

        @Override
        public boolean optionalPosition(String field) throws ContentException {
            JsonElement value = value(field);
            if (value != null) {
                positions.put(field, SequenceParser.anchor(value, ctx.at(field), false));
            }
            return value != null;
        }

        private void require(String field, boolean present) throws ContentException {
            if (!present) {
                throw ctx.at(field).fail("Missing required field '" + field + "'");
            }
        }

        private JsonElement value(String field) throws ContentException {
            if (OWN_FIELDS.contains(field)) {
                throw ctx.fail("'" + field + "' is read by Talkbox and cannot be a field of the step");
            }
            return JsonFields.has(json, field) ? json.get(field) : null;
        }
    }
}
