package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.api.QuestState;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiFunction;
import java.util.function.BinaryOperator;

public final class QuestText {
    public static final String DONE = "[x] ";
    public static final String OPEN = "[ ] ";
    public static final String SKIPPED = "[-] ";
    public static final String TIMER_GLYPH = "⌛ ";
    public static final String VALUE = "%s";
    private static final long SECOND = 1000L;
    private static final long MINUTE = 60 * SECOND;
    private static final long HOUR = 60 * MINUTE;
    private static final long DAY = 24 * HOUR;

    public enum Kind { INFO, TIMER, FAILED, TEXT, GROUP, OBJECTIVE, OBJECTIVE_DONE, OBJECTIVE_IDLE }

    public record Line(Kind kind, String text, int depth) {
        public Line {
            Objects.requireNonNull(kind, "kind");
            text = text == null ? "" : text;
        }
    }

    private final BinaryOperator<String> translator;

    public QuestText(BinaryOperator<String> translator) {
        this.translator = Objects.requireNonNull(translator, "translator");
    }

    public String t(String key, String fallback) {
        String value = translator.apply(key, fallback);
        return value == null || value.isEmpty() ? fallback : value;
    }

    public String format(String key, String fallback, String value) {
        return t(key, fallback).replace(VALUE, value);
    }

    public static String duration(long millis) {
        long total = Math.max(0, (millis + SECOND - 1) / SECOND);
        long days = total / (DAY / SECOND);
        long hours = total / 3600 % 24;
        long minutes = total / 60 % 60;
        long seconds = total % 60;
        if (days > 0) {
            return days + "d " + hours + "h";
        }
        if (hours > 0) {
            return hours + ":" + two(minutes) + ":" + two(seconds);
        }
        return minutes + ":" + two(seconds);
    }

    public static String roughDuration(long millis) {
        long total = Math.max(0, millis);
        if (total >= DAY) {
            return total / DAY + "d " + total % DAY / HOUR + "h";
        }
        if (total >= HOUR) {
            return total / HOUR + "h " + total % HOUR / MINUTE + "m";
        }
        if (total >= MINUTE) {
            return (total + MINUTE - 1) / MINUTE + "m";
        }
        return (total + SECOND - 1) / SECOND + "s";
    }

    private static String two(long value) {
        return value < 10 ? "0" + value : Long.toString(value);
    }

    public String failReason(String reason) {
        if (reason == null) {
            return t("talkbox.journal.failed.generic", "Failed");
        }
        switch (reason) {
            case "time_limit":
                return t("talkbox.journal.failed.time_limit", "Out of time");
            case "condition":
                return t("talkbox.journal.failed.condition", "Conditions failed");
            case "requested":
                return t("talkbox.journal.failed.requested", "Failed");
            default:
                return reason;
        }
    }

    public String timer(long millis) {
        return TIMER_GLYPH + format("talkbox.journal.time_left", "Time left: %s", duration(millis));
    }

    public String trackerTimer(long millis) {
        return TIMER_GLYPH + duration(millis);
    }

    public String repeatLabel(QuestDelta.Extra extra) {
        if (extra.repeat() == null) {
            return null;
        }
        switch (extra.repeat()) {
            case "daily":
                return t("talkbox.journal.repeat.daily", "Daily (game day)");
            case "daily_real":
                return t("talkbox.journal.repeat.daily_real", "Daily");
            case "weekly":
                return t("talkbox.journal.repeat.weekly", "Weekly (game days)");
            case "weekly_real":
                return t("talkbox.journal.repeat.weekly_real", "Weekly");
            case "cooldown":
                return t("talkbox.journal.repeat.cooldown", "Repeatable after a cooldown");
            default:
                return t("talkbox.journal.repeat.always", "Repeatable");
        }
    }

