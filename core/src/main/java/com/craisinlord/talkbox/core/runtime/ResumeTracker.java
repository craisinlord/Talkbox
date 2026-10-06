package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.runtime.resume.ResumePoint;
import com.craisinlord.talkbox.core.runtime.resume.ResumePosition;
import java.util.ArrayList;
import java.util.Deque;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;

final class ResumeTracker {
    record Spot(ResumePosition position, List<ResumePoint.Call> calls) {}

    private final Deque<Frame> frames;
    private Spot lastMenu;
    private Spot lastCheckpoint;
    private String line;
    private int lineActions;
    private List<String> ranCues = List.of();
    private int nodeActions;
    private String pending;
    private String choice;
    private int choiceActions;

    ResumeTracker(Deque<Frame> frames) {
        this.frames = frames;
    }

    void entered(DialogueDefinition dialogue, String node) {
        reset();
        if (dialogue.resumable() && dialogue.resume().checkpoints().contains(node)) {
            lastCheckpoint = new Spot(ResumePosition.enter(dialogue.id(), node), calls());
        }
    }

    void menu(DialogueDefinition dialogue, String node) {
        line = null;
        choice = null;
        choiceActions = 0;
        lastMenu = new Spot(ResumePosition.menu(dialogue.id(), node), calls());
    }

    void shown(String key, int firstAction, List<String> cues) {
        line = key;
        lineActions = firstAction;
        ranCues = cues;
    }

    ResumePosition at(TbId dialogue, String node) {
        return ResumePosition.exact(dialogue, node, line, lineActions, nodeActions, choice, choiceActions);
    }

    void renamed(String newLine, String newChoice) {
        line = newLine;
        choice = newChoice;
    }

    void cued(List<String> ran) {
        ranCues = ran;
    }

    void picking(String key) {
        pending = key;
    }

    void picked() {
        choice = pending;
        choiceActions = 0;
    }

    void ran(Node node, List<Action> actions, int next) {
        if (node instanceof Node.Lines lines) {
            if (actions == lines.actions()) {
                nodeActions = next;
                return;
            }
            for (Line candidate : lines.lines()) {
                if (candidate.key().equals(line) && actions == candidate.actions()) {
                    lineActions = next;
                }
            }
        } else if (node instanceof Node.Choices choices) {
            if (actions == choices.actions()) {
                nodeActions = next;
                return;
            }
            for (Choice candidate : choices.choices()) {
                if (candidate.key().equals(choice) && actions == candidate.actions()) {
                    choiceActions = next;
                }
            }
        } else if (node instanceof Node.ActionNode action && actions == action.actions()) {
            nodeActions = next;
        }
    }

    void restored(ResumePosition position) {
        reset();
        line = position.line();
        lineActions = position.lineActions();
        ranCues = position.ranCues();
        nodeActions = position.nodeActions();
        choice = position.choice();
        choiceActions = position.choiceActions();
    }

    Optional<Spot> spot(ResumeSettings.From from, DialogueDefinition dialogue, String nodeId, SessionState state) {
        if (from == ResumeSettings.From.CHOICE) {
            return Optional.ofNullable(lastMenu);
        }
        if (from == ResumeSettings.From.CHECKPOINT) {
            return Optional.ofNullable(lastCheckpoint);
        }
        if (nodeId == null) {
            return Optional.empty();
        }
        if (state == SessionState.IN_TRADE || state == SessionState.IN_SEQUENCE) {
            if (dialogue.node(nodeId).filter(node -> node instanceof Node.Choices).isPresent()) {
                return Optional.of(new Spot(ResumePosition.menu(dialogue.id(), nodeId), calls()));
            }
            return frames.isEmpty() ? Optional.empty() : Optional.of(new Spot(ResumePosition.done(dialogue.id(), nodeId), calls()));
        }
        return Optional.of(new Spot(ResumePosition.exact(dialogue.id(), nodeId, line, lineActions, nodeActions, choice, choiceActions)
                .withRanCues(line == null ? List.of() : ranCues), calls()));
    }

    private List<ResumePoint.Call> calls() {
        List<ResumePoint.Call> calls = new ArrayList<>();
        for (Iterator<Frame> bottomUp = frames.descendingIterator(); bottomUp.hasNext();) {
            Frame frame = bottomUp.next();
            if (frame.resume() == null) {
                calls.add(new ResumePoint.Call(frame.dialogue(), frame.then()));
            }
        }
        return calls;
    }

    private void reset() {
        line = null;
        lineActions = 0;
        ranCues = List.of();
        nodeActions = 0;
        choice = null;
        choiceActions = 0;
    }
}
