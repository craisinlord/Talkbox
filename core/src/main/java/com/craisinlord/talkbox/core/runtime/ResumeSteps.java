package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.runtime.resume.ResumePosition;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ResumeSteps {
    private ResumeSteps() {}

    static Optional<List<Step>> exact(DialogueDefinition dialogue, Node node, ResumePosition position) {
        List<Step> steps = new ArrayList<>();
        if (node instanceof Node.Lines lines) {
            return lines(dialogue, lines, position);
        }
        if (node instanceof Node.Choices choices) {
            Optional<Choice> picked = choices.choices().stream().filter(choice -> choice.key().equals(position.choice())).findFirst();
            if (picked.isPresent()) {
                steps.add(new Step.Go(dialogue.id(), picked.get().target()));
                actions(steps, picked.get().actions(), position.choiceActions());
            } else {
                steps.add(new Step.Present(dialogue, choices));
                actions(steps, choices.actions(), position.nodeActions());
            }
            return Optional.of(steps);
        }
        if (node instanceof Node.ActionNode action) {
            steps.add(new Step.Go(dialogue.id(), action.then()));
            actions(steps, action.actions(), position.nodeActions());
            return Optional.of(steps);
        }
        if (node instanceof Node.Gift gift) {
            steps.add(new Step.Go(dialogue.id(), gift.then()));
            return Optional.of(steps);
        }
        if (node instanceof Node.Call call) {
            steps.add(new Step.Go(dialogue.id(), new Target.Dialogue(call.dialogue(), call.node())));
            return Optional.of(steps);
        }
        return Optional.empty();
    }

    private static Optional<List<Step>> lines(DialogueDefinition dialogue, Node.Lines node, ResumePosition position) {
        List<Step> steps = new ArrayList<>();
        steps.add(new Step.Go(dialogue.id(), node.then()));
        actions(steps, node.actions(), position.nodeActions());
        if (position.nodeActions() > 0) {
            return Optional.of(steps);
        }
        int index = index(node.lines(), position.line());
        if (index < 0) {
            return Optional.empty();
        }
        if (node.mode() == Node.LineMode.ALL) {
            for (int i = node.lines().size() - 1; i > index; i--) {
                steps.add(new Step.Show(dialogue, node.id(), node.lines().get(i), false));
            }
        }
        steps.add(new Step.Show(dialogue, node.id(), node.lines().get(index), true, position.lineActions(), ranCues(node.lines().get(index), position)));
        return Optional.of(steps);
    }

    private static List<String> ranCues(Line line, ResumePosition position) {
        return position.ranCues().isEmpty() ? LineCues.first(line.cues(), position.lineCues()) : position.ranCues();
    }

    private static int index(List<Line> lines, String key) {
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).key().equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private static void actions(List<Step> steps, List<Action> actions, int next) {
        if (next < actions.size()) {
            steps.add(new Step.Run(actions, next));
        }
    }
}
