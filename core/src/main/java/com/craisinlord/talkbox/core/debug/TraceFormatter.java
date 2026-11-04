package com.craisinlord.talkbox.core.debug;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;

public final class TraceFormatter {
    private static final String INDENT = "  ";

    private TraceFormatter() {}

    public static List<String> formatAll(List<? extends TraceEvent> events) {
        List<String> lines = new ArrayList<>();
        for (TraceEvent event : events) {
            lines.add(format(event));
            if (event instanceof TraceEvent.EntrySelected selected) {
                for (SelectionTrace.Candidate candidate : selected.selection().candidates()) {
                    lines.add(INDENT + formatCandidate(candidate));
                }
            }
        }
        return lines;
    }

    public static List<String> formatSelection(SelectionTrace selection) {
        List<String> lines = new ArrayList<>();
        lines.add(summarize(selection));
        for (SelectionTrace.Candidate candidate : selection.candidates()) {
            lines.add(INDENT + formatCandidate(candidate));
        }
        return lines;
    }

    public static String format(TraceEvent event) {
        if (event instanceof TraceEvent.SessionStarted e) {
            return "start " + e.dialogue() + " trigger=" + e.trigger() + " seed=" + e.seed();
        }
        if (event instanceof TraceEvent.EntrySelected e) {
            return summarize(e.selection());
        }
        if (event instanceof TraceEvent.NodeEntered e) {
            return "node " + e.dialogue() + "#" + e.node() + (e.depth() > 0 ? " depth=" + e.depth() : "");
        }
        if (event instanceof TraceEvent.BranchTaken e) {
            String which = e.branch() < 0 ? "otherwise" : "branch " + e.branch() + " (" + e.condition() + ")";
            return "branch " + e.node() + " " + which + " -> " + e.target();
        }
        if (event instanceof TraceEvent.LineShown e) {
            return "line " + e.ref() + " by " + e.speaker() + (e.seen() ? " (seen)" : "");
        }
        if (event instanceof TraceEvent.LineSkipped e) {
            return "skip " + e.ref() + " failed " + e.condition() + errorSuffix(e.error());
        }
        if (event instanceof TraceEvent.ChoicesPresented e) {
            StringJoiner joiner = new StringJoiner(", ");
            for (TraceEvent.ChoiceTrace choice : e.choices()) {
                joiner.add(formatChoice(choice));
            }
            return "choices " + e.node() + " [" + joiner + "]";
        }
        if (event instanceof TraceEvent.ChoiceChosen e) {
            return "chose " + e.ref();
        }
        if (event instanceof TraceEvent.ChoiceRejected e) {
            return "reject choice " + e.key() + ": " + e.reason();
        }
        if (event instanceof TraceEvent.ChoiceTimedOut e) {
            return "timeout " + e.node() + " -> " + e.target();
        }
        if (event instanceof TraceEvent.InputRejected e) {
            return "reject " + e.input() + " " + e.reason() + (e.detail() == null || e.detail().isEmpty() ? "" : ": " + e.detail());
        }
        if (event instanceof TraceEvent.ActionRun e) {
            return "action " + e.action() + " -> " + e.result();
        }
        if (event instanceof TraceEvent.ActionPaused e) {
            String until = e.event() == null ? e.ticks() + "t" : e.event() + (e.ticks() > 0 ? " (timeout " + e.ticks() + "t)" : "");
            return "pause " + e.action() + " until " + until;
        }
        if (event instanceof TraceEvent.ActionResumed e) {
            return "resume " + e.cause();
        }
        if (event instanceof TraceEvent.ActionFailed e) {
            return "action " + e.action() + " FAILED " + e.error();
        }
        if (event instanceof TraceEvent.GiftGiven e) {
            return (e.warning() ? "WARN gift " : "gift ") + e.node() + " " + (e.npc() == null ? "no NPC" : e.npc().toString()) + ": " + e.outcome()
                    + " -> " + e.target();
        }
        if (event instanceof TraceEvent.ItemsHandedIn e) {
            StringBuilder items = new StringBuilder();
            e.items().forEach(group -> items.append(' ').append(group.count()).append("x ").append(group.item()));
            return "handed in at " + e.node() + ":" + items;
        }
        if (event instanceof TraceEvent.ResumeSaved e) {
            return "resume point saved (" + e.key() + ") at " + e.position() + " because " + e.reason();
        }
        if (event instanceof TraceEvent.ResumeOffered e) {
            return "resume point offered (" + e.key() + ") at " + e.position();
        }
        if (event instanceof TraceEvent.ResumeRestored e) {
            return "resume point restored (" + e.key() + ") at " + e.position();
        }
        if (event instanceof TraceEvent.ResumeDropped e) {
            return "resume point dropped (" + e.key() + "): " + e.reason();
        }
        if (event instanceof TraceEvent.ContentReloaded e) {
            return "content reloaded at " + e.position() + ": " + e.outcome();
        }
        if (event instanceof TraceEvent.SessionEnded e) {
            return "end " + e.reason() + (e.detail() == null || e.detail().isEmpty() ? "" : ": " + e.detail());
        }
        return event.toString();
    }

    private static String summarize(SelectionTrace selection) {
        String winner = selection.winner().map(SelectionTrace.Candidate::key).orElse("none");
        String by = selection.decision().name().toLowerCase(Locale.ROOT).replace('_', ' ');
        String roll = selection.decision() == SelectionTrace.Decision.RANDOM ? " roll=" + selection.roll() : "";
        return "entry " + selection.dialogue() + " -> " + winner + " (" + by + roll + ")";
    }

    private static String formatCandidate(SelectionTrace.Candidate candidate) {
        String mark = candidate.verdict() == SelectionTrace.Verdict.CHOSEN ? "* " : candidate.passed() ? "o " : "x ";
        StringBuilder out = new StringBuilder(mark).append(candidate.key());
        if (!candidate.passed()) {
            return out.append(" failed ").append(candidate.condition()).append(errorSuffix(candidate.error())).toString();
        }
        out.append(" pri=").append(candidate.priority())
                .append(" spec=").append(candidate.specificity())
                .append(" seen=").append(candidate.lastSeen().isPresent() ? Long.toString(candidate.lastSeen().getAsLong()) : "never")
                .append(" w=").append(candidate.weight());
        if (candidate.fallback()) {
            out.append(" fallback");
        }
        return out.append(" ").append(candidate.verdict().name().toLowerCase(Locale.ROOT).replace('_', ' ')).toString();
    }

    private static String formatChoice(TraceEvent.ChoiceTrace choice) {
        switch (choice.visibility()) {
            case AVAILABLE:
                return choice.key() + (choice.taken() ? " (taken)" : "");
            case LOCKED:
                return choice.key() + " locked by " + choice.condition() + errorSuffix(choice.error());
            case HIDDEN_ONCE:
                return choice.key() + " hidden (once)";
            default:
                return choice.key() + " hidden by " + choice.condition() + errorSuffix(choice.error());
        }
    }

    private static String errorSuffix(String error) {
        return error == null || error.isEmpty() ? "" : " error=" + error;
    }
}
