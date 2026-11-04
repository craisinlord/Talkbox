package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.load.BarkCategoryLoader;
import com.craisinlord.talkbox.core.bootstrap.QuestCategoryLoader;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

public final class ScriptExport {
    public enum Format {
        CSV("csv"), MARKDOWN("md");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }

        public static Format parse(String text) {
            if (text == null || text.isBlank()) {
                return CSV;
            }
            String key = text.strip().toLowerCase(Locale.ROOT);
            if (key.equals("csv")) {
                return CSV;
            }
            if (key.equals("md") || key.equals("markdown")) {
                return MARKDOWN;
            }
            throw new IllegalArgumentException("Unknown script format '" + text + "' (use csv or md)");
        }
    }

    public record Section(String kind, String title, List<String> details, List<ScriptRow> rows) {
        public Section {
            details = List.copyOf(details);
            rows = List.copyOf(rows);
        }
    }

    public record Script(ExportScope scope, List<Section> sections) {
        public Script {
            sections = List.copyOf(sections);
        }

        public List<ScriptRow> rows() {
            List<ScriptRow> rows = new ArrayList<>();
            sections.forEach(section -> rows.addAll(section.rows()));
            return rows;
        }
    }

    private static final int CHOICE_PREVIEW = 60;

    private final AuthoringPack pack;
    private final ContentSet content;

    private ScriptExport(AuthoringPack pack) {
        this.pack = pack;
        this.content = pack.content();
    }

    public static Script build(AuthoringPack pack, ExportScope scope) {
        return new ScriptExport(pack).script(scope);
    }

    public static String render(Script script, Format format) {
        return format == Format.CSV ? ScriptCsv.render(script) : ScriptMarkdown.render(script);
    }

    private Script script(ExportScope scope) {
        List<Section> sections = new ArrayList<>();
        content.dialogues().stream()
                .filter(dialogue -> scope.includes(dialogue.id()))
                .sorted(Comparator.comparing(DialogueDefinition::id))
                .forEach(dialogue -> sections.add(dialogue(dialogue)));
        BarkCategoryLoader.all(content).values().stream()
                .filter(set -> scope.includesNonDialogue(set.id()))
                .sorted(Comparator.comparing(BarkSet::id))
                .forEach(set -> sections.add(barks(set)));
        QuestCategoryLoader.lookup(content).quests().stream()
                .filter(quest -> scope.includesNonDialogue(quest.id()))
                .sorted(Comparator.comparing(QuestDefinition::id))
                .forEach(quest -> sections.add(quest(quest)));
        return new Script(scope, sections);
    }

    private Section dialogue(DialogueDefinition dialogue) {
        List<String> details = new ArrayList<>();
        if (dialogue.defaultSpeaker() != null) {
            details.add("Speaker: " + speakerLabel(dialogue.defaultSpeaker()));
        }
        if (!content.index().npcsUsing(dialogue.id()).isEmpty()) {
            details.add("Used by NPC: " + join(content.index().npcsUsing(dialogue.id())));
        }
        if (!content.index().referrersOf(dialogue.id()).isEmpty()) {
            details.add("Entered from: " + join(content.index().referrersOf(dialogue.id())));
        }
        content.templates().instance(dialogue.id()).ifPresent(instance -> details.add("Built from template: " + instance.template()
                + (instance.inline() ? " (" + instance.owner() + ")" : "")));
        if (dialogue.resumable()) {
            details.add("Resumable: " + resumable(dialogue.resume()));
        }
        for (int i = 0; i < dialogue.entries().size(); i++) {
            Entry entry = dialogue.entries().get(i);
            String when = entry.fallback() ? "fallback" : "when " + Texts.condition(entry.condition());
            details.add("Entry " + entry.key() + ": " + when + (entry.priority() != 0 ? ", priority " + entry.priority() : "") + " → " + entry.target());
        }
        List<ScriptRow> rows = new ArrayList<>();
        if (dialogue.resumable()) {
            resume(dialogue, rows);
        }
        for (String nodeId : DialogueFlow.order(dialogue, content.index())) {
            node(dialogue, dialogue.nodes().get(nodeId), rows);
        }
        return new Section("dialogue", dialogue.id().toString(), details, rows);
    }

    private static String resumable(ResumeSettings resume) {
        return "from " + resume.from().serializedName() + ", " + resume.mode().serializedName()
                + (resume.expires() ? ", expires after " + resume.expiresTicks() / 20 + "s" : "")
                + (resume.checkpoints().isEmpty() ? "" : ", checkpoints " + String.join(" ", resume.checkpoints()))
                + (resume.bridgeNode() == null ? "" : ", bridge node " + resume.bridgeNode());
    }

    private void resume(DialogueDefinition dialogue, List<ScriptRow> rows) {
        ResumeSettings resume = dialogue.resume();
        String source = dialogue.id().toString();
        Line bridge = resume.bridge();
        if (bridge != null) {
            rows.add(row(dialogue.contentRef(ResumeSettings.BRIDGE_NODE, bridge.key()), ScriptRow.LINE, source, ResumeSettings.BRIDGE_NODE,
                    bridge.speaker() != null ? bridge.speaker() : dialogue.defaultSpeaker(), bridge.text(), Texts.condition(bridge.condition()), "", "",
                    bridge.voiceClip(), bridge.mood(), "said when the conversation resumes"));
        }
        if (resume.mode() == ResumeSettings.Mode.OFFER) {
            rows.add(row(dialogue.contentRef(ResumeSettings.BRIDGE_NODE, "@prompt"), ScriptRow.PROMPT, source, ResumeSettings.BRIDGE_NODE,
                    dialogue.defaultSpeaker(), resume.prompt(), "", "", "", null, null, "asked before resuming"));
            rows.add(row(dialogue.contentRef(ResumeSettings.BRIDGE_NODE, "continue"), ScriptRow.CHOICE, source, ResumeSettings.BRIDGE_NODE, null,
                    resume.continueText(), "", "", "", null, null, "continue where it stopped"));
            rows.add(row(dialogue.contentRef(ResumeSettings.BRIDGE_NODE, "restart"), ScriptRow.CHOICE, source, ResumeSettings.BRIDGE_NODE, null,
                    resume.restartText(), "", "", "", null, null, "start over"));
        }
    }

    private void node(DialogueDefinition dialogue, Node node, List<ScriptRow> rows) {
        String source = dialogue.id().toString();
        String notes = nodeNotes(node);
        if (node instanceof Node.Lines lines) {
            for (int i = 0; i < lines.lines().size(); i++) {
                Line line = lines.lines().get(i);
                TbId speaker = line.speaker() != null ? line.speaker() : dialogue.defaultSpeaker();
                boolean last = i == lines.lines().size() - 1;
                String lineNotes = joinNotes(i == 0 ? notes : "", actions("on line", line.actions()));
                rows.add(row(dialogue.contentRef(node.id(), line.key()), ScriptRow.LINE, source, node.id(), speaker, line.text(),
                        Texts.condition(line.condition()), "", last ? target(lines.then()) : "", line.voiceClip(), line.mood(), lineNotes));
            }
        } else if (node instanceof Node.Choices choices) {
            TbId speaker = choices.promptSpeaker() != null ? choices.promptSpeaker() : dialogue.defaultSpeaker();
            String menu = choiceMenu(choices);
            String timeout = choices.onTimeout() == null ? "" : "timeout " + (choices.timeoutTicks() / 20.0) + "s → " + choices.onTimeout();
            boolean prompt = choices.prompt() != null && !choices.prompt().isEmpty();
            if (prompt) {
                rows.add(row(dialogue.contentRef(node.id(), "@prompt"), ScriptRow.PROMPT, source, node.id(), speaker, choices.prompt(), "", menu,
                        "", null, null, joinNotes(notes, timeout)));
            }
            for (int i = 0; i < choices.choices().size(); i++) {
                Choice choice = choices.choices().get(i);
                String ref = dialogue.contentRef(node.id(), choice.key());
                List<String> flags = new ArrayList<>();
                if (choice.once()) {
                    flags.add("once");
                }
                if (choice.showLocked()) {
                    flags.add("shown locked");
                }
                if (!choice.dimWhenTaken()) {
                    flags.add("never dimmed");
                }
                String choiceNotes = joinNotes(!prompt && i == 0 ? joinNotes(notes, timeout) : "", String.join(", ", flags),
                        actions("on pick", choice.actions()));
                rows.add(row(ref, ScriptRow.CHOICE, source, node.id(), null, choice.text(), Texts.condition(choice.condition()), "",
                        target(choice.target()), null, null, choiceNotes));
                if (choice.lockedHint() != null && !choice.lockedHint().isEmpty()) {
                    rows.add(row(ref + "@hint", ScriptRow.LOCKED_HINT, source, node.id(), null, choice.lockedHint(), "", "", "", null, null,
                            "hover text while locked"));
                }
            }
        } else if (node instanceof Node.HandIn handIn && handIn.prompt() != null && !handIn.prompt().isEmpty()) {
            rows.add(row(dialogue.contentRef(node.id(), "@prompt"), ScriptRow.PROMPT, source, node.id(), dialogue.defaultSpeaker(), handIn.prompt(),
                    "", "", "success → " + target(handIn.onSuccess()) + "; cancel → " + target(handIn.onCancel()), null, null,
                    joinNotes("hand in " + handIn.count() + " × " + handIn.item().id(), notes)));
        } else if (node instanceof Node.Input input && input.prompt() != null && !input.prompt().isEmpty()) {
            rows.add(row(dialogue.contentRef(node.id(), "@prompt"), ScriptRow.PROMPT, source, node.id(), dialogue.defaultSpeaker(), input.prompt(),
                    "", "", target(input.then()), null, null, joinNotes("text input into " + input.variable(), notes)));
        }
    }

    private Section barks(BarkSet set) {
        List<String> details = new ArrayList<>();
        if (set.speaker() != null) {
            details.add("Speaker: " + speakerLabel(set.speaker()));
        }
        List<TbId> npcs = content.npcs().stream().filter(npc -> set.id().equals(npc.barks())).map(npc -> npc.id()).sorted().toList();
        if (!npcs.isEmpty()) {
            details.add("Used by NPC: " + join(npcs));
        }
        List<ScriptRow> rows = new ArrayList<>();
        for (Bark bark : set.barks()) {
            String triggers = bark.triggers().stream().map(spec -> spec.type().name().toLowerCase(Locale.ROOT)).distinct()
                    .collect(Collectors.joining(", "));
            for (int i = 0; i < bark.lines().size(); i++) {
                BarkLine line = bark.lines().get(i);
                String condition = joinNotes(Texts.condition(bark.condition()), Texts.condition(line.condition()));
                String notes = i == 0 ? joinNotes(triggers.isEmpty() ? "" : "trigger: " + triggers, bark.once() ? "once" : "") : "";
                rows.add(row(set.ref(bark) + ":" + line.key(), ScriptRow.BARK, set.id().toString(), bark.key(), set.speakerFor(bark), line.text(),
                        condition, "", "", line.voiceClip(), line.mood(), notes));
            }
        }
        return new Section("bark", set.id().toString(), details, rows);
    }

    private Section quest(QuestDefinition quest) {
        List<String> details = new ArrayList<>();
        details.add("Category: " + quest.category());
        if (quest.giver() != null) {
            details.add("Giver: " + quest.giver());
        }
        String source = quest.id().toString();
        List<ScriptRow> rows = new ArrayList<>();
        rows.add(row(source + "#@title", ScriptRow.QUEST_TITLE, source, "", null, quest.title(), "", "", "", null, null, ""));
        if (!quest.description().isEmpty()) {
            rows.add(row(source + "#@description", ScriptRow.QUEST_DESCRIPTION, source, "", null, quest.description(), "", "", "", null, null, ""));
        }
        for (QuestStage stage : quest.stages()) {
            if (!stage.journal().isEmpty()) {
                rows.add(row(source + "#" + stage.key() + ":journal", ScriptRow.QUEST_JOURNAL, source, stage.key(), null, stage.journal(),
                        Texts.condition(stage.failIf()).isEmpty() ? "" : "fails if " + Texts.condition(stage.failIf()), "", "", null, null,
                        stage.finalStage() ? "final stage" : ""));
            }
            for (ObjectiveDefinition objective : stage.objectives()) {
                if (!objective.label().isEmpty()) {
                    String notes = joinNotes(objective.type().toString(), objective.required() > 1 ? "need " + objective.required() : "",
                            objective.optional() ? "optional" : "", objective.group() == null ? "" : "group " + objective.group());
                    rows.add(row(source + "#" + stage.key() + "/" + objective.key() + ":label", ScriptRow.QUEST_OBJECTIVE, source, stage.key(), null,
                            objective.label(), "", "", "", null, null, notes));
                }
            }
        }
        return new Section("quest", quest.id().toString(), details, rows);
    }

    private ScriptRow row(String id, String kind, String source, String node, TbId speaker, TextSource text, String condition, String choices,
            String next, TbId voice, String mood, String notes) {
        return new ScriptRow(id, kind, source, node, speaker == null ? "" : speaker.toString(), pack.speakerName(speaker).orElse(""), Texts.raw(text),
                Texts.plain(text), condition, choices, next, voice == null ? "" : voice.toString(), mood, Texts.translateKey(text), notes);
    }

    private String choiceMenu(Node.Choices choices) {
        List<String> parts = new ArrayList<>();
        for (int i = 0; i < choices.choices().size(); i++) {
            Choice choice = choices.choices().get(i);
            parts.add((i + 1) + ". " + Texts.shorten(Texts.plain(choice.text()), CHOICE_PREVIEW) + " → " + target(choice.target()));
        }
        return String.join("; ", parts);
    }

    private static String nodeNotes(Node node) {
        List<String> notes = new ArrayList<>();
        if (node instanceof Node.Lines lines && lines.mode() != Node.LineMode.ALL) {
            notes.add("mode " + lines.mode().name().toLowerCase(Locale.ROOT) + ": one line per visit");
        }
        if (node instanceof Node.Lines lines) {
            notes.add(actions("on enter", lines.actions()));
        } else if (node instanceof Node.Choices choices) {
            notes.add(actions("on open", choices.actions()));
        }
        return joinNotes(notes.toArray(new String[0]));
    }

    private static String actions(String when, List<Action> actions) {
        if (actions.isEmpty()) {
            return "";
        }
        return when + ": " + actions.stream().map(ScriptExport::describe).collect(Collectors.joining(", "));
    }

    private static String describe(Action action) {
        try {
            return action.describe();
        } catch (RuntimeException e) {
            return action.getClass().getSimpleName();
        }
    }

    static String target(Target target) {
        return target == null ? "(end)" : target.toString();
    }

    static String joinNotes(String... parts) {
        List<String> kept = new ArrayList<>();
        for (String part : parts) {
            if (part != null && !part.isBlank()) {
                kept.add(part.strip());
            }
        }
        return String.join("; ", kept);
    }

    private String speakerLabel(TbId speaker) {
        return speaker + pack.speakerName(speaker).map(name -> " (" + name + ")").orElse("");
    }

    private static String join(java.util.Collection<TbId> ids) {
        return ids.stream().map(TbId::toString).collect(Collectors.joining(", "));
    }
}