    public List<Line> details(JournalQuest quest, long now) {
        List<Line> lines = new ArrayList<>();
        QuestDelta.Extra extra = quest.extra();
        long timer = quest.timerMillis(now);
        if (timer >= 0) {
            lines.add(new Line(Kind.TIMER, timer(timer), 1));
        }
        if (quest.state() == QuestState.FAILED) {
            lines.add(new Line(Kind.FAILED, failReason(extra.failReason()), 1));
        }
        String repeat = repeatLabel(extra);
        if (repeat != null || extra.timesCompleted() > 1) {
            StringBuilder text = new StringBuilder(repeat == null ? "" : repeat);
            if (extra.timesCompleted() > 0) {
                if (text.length() > 0) {
                    text.append(" - ");
                }
                String count = Integer.toString(extra.timesCompleted());
                if (extra.repeatLimit() > 0) {
                    count = count + "/" + extra.repeatLimit();
                }
                text.append(format("talkbox.journal.completed_times", "completed %s times", count));
            }
            lines.add(new Line(Kind.INFO, text.toString(), 1));
        }
        long cooldown = quest.cooldownMillis(now);
        if (cooldown > 0) {
            lines.add(new Line(Kind.INFO, format("talkbox.journal.available_in", "Available again in %s", roughDuration(cooldown)), 1));
        } else if (quest.state() == QuestState.TURNED_IN && extra.repeat() != null
                && (extra.repeatLimit() == 0 || extra.timesCompleted() < extra.repeatLimit())) {
            lines.add(new Line(Kind.INFO, t("talkbox.journal.available_now", "Available again"), 1));
        }
        return lines;
    }

    public String objective(QuestDelta.Objective objective, boolean skipped) {
        StringBuilder text = new StringBuilder(objective.done() ? DONE : skipped ? SKIPPED : OPEN).append(objective.label());
        if (objective.required() > 1 && !objective.label().contains(objective.progress() + "/" + objective.required())) {
            text.append(" (").append(objective.progress()).append('/').append(objective.required()).append(')');
        }
        if (objective.bonus()) {
            text.append(' ').append(t("talkbox.journal.bonus", "(bonus)"));
        } else if (objective.optional()) {
            text.append(' ').append(t("talkbox.journal.optional", "(optional)"));
        }
        return text.toString();
    }

    public String group(QuestDelta.Group group) {
        String label = group.label().isEmpty()
                ? format("talkbox.journal.group", "Any %s of:", Integer.toString(group.need()))
                : group.label();
        return (group.satisfied() ? DONE : OPEN) + label + " (" + Math.min(group.done(), group.need()) + "/" + group.need() + ")";
    }

    public List<Line> objectives(JournalQuest quest) {
        return objectives(quest, (objective, line) -> line, false);
    }

    public List<Line> objectives(JournalQuest quest, BiFunction<QuestDelta.Objective, String, String> decorate, boolean openOnly) {
        List<Line> lines = new ArrayList<>();
        Set<String> shownGroups = new HashSet<>();
        for (QuestDelta.Objective objective : quest.objectives()) {
            Optional<QuestDelta.Group> group = objective.group() == null ? Optional.empty() : quest.group(objective.group());
            boolean satisfied = group.map(QuestDelta.Group::satisfied).orElse(false);
            if (group.isPresent() && shownGroups.add(group.get().key())) {
                if (!openOnly || !satisfied) {
                    lines.add(new Line(satisfied ? Kind.OBJECTIVE_DONE : Kind.GROUP, group(group.get()), 0));
                }
            }
            boolean skipped = satisfied && !objective.done();
            if (openOnly && (objective.done() || skipped || satisfied)) {
                continue;
            }
            Kind kind = objective.done() ? Kind.OBJECTIVE_DONE : skipped ? Kind.OBJECTIVE_IDLE : Kind.OBJECTIVE;
            lines.add(new Line(kind, decorate.apply(objective, objective(objective, skipped)), group.isPresent() ? 1 : 0));
        }
        return lines;
    }
}
