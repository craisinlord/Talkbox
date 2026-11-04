package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record StatsReport(
        ExportScope scope,
        Totals totals,
        List<DialogueStats> dialogues,
        List<SpeakerStats> speakers,
        Map<String, List<String>> findings,
        List<String> notes) {
    public static final String UNREACHABLE = "Unreachable nodes";
    public static final String DEAD_ENDS = "Nodes that end the conversation without @end";
    public static final String LOOPS = "Loops with no way out";
    public static final String UNUSED_SPEAKERS = "Speaker files nothing uses";
    public static final String MISSING_SPEAKERS = "Speakers without a speaker file";
    public static final String MISSING_GESTURES = "Gestures without a gesture file";
    public static final String MISSING_EMOTES = "Emotes without an emote file";
    public static final String MISSING_MODELS = "Models without a model file";
    public static final String UNUSED_MODELS = "Model files nothing uses";
    public static final String MODEL_PROBLEMS = "Problems in model files";
    public static final String MODEL_POSES = "Poses a model has no animation for";
    public static final String FLAG_TYPOS = "Flags that look like typos";
    public static final String SET_NEVER_READ = "Flags set but never read";
    public static final String READ_NEVER_SET = "Flags read but never set";
    public static final String QUESTS_NEVER_OFFERED = "Quests no start_quest action offers";
    public static final String TRIGGER_TARGETS = "Triggers pointing at missing content";
    public static final String UNUSED_SEQUENCES = "Sequences nothing references";
    public static final String UNUSED_BARKS = "Bark sets no NPC uses";
    public static final String UNUSED_DIALOGUES = "Dialogues nothing uses";
    public static final String FAILED_FILES = "Files that failed to load";
    public static final List<String> SECTION_ORDER = List.of(FAILED_FILES, TRIGGER_TARGETS, FLAG_TYPOS, UNREACHABLE, LOOPS, DEAD_ENDS,
            READ_NEVER_SET, SET_NEVER_READ, QUESTS_NEVER_OFFERED, UNUSED_DIALOGUES, UNUSED_SEQUENCES, UNUSED_BARKS, UNUSED_SPEAKERS, MISSING_SPEAKERS,
            MISSING_GESTURES, MISSING_EMOTES, MODEL_PROBLEMS, MISSING_MODELS, MODEL_POSES, UNUSED_MODELS);

    public record Totals(int dialogues, int nodes, int lines, int choices, int words, int barkLines, int questTexts) {}

    public record DialogueStats(TbId id, int nodes, int lines, int choices, int words, int unreachable, int deadEnds) {}

    public record SpeakerStats(String speaker, String name, int lines, int words, int dialogues) {}

    public StatsReport {
        dialogues = List.copyOf(dialogues);
        speakers = List.copyOf(speakers);
        Map<String, List<String>> copy = new LinkedHashMap<>();
        findings.forEach((key, value) -> copy.put(key, List.copyOf(value)));
        findings = Collections.unmodifiableMap(copy);
        notes = List.copyOf(notes);
    }

    public List<String> findings(String section) {
        return findings.getOrDefault(section, List.of());
    }

    public int findingCount() {
        return findings.values().stream().mapToInt(List::size).sum();
    }

    public List<String> chatLines(int perSection) {
        List<String> lines = new ArrayList<>();
        lines.add("Talkbox stats for " + scope.describe() + ": " + totals.dialogues() + " dialogue(s), " + totals.nodes() + " node(s), "
                + totals.lines() + " line(s), " + totals.choices() + " choice(s), " + totals.words() + " word(s); " + totals.barkLines()
                + " bark line(s), " + totals.questTexts() + " quest text(s)");
        dialogues.stream().sorted((a, b) -> Integer.compare(b.words(), a.words())).limit(5).forEach(stats -> lines.add("  " + stats.id() + ": "
                + stats.nodes() + " nodes, " + stats.lines() + " lines, " + stats.words() + " words"
                + (stats.unreachable() > 0 ? ", " + stats.unreachable() + " unreachable" : "")));
        if (!speakers.isEmpty()) {
            StringBuilder speakerLine = new StringBuilder("  Speakers: ");
            speakers.stream().limit(6).forEach(stats -> speakerLine.append(label(stats)).append(' ').append(stats.lines()).append(" lines / ")
                    .append(stats.words()).append(" words, "));
            speakerLine.setLength(speakerLine.length() - 2);
            lines.add(speakerLine.toString());
        }
        for (String section : SECTION_ORDER) {
            List<String> items = findings(section);
            if (items.isEmpty()) {
                continue;
            }
            lines.add(section + " (" + items.size() + "):");
            items.stream().limit(perSection).forEach(item -> lines.add("  " + item));
            if (items.size() > perSection) {
                lines.add("  ... " + (items.size() - perSection) + " more in /talkbox export stats");
            }
        }
        if (findingCount() == 0) {
            lines.add("No findings");
        }
        notes.forEach(note -> lines.add("Note: " + note));
        return lines;
    }

    public String markdown() {
        StringBuilder out = new StringBuilder();
        out.append("# Talkbox stats: ").append(scope.describe()).append("\n\n");
        out.append("| Dialogues | Nodes | Lines | Choices | Words | Bark lines | Quest texts |\n|---|---|---|---|---|---|---|\n");
        out.append("| ").append(totals.dialogues()).append(" | ").append(totals.nodes()).append(" | ").append(totals.lines()).append(" | ")
                .append(totals.choices()).append(" | ").append(totals.words()).append(" | ").append(totals.barkLines()).append(" | ")
                .append(totals.questTexts()).append(" |\n\n");
        out.append("## Per dialogue\n\n| Dialogue | Nodes | Lines | Choices | Words | Unreachable | No @end |\n|---|---|---|---|---|---|---|\n");
        for (DialogueStats stats : dialogues) {
            out.append("| `").append(stats.id()).append("` | ").append(stats.nodes()).append(" | ").append(stats.lines()).append(" | ")
                    .append(stats.choices()).append(" | ").append(stats.words()).append(" | ").append(stats.unreachable()).append(" | ")
                    .append(stats.deadEnds()).append(" |\n");
        }
        out.append("\n## Per speaker\n\nDialogue lines, prompts and bark lines, by the speaker that says them.\n\n")
                .append("| Speaker | Lines | Words | Dialogues |\n|---|---|---|---|\n");
        for (SpeakerStats stats : speakers) {
            out.append("| ").append(ScriptMarkdown.cell(label(stats))).append(" | ").append(stats.lines()).append(" | ").append(stats.words())
                    .append(" | ").append(stats.dialogues()).append(" |\n");
        }
        out.append("\n## Findings\n\n");
        if (findingCount() == 0) {
            out.append("No findings.\n\n");
        }
        for (String section : SECTION_ORDER) {
            List<String> items = findings(section);
            if (items.isEmpty()) {
                continue;
            }
            out.append("### ").append(section).append(" (").append(items.size()).append(")\n\n");
            items.forEach(item -> out.append("- ").append(ScriptMarkdown.escape(item)).append('\n'));
            out.append('\n');
        }
        if (!notes.isEmpty()) {
            out.append("## Notes\n\n");
            notes.forEach(note -> out.append("- ").append(ScriptMarkdown.escape(note)).append('\n'));
        }
        return out.toString();
    }

    private static String label(SpeakerStats stats) {
        if (stats.speaker().isEmpty()) {
            return "(no speaker)";
        }
        return stats.name().isEmpty() ? stats.speaker() : stats.name() + " (" + stats.speaker() + ")";
    }
}
