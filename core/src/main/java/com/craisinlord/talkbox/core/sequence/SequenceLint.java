package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Step;
import com.craisinlord.talkbox.core.sequence.SequenceDefinition.Track;
import com.craisinlord.talkbox.core.sequence.timeline.Timeline;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
                ctx.at("participants").at(entry.getKey()).warn("Unknown NPC '" + entry.getValue() + "'");
            }
        }
        List<String> aliases = new ArrayList<>(sequence.participants().keySet());
        for (Track track : sequence.tracks()) {
            for (int i = 0; i < track.steps().size(); i++) {
                Step step = track.steps().get(i);
                ParseContext at = ctx.at("tracks").at(track.name()).at(i);
                for (String alias : participantsOf(step.action())) {
                    if (!sequence.participants().containsKey(alias)) {
                        String suggestion = Suggestions.closest(alias, aliases);
                        at.error("Unknown participant '" + alias + "'" + (suggestion == null ? "" : " (did you mean '" + suggestion + "'?)")
                                + "; declare it under \"participants\"");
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
