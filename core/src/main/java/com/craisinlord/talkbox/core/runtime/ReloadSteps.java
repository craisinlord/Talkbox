package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.runtime.resume.ResumePosition;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

final class ReloadSteps {
    private ReloadSteps() {}

    static boolean awaitsAdvance(Collection<Step> steps) {
        return steps.stream().anyMatch(step -> step instanceof Step.AwaitAdvance);
    }

    static boolean hasBridge(Collection<Step> steps) {
        return steps.stream().anyMatch(step -> step instanceof Step.Show show && show.node().equals(ResumeSettings.BRIDGE_NODE));
    }

    static List<Step> lines(DialogueDefinition dialogue, Node.Lines before, Node.Lines now, ResumePosition at, Collection<Step> steps) {
        List<Step> result = new ArrayList<>();
        result.add(new Step.Go(dialogue.id(), now.then()));
        actions(result, now.actions(), at.nodeActions());
        if (at.nodeActions() > 0) {
            return result;
        }
        if (at.line() == null) {
            unshown(dialogue, before, now, steps, result);
            return result;
        }
        int index = keys(now.lines()).indexOf(at.line());
        if (now.mode() == Node.LineMode.ALL) {
            following(dialogue, now, index, result);
        }
        if (awaitsAdvance(steps)) {
            result.add(new Step.AwaitAdvance());
            actions(result, now.lines().get(index).actions(), at.lineActions());
        }
        return result;
    }

    static List<Step> picked(DialogueDefinition dialogue, Choice choice, ResumePosition at) {
        List<Step> result = new ArrayList<>();
        result.add(new Step.Go(dialogue.id(), choice.target()));
        actions(result, choice.actions(), at.choiceActions());
        return result;
    }

    static List<Step> menu(DialogueDefinition dialogue, Node.Choices choices, ResumePosition at) {
        List<Step> result = new ArrayList<>();
        result.add(new Step.Present(dialogue, choices));
        actions(result, choices.actions(), at.nodeActions());
        return result;
    }

    static List<Step> action(DialogueDefinition dialogue, Node.ActionNode node, ResumePosition at) {
        List<Step> result = new ArrayList<>();
        result.add(new Step.Go(dialogue.id(), node.then()));
        actions(result, node.actions(), at.nodeActions());
        return result;
    }

    static List<String> keys(List<Line> lines) {
        return lines.stream().map(Line::key).toList();
    }

    private static void unshown(DialogueDefinition dialogue, Node.Lines before, Node.Lines now, Collection<Step> steps, List<Step> result) {
        Optional<Step.Show> next = steps.stream().filter(step -> step instanceof Step.Show).map(step -> (Step.Show) step).findFirst();
        if (next.isEmpty()) {
            return;
        }
        if (before.mode() == Node.LineMode.ALL) {
            following(dialogue, now, -1, result);
            return;
        }
        KeyMatch.find(keys(before.lines()), keys(now.lines()), next.get().line().key())
                .map(key -> now.lines().get(keys(now.lines()).indexOf(key)))
                .ifPresent(line -> result.add(new Step.Show(dialogue, now.id(), line, true)));
    }

    private static void following(DialogueDefinition dialogue, Node.Lines node, int shown, List<Step> result) {
        for (int i = node.lines().size() - 1; i > shown; i--) {
            result.add(new Step.Show(dialogue, node.id(), node.lines().get(i), false));
        }
    }

    private static void actions(List<Step> steps, List<Action> actions, int next) {
        if (next < actions.size()) {
            steps.add(new Step.Run(actions, next));
        }
    }
}
