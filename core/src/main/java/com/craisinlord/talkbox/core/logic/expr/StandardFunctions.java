package com.craisinlord.talkbox.core.logic.expr;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.construct.BuildStatus;
import com.craisinlord.talkbox.core.logic.EvalContext;
import com.craisinlord.talkbox.core.relationship.Tier;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;

final class StandardFunctions {
    private StandardFunctions() {}

    static void install(FunctionRegistry r) {
        r.registerWithReference("flag", 1, 1, (ctx, a) -> Value.of(variable(ctx, a[0]).asBoolean()));
        r.registerWithReference("var", 1, 1, StandardFunctions::variable);
        r.register("items", 1, 1, (ctx, a) -> Value.of(countItems(ctx, a[0])));
        r.register("has_item", 1, 2, (ctx, a) -> Value.of(countItems(ctx, a[0]) >= (a.length > 1 ? a[1].asNumber() : 1)));
        r.register("met", 0, 0, (ctx, a) -> Value.of(ctx.npcId().map(npc -> ctx.memory().hasMet(npc)).orElse(false)));
        r.register("times_talked", 0, 0, (ctx, a) -> Value.of(ctx.npcId().map(npc -> ctx.memory().timesTalked(npc)).orElse(0)));
        r.register("seen", 1, 2, (ctx, a) -> Value.of(seen(ctx, a)));
        r.register("visits", 1, 2, (ctx, a) -> Value.of(visits(ctx, a)));
        r.register("chose", 1, 1, (ctx, a) -> Value.of(ctx.memory().choiceTaken(ContextRefs.choice(ctx, a[0].asString()))));
        r.register("advancement", 1, 1, (ctx, a) -> Value.of(id(a[0], ContextRefs.MINECRAFT).map(id -> ctx.world().hasAdvancement(id)).orElse(false)));
        r.register("kills", 1, 1, (ctx, a) -> Value.of(kills(a[0], ctx)));
        r.register("score", 1, 1, (ctx, a) -> score(ctx, a[0]));
        r.register("day", 0, 0, (ctx, a) -> Value.of(ctx.world().day()));
        r.register("time", 0, 0, (ctx, a) -> Value.of(ContextRefs.timeOfDay(ctx)));
        r.register("dimension", 0, 0, (ctx, a) -> Value.of(String.valueOf(ctx.world().dimension())));
        r.register("biome", 0, 0, (ctx, a) -> Value.of(String.valueOf(ctx.world().biome())));
        r.register("raining", 0, 0, (ctx, a) -> Value.of(ctx.world().isRaining()));
        r.register("thundering", 0, 0, (ctx, a) -> Value.of(ctx.world().isThundering()));
        r.register("xp_level", 0, 0, (ctx, a) -> Value.of(ctx.world().experienceLevel()));
        r.register("distance", 0, 0, (ctx, a) -> Value.of(ctx.world().distanceToNpc()));
        r.register("random", 0, 0, (ctx, a) -> Value.of(ctx.random().nextDouble()));
        r.register("npc_activity", 0, 0, (ctx, a) -> Value.of(ctx.npcStatus().map(status -> status.activity()).orElse("")));
        r.register("schedule_block", 0, 0, (ctx, a) -> Value.of(ctx.npcStatus().map(status -> status.block() == null ? "" : status.block()).orElse("")));
        r.register("affinity", 0, 1, (ctx, a) -> Value.of(npcArg(ctx, a).map(npc -> ctx.relationships().affinity(npc)).orElse(0.0)));
        r.register("affinity_tier", 0, 1, (ctx, a) -> Value.of(npcArg(ctx, a).flatMap(npc -> ctx.relationships().tier(npc)).map(Tier::id).orElse("")));
        r.register("reputation", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).map(f -> ctx.relationships().reputation(f)).orElse(0.0)));
        r.register("reputation_tier", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).flatMap(f -> ctx.relationships().reputationTier(f)).map(Tier::id).orElse("")));
        r.register("gifted_today", 0, 1, (ctx, a) -> Value.of(npcArg(ctx, a).map(npc -> ctx.relationships().giftedToday(npc)).orElse(false)));
        r.register("quest", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).map(q -> ctx.quests().state(q).serializedName()).orElse("")));
        r.register("stage", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).flatMap(q -> ctx.quests().currentStage(q)).orElse("")));
        r.register("quest_completions", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).map(q -> ctx.quests().timesCompleted(q)).orElse(0)));
        r.register("quest_time_left", 1, 1, (ctx, a) -> Value.of(id(a[0], ctx).map(q -> secondsLeft(ctx, q)).orElse(-1L)));
        r.register("build_state", 1, 1, (ctx, a) -> Value.of(build(ctx, a).state().serializedName()));
        r.register("build_percent", 1, 1, (ctx, a) -> Value.of(build(ctx, a).percent()));
        r.register("build_stage", 1, 1, (ctx, a) -> Value.of(build(ctx, a).step()));
        r.register("build_missing", 1, 1, (ctx, a) -> Value.of(build(ctx, a).missingItems()));
        r.register("mod", 1, 1, (ctx, a) -> Value.of(ctx.world().isModLoaded(a[0].asString())));
        r.register("min", 2, 2, (ctx, a) -> Value.of(Math.min(a[0].asNumber(), a[1].asNumber())));
        r.register("max", 2, 2, (ctx, a) -> Value.of(Math.max(a[0].asNumber(), a[1].asNumber())));
        r.register("abs", 1, 1, (ctx, a) -> Value.of(Math.abs(a[0].asNumber())));
        r.register("floor", 1, 1, (ctx, a) -> Value.of(Math.floor(a[0].asNumber())));
    }

    private static BuildStatus build(EvalContext ctx, Value[] args) {
        return id(args[0], ctx).map(id -> ctx.buildView().status(id, null)).orElse(BuildStatus.NOT_STARTED);
    }

    private static long secondsLeft(EvalContext ctx, TbId quest) {
        OptionalLong left = ctx.quests().timeLeftMillis(quest);
        return left.isPresent() ? (left.getAsLong() + 999) / 1000 : -1L;
    }

    private static Value variable(EvalContext ctx, Value[] args) {
        return variable(ctx, args[0]);
    }

    private static Value variable(EvalContext ctx, Value ref) {
        String text = ref.asString();
        if (!VariableRef.isValidName(text)) {
            return Value.ZERO;
        }
        return ctx.variables().get(VariableRef.parse(text, VariableScope.PLAYER));
    }

    private static int countItems(EvalContext ctx, Value item) {
        String text = item.asString().trim();
        if (text.isEmpty()) {
            return 0;
        }
        try {
            return ctx.world().countItems(ItemMatcher.parse(text, ContextRefs.MINECRAFT));
        } catch (IllegalArgumentException e) {
            return 0;
        }
    }

    private static boolean seen(EvalContext ctx, Value[] args) {
        Optional<TbId> dialogue = args.length > 1 ? id(args[0], ctx) : ctx.dialogueId();
        String node = args[args.length - 1].asString();
        return dialogue.map(d -> ctx.memory().seenNode(d, node)).orElse(false);
    }

    private static int visits(EvalContext ctx, Value[] args) {
        Optional<TbId> dialogue = args.length > 1 ? id(args[0], ctx) : ctx.dialogueId();
        String node = args[args.length - 1].asString();
        return dialogue.map(d -> ctx.memory().nodeVisits(d, node)).orElse(0);
    }

    private static Value score(EvalContext ctx, Value objective) {
        OptionalInt score = ctx.world().score(objective.asString());
        return score.isPresent() ? Value.of(score.getAsInt()) : Value.ZERO;
    }

    private static int kills(Value value, EvalContext ctx) {
        String text = value.asString().trim();
        if (text.startsWith("#")) {
            return id(Value.of(text.substring(1)), ContextRefs.MINECRAFT).map(tag -> ctx.world().killCountForTag(tag)).orElse(0);
        }
        return id(value, ContextRefs.MINECRAFT).map(id -> ctx.world().killCount(id)).orElse(0);
    }

    private static Optional<TbId> npcArg(EvalContext ctx, Value[] args) {
        return args.length > 0 ? id(args[0], ctx) : ctx.npcId();
    }

    private static Optional<TbId> id(Value value, EvalContext ctx) {
        String namespace = ctx.dialogueId().map(TbId::namespace).orElse(TbId.DEFAULT_NAMESPACE);
        return id(value, namespace);
    }

    private static Optional<TbId> id(Value value, String defaultNamespace) {
        return Optional.ofNullable(TbId.tryParse(value.asString().trim(), defaultNamespace));
    }
}
