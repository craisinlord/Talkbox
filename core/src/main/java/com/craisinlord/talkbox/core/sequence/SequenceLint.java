package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.behavior.load.BehaviorLint;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class SequenceLint {
    public static final double MAX_SIZE = 0.5;

    private SequenceLint() {}

    public static void check(SequenceDefinition sequence, Timeline timeline, ContentSet content, ParseContext ctx) {
        if (sequence.letterboxSize() < 0 || sequence.letterboxSize() > MAX_SIZE) {
            ctx.at("letterbox").warn("Letterbox size should be between 0 and " + MAX_SIZE + " of the screen height");
        }
        for (Map.Entry<String, TbId> entry : sequence.participants().entrySet()) {
            if (content != null && content.npc(entry.getValue()).isEmpty()) {
                SequenceActor actor = sequence.actors().get(entry.getKey());
                if (actor != null) {
                    ctx.at("actors").at(entry.getKey()).at(actor.kind().key()).error("Unknown NPC '" + entry.getValue() + "'");
                } else {
                    ctx.at("participants").at(entry.getKey()).warn("Unknown NPC '" + entry.getValue() + "'");
                }
            }
        }
        for (SequenceActor actor : sequence.actors().values()) {
            ParseContext at = ctx.at("actors").at(actor.alias());
            String disguised = actor.posed() && content != null ? poseless(sequence, content, actor.alias()) : null;
            if (disguised != null) {
                at.at(actor.seated() ? "seat" : "pose").warn("This NPC has no poses (" + disguised + "); it stands"
                        + (actor.seated() ? " at the seat" : ""));
            }
            for (Anchor anchor : new Anchor[] {actor.at(), actor.lookAt()}) {
                if (anchor.kind() == Anchor.Kind.PARTICIPANT && !sequence.participants().containsKey(anchor.participant())) {
                    at.error("Unknown participant '" + anchor.participant() + "'");
                } else if (anchor.kind() == Anchor.Kind.PARTICIPANT && sequence.actors().containsKey(anchor.participant())
                        && !before(sequence, anchor.participant(), actor.alias())) {
                    at.error("'" + anchor.participant() + "' is placed after this actor; list it earlier under \"actors\"");
                }
            }
        }
        List<String> aliases = new ArrayList<>(sequence.participants().keySet());
        for (Track track : sequence.tracks()) {
            for (int i = 0; i < track.steps().size(); i++) {
                Step step = track.steps().get(i);
                ParseContext at = ctx.at("tracks").at(track.name()).at(i);
                if (step.action() instanceof StepAction.Dialogue opening && content != null) {
                    Optional<DialogueDefinition> dialogue = content.dialogue(opening.dialogue());
                    if (dialogue.isEmpty()) {
                        at.at("dialogue").error("Unknown dialogue '" + opening.dialogue() + "'");
                    } else if (opening.node() != null && dialogue.get().node(opening.node()).isEmpty()) {
                        at.at("node").error("Dialogue '" + opening.dialogue() + "' has no node '" + opening.node() + "'");
                    }
                }
                if (step.action() instanceof StepAction.NpcPose posing && content != null) {
                    String poseless = poseless(sequence, content, posing.participant());
                    if (poseless != null) {
                        at.at("pose").warn("This NPC has no poses (" + poseless + "); the step does nothing");
                    }
                }
                if (content != null) {
                    lintMount(sequence, content, step.action(), at);
                }
                for (String alias : participantsOf(step.action())) {
                    if (!sequence.participants().containsKey(alias)) {
                        String suggestion = Suggestions.closest(alias, aliases);
                        at.error("Unknown participant '" + alias + "'" + (suggestion == null ? "" : " (did you mean '" + suggestion + "'?)")
                                + "; declare it under \"participants\" or \"actors\"");
                    }
                }
            }
        }
        for (Timeline.Issue issue : timeline.issues()) {
            ParseContext at = ctx.at("tracks").at(sequence.tracks().get(issue.track()).name());
            if (issue.step() >= 0) {
                at = at.at(issue.step());
            }
            switch (issue.severity()) {
                case ERROR:
                    at.error(issue.message());
                    break;
                case WARNING:
                    at.warn(issue.message());
                    break;
                default:
                    at.info(issue.message());
                    break;
            }
        }
    }

    private static void lintMount(SequenceDefinition sequence, ContentSet content, StepAction action, ParseContext at) {
        if (action instanceof StepAction.NpcMount mounting && mounting.mount() == null && !ownMount(sequence, content, mounting.participant())) {
            at.error("This NPC has no \"mount\" in its file or actor entry; give the step a \"mount\"");
            return;
        }
        String rider = action instanceof StepAction.NpcFly flying ? flying.participant()
                : action instanceof StepAction.NpcCircle circling ? circling.participant()
                : action instanceof StepAction.NpcDismount dismounting ? dismounting.participant()
                : null;
        if (rider != null && sequence.participants().containsKey(rider) && !ownMount(sequence, content, rider) && !mountedBySteps(sequence, rider)) {
            at.warn("'" + rider + "' has no mount: no \"mount\" in its NPC file or actor entry, and no npc_mount step");
        }
    }

    private static boolean ownMount(SequenceDefinition sequence, ContentSet content, String alias) {
        SequenceActor actor = sequence.actors().get(alias);
        if (actor != null && actor.mount() != null) {
            return true;
        }
        TbId npc = sequence.participants().get(alias);
        return npc != null && content.npc(npc).map(definition -> definition.abilities().mount() != null).orElse(false);
    }

    private static boolean mountedBySteps(SequenceDefinition sequence, String alias) {
        for (Track track : sequence.tracks()) {
            for (Step step : track.steps()) {
                if (step.action() instanceof StepAction.NpcMount mounting && mounting.participant().equals(alias)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String poseless(SequenceDefinition sequence, ContentSet content, String alias) {
        TbId npc = sequence.participants().get(alias);
        if (npc == null) {
            return null;
        }
        boolean actor = sequence.actors().containsKey(alias);
        return content.npc(npc).map(definition -> actor ? BehaviorLint.disguisedAs(definition) : BehaviorLint.poselessBody(definition)).orElse(null);
    }

    private static boolean before(SequenceDefinition sequence, String first, String second) {
        for (String alias : sequence.actors().keySet()) {
            if (alias.equals(first)) {
                return true;
            }
            if (alias.equals(second)) {
                return false;
            }
        }
        return false;
    }

    public static List<String> participantsOf(StepAction action) {
        Set<String> names = new LinkedHashSet<>();
        action.references(new StepAction.References() {
            @Override
            public void participant(String alias) {
                names.add(alias);
            }

            @Override
            public void anchor(Anchor anchor) {
                if (anchor != null && anchor.kind() == Anchor.Kind.PARTICIPANT) {
                    names.add(anchor.participant());
                }
            }
        });
        return List.copyOf(names);
    }
}
