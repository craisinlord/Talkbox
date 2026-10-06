package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import java.util.List;

sealed interface Step {
    record Go(TbId dialogue, Target target) implements Step {}

    record Enter(TbId dialogue, String node) implements Step {}

    record Select(TbId dialogue) implements Step {}

    record Show(DialogueDefinition dialogue, String node, Line line, boolean checked, int firstAction, List<String> ranCues) implements Step {
        Show(DialogueDefinition dialogue, String node, Line line, boolean checked) {
            this(dialogue, node, line, checked, 0, List.of());
        }
    }

    record Restore(ResumePoint point) implements Step {}

    record AwaitAdvance() implements Step {}

    record Run(List<Action> actions, int index) implements Step {}

    record Present(DialogueDefinition dialogue, Node.Choices node) implements Step {}
}
