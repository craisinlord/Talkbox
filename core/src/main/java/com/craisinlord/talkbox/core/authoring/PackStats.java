package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.load.BarkCategoryLoader;
import com.craisinlord.talkbox.core.behavior.Activity;
import com.craisinlord.talkbox.core.bootstrap.QuestCategoryLoader;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.NodeLinks;
import com.craisinlord.talkbox.core.load.lint.DialogueGraphs;
import com.craisinlord.talkbox.core.load.template.TemplateInstance;
import com.craisinlord.talkbox.core.npc.model.ModelStates;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import com.craisinlord.talkbox.core.trigger.TriggerDefinition;
import com.craisinlord.talkbox.core.trigger.TriggerEvent;
import com.craisinlord.talkbox.core.trigger.TriggerSet;
import com.craisinlord.talkbox.core.trigger.load.TriggerCategoryLoader;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class PackStats {
    private final AuthoringPack pack;
    private final ContentSet content;
    private final ExportScope scope;
    private final RawRefs refs;
    private final Map<String, List<String>> findings = new LinkedHashMap<>();
    private final Map<String, int[]> speakerCounts = new TreeMap<>();
    private final Map<String, Set<String>> speakerSources = new HashMap<>();
    private final Set<TbId> usedSpeakers = new TreeSet<>();
    private final List<String> notes = new ArrayList<>();

    private PackStats(AuthoringPack pack, ExportScope scope) {
        this.pack = pack;
        this.content = pack.content();
        this.scope = scope;
        this.refs = RawRefs.scan(pack.raw());
    }

    public static StatsReport compute(AuthoringPack pack, ExportScope scope) {
        return new PackStats(pack, scope).report();
    }

    private StatsReport report() {
        List<StatsReport.DialogueStats> dialogues = new ArrayList<>();
        int nodes = 0;
        int lines = 0;
        int choices = 0;
        int words = 0;
        List<DialogueDefinition> sorted = content.dialogues().stream().sorted(Comparator.comparing(DialogueDefinition::id)).toList();
        for (DialogueDefinition dialogue : sorted) {
            collectSpeakers(dialogue);
            if (!scope.includes(dialogue.id())) {
                continue;
            }
            StatsReport.DialogueStats stats = dialogue(dialogue);
            dialogues.add(stats);
            nodes += stats.nodes();
            lines += stats.lines();
            choices += stats.choices();
            words += stats.words();
        }
        int barkLines = barks();
        int questTexts = quests();
        npcSpeakers();
        triggers();
        flags();
        unused();
        speakerFindings();
        animationFindings();
        modelFindings();
        failedFiles();
        templates();
        List<StatsReport.SpeakerStats> speakers = new ArrayList<>();
        speakerCounts.forEach((speaker, counts) -> speakers.add(new StatsReport.SpeakerStats(speaker,
                speaker.isEmpty() ? "" : pack.speakerName(TbId.tryParse(speaker, TbId.DEFAULT_NAMESPACE)).orElse(""), counts[0], counts[1],
                speakerSources.getOrDefault(speaker, Set.of()).size())));
        speakers.sort(Comparator.comparingInt(StatsReport.SpeakerStats::words).reversed().thenComparing(StatsReport.SpeakerStats::speaker));
        StatsReport.Totals totals = new StatsReport.Totals(dialogues.size(), nodes, lines, choices, words, barkLines, questTexts);
        return new StatsReport(scope, totals, dialogues, speakers, findings, notes);
    }

    private StatsReport.DialogueStats dialogue(DialogueDefinition dialogue) {
        int lines = 0;
        int choices = 0;
        int words = 0;
        int deadEnds = 0;
        boolean library = dialogue.entries().isEmpty();
        for (Node node : dialogue.nodes().values()) {
            if (node instanceof Node.Lines linesNode) {
                for (Line line : linesNode.lines()) {
                    lines++;
                    int count = Texts.words(Texts.plain(line.text()));
                    words += count;
                    countSpeaker(line.speaker() != null ? line.speaker() : dialogue.defaultSpeaker(), count, dialogue.id().toString());
                }
            } else if (node instanceof Node.Choices choiceNode) {
                if (choiceNode.prompt() != null && !choiceNode.prompt().isEmpty()) {
                    int count = Texts.words(Texts.plain(choiceNode.prompt()));
                    words += count;
                    countSpeaker(choiceNode.promptSpeaker() != null ? choiceNode.promptSpeaker() : dialogue.defaultSpeaker(), count, dialogue.id().toString());
                }
                for (Choice choice : choiceNode.choices()) {
                    choices++;
                    words += Texts.words(Texts.plain(choice.text()));
                }
            } else {
                words += Texts.words(Texts.plain(prompt(node)));
            }
            if (!library) {
                for (NodeLinks.Link link : NodeLinks.of(node)) {
                    if (link.target() == null && !(node instanceof Node.HandIn) && !(node instanceof Node.Gift)) {
                        deadEnds++;
                        add(StatsReport.DEAD_ENDS, dialogue.id() + "#" + node.id() + " (" + DialogueChart.kind(node) + ", no \"" + link.field() + "\")");
                        break;
                    }
                }
            }
        }
        if (dialogue.resumable() && dialogue.resume().bridge() != null) {
            Line bridge = dialogue.resume().bridge();
            int count = Texts.words(Texts.plain(bridge.text()));
            lines++;
            words += count;
            countSpeaker(bridge.speaker() != null ? bridge.speaker() : dialogue.defaultSpeaker(), count, dialogue.id().toString());
        }
        Set<String> unreachable = DialogueGraphs.unreachableNodes(dialogue, content.index()).orElse(Set.of());
        for (String node : unreachable) {
            add(StatsReport.UNREACHABLE, dialogue.id() + "#" + node);
        }
        for (List<String> loop : DialogueGraphs.loopsWithoutExit(dialogue)) {
            add(StatsReport.LOOPS, dialogue.id() + ": " + String.join(" → ", loop));
        }
        if (!content.index().isReferenced(dialogue.id()) && !refs.dialogues().containsKey(dialogue.id())) {
            add(StatsReport.UNUSED_DIALOGUES, dialogue.id() + " (no NPC, call, jump, trigger or action points at it)");
        }
        return new StatsReport.DialogueStats(dialogue.id(), dialogue.nodes().size(), lines, choices, words, unreachable.size(), deadEnds);
    }

    private static TextSource prompt(Node node) {
        if (node instanceof Node.HandIn handIn && handIn.prompt() != null) {
            return handIn.prompt();
        }
        if (node instanceof Node.Input input && input.prompt() != null) {
            return input.prompt();
        }
        return TextSource.EMPTY;
    }

    private void collectSpeakers(DialogueDefinition dialogue) {
        markUsed(dialogue.defaultSpeaker());
        if (dialogue.resumable() && dialogue.resume().bridge() != null) {
            markUsed(dialogue.resume().bridge().speaker());
        }
        for (Node node : dialogue.nodes().values()) {
            if (node instanceof Node.Lines lines) {
                lines.lines().forEach(line -> markUsed(line.speaker()));
            } else if (node instanceof Node.Choices choices) {
                markUsed(choices.promptSpeaker());
            }
        }
    }

    private int barks() {
        int total = 0;
        for (BarkSet set : BarkCategoryLoader.all(content).values()) {
            markUsed(set.speaker());
            for (Bark bark : set.barks()) {
                markUsed(bark.speaker());
                if (!scope.includesNonDialogue(set.id())) {
                    continue;
                }
                for (BarkLine line : bark.lines()) {
                    total++;
                    countSpeaker(set.speakerFor(bark), Texts.words(Texts.plain(line.text())), set.id().toString());
                }
            }
        }
        return total;
    }

    private int quests() {
        int total = 0;
        for (QuestDefinition quest : QuestCategoryLoader.lookup(content).quests()) {
            if (!scope.includesNonDialogue(quest.id())) {
                continue;
            }
            total++;
            if (!quest.description().isEmpty()) {
                total++;
            }
            for (QuestStage stage : quest.stages()) {
                if (!stage.journal().isEmpty()) {
                    total++;
                }
                for (ObjectiveDefinition objective : stage.objectives()) {
                    if (!objective.label().isEmpty()) {
                        total++;
                    }
                }
            }
            if (!refs.questStarts().containsKey(quest.id())) {
                add(StatsReport.QUESTS_NEVER_OFFERED, quest.id() + (quest.giver() == null ? "" : " (giver " + quest.giver() + ")"));
            }
        }
        return total;
    }

    private void npcSpeakers() {
        for (NpcDefinition npc : content.npcs()) {
            markUsed(npc.speaker());
        }
    }

    private void triggers() {
        for (TriggerSet set : TriggerCategoryLoader.all(content).values()) {
            for (TriggerDefinition trigger : set.triggers()) {
                markUsed(trigger.speaker());
                if (!scope.includesNonDialogue(set.id())) {
                    continue;
                }
                String where = set.ref(trigger);
                missingTarget(trigger.start()).ifPresent(problem -> add(StatsReport.TRIGGER_TARGETS, where + ": start " + problem));
                if (trigger.npc() != null && content.npc(trigger.npc()).isEmpty()) {
                    add(StatsReport.TRIGGER_TARGETS, where + ": unknown NPC " + trigger.npc());
                }
                if (trigger.event() instanceof TriggerEvent.Quest quest && quest.quest() != null
                        && !content.contains(ContentCategories.QUEST, quest.quest())) {
                    add(StatsReport.TRIGGER_TARGETS, where + ": unknown quest " + quest.quest());
                }
            }
        }
    }

    private java.util.Optional<String> missingTarget(Target target) {
        if (target instanceof Target.Dialogue dialogue) {
            if (content.dialogue(dialogue.dialogue()).isEmpty()) {
                return java.util.Optional.of("unknown dialogue " + dialogue.dialogue());
            }
            if (dialogue.node() != null && content.node(dialogue.dialogue(), dialogue.node()).isEmpty()) {
                return java.util.Optional.of("unknown node " + dialogue.dialogue() + "#" + dialogue.node());
            }
        } else if (target instanceof Target.Trade trade && !content.contains(ContentCategories.TRADE, trade.trade())) {
            return java.util.Optional.of("unknown trade " + trade.trade());
        } else if (target instanceof Target.Sequence sequence && !content.contains(ContentCategories.SEQUENCE, sequence.sequence())) {
            return java.util.Optional.of("unknown sequence " + sequence.sequence());
        }
        return java.util.Optional.empty();
    }

    private void flags() {
        for (FlagTypos.Typo typo : FlagTypos.find(refs)) {
            if (inScope(typo.use().file())) {
                add(StatsReport.FLAG_TYPOS, typo.read() + " is read in " + where(typo.use()) + " but never set; did you mean " + typo.suggestion() + "?");
            }
        }
        for (String flag : refs.readNeverSet()) {
            List<RawRefs.Use> uses = refs.reads().get(flag).stream().filter(use -> inScope(use.file())).toList();
            if (!uses.isEmpty()) {
                add(StatsReport.READ_NEVER_SET, flag + " (read in " + where(uses.get(0)) + more(uses) + ")");
            }
        }
        for (String flag : refs.setNeverRead()) {
            List<RawRefs.Use> uses = refs.sets().get(flag).stream().filter(use -> inScope(use.file())).toList();
            if (!uses.isEmpty()) {
                add(StatsReport.SET_NEVER_READ, flag + " (set in " + where(uses.get(0)) + more(uses) + ")");
            }
        }
        if (!refs.readNeverSet().isEmpty() || !refs.setNeverRead().isEmpty()) {
            notes.add("Flags can also be set or read by commands, KubeJS, other mods and the Talkbox API, which this scan cannot see.");
        }
    }

    private void unused() {
        for (TbId sequence : content.ids(ContentCategories.SEQUENCE)) {
            if (scope.includesNonDialogue(sequence) && !refs.sequences().containsKey(sequence)) {
                add(StatsReport.UNUSED_SEQUENCES, sequence + " (only /talkbox sequence can play it)");
            }
        }
        for (TbId barks : content.ids(ContentCategories.BARK)) {
            if (scope.includesNonDialogue(barks) && !refs.barks().containsKey(barks)) {
                add(StatsReport.UNUSED_BARKS, barks.toString());
            }
        }
    }

    private void speakerFindings() {
        if (pack.speakerFiles().isEmpty()) {
            notes.add("No speaker files were visible, so unused speakers could not be checked (speakers live in resource packs).");
            return;
        }
        Set<TbId> files = pack.speakerFiles().get();
        for (TbId speaker : files) {
            if (scope.includesNonDialogue(speaker) && !usedSpeakers.contains(speaker)) {
                add(StatsReport.UNUSED_SPEAKERS, speaker.toString());
            }
        }
        for (TbId speaker : usedSpeakers) {
            if ((scope.kind() == ExportScope.Kind.ALL || speaker.namespace().equals(scope.namespace())) && !files.contains(speaker)
                    && !SpeakerFiles.BUILT_IN.contains(speaker)) {
                add(StatsReport.MISSING_SPEAKERS, speaker + " (falls back to the default speaker style)");
            }
        }
    }

    private void animationFindings() {
        if (!pack.assets().gestures().isEmpty()) {
            animations(StatsReport.MISSING_GESTURES, AnimationTypos.missing(refs.gestures(), pack.assets().gestures(), AddonTypes.GESTURES));
        }
        if (!pack.assets().emotes().isEmpty()) {
            animations(StatsReport.MISSING_EMOTES, AnimationTypos.missing(refs.emotes(), pack.assets().emotes(), AddonTypes.EMOTES));
        }
    }

    private void animations(String section, Map<TbId, List<RawRefs.Use>> missing) {
        missing.forEach((id, uses) -> {
            List<RawRefs.Use> shown = uses.stream().filter(use -> scope.includesNonDialogue(use.file().id())).toList();
            if (!shown.isEmpty()) {
                add(section, id + " (used in " + where(shown.get(0)) + more(shown) + ")");
            }
        });
    }

    private void modelFindings() {
        Map<TbId, Set<String>> poses = new TreeMap<>();
        for (NpcDefinition npc : content.npcs()) {
            if (scope.includesNonDialogue(npc.id())) {
                collectModels(npc, poses);
            }
        }
        if (pack.modelFiles().isEmpty()) {
            if (!poses.isEmpty()) {
                notes.add("No model files were visible, so NPC models could not be checked (models live in resource packs).");
            }
            return;
        }
        Map<TbId, ModelFiles.Model> files = pack.modelFiles().get();
        files.forEach((id, model) -> {
            if (scope.includesNonDialogue(id)) {
                model.problems().forEach(problem -> add(StatsReport.MODEL_PROBLEMS, id + ": " + problem));
                if (!poses.containsKey(id)) {
                    add(StatsReport.UNUSED_MODELS, id.toString());
                }
            }
        });
        poses.forEach((id, used) -> {
            ModelFiles.Model model = files.get(id);
            if (model == null) {
                add(StatsReport.MISSING_MODELS, id + " (the NPC shows its disguise or skin instead)");
            } else if (model.animations() != null) {
                used.stream().filter(pose -> !model.animations().has(pose))
                        .forEach(pose -> add(StatsReport.MODEL_POSES, id + ": " + pose + " (plays another animation instead)"));
            }
        });
    }

    private static void collectModels(NpcDefinition npc, Map<TbId, Set<String>> poses) {
        List<NpcDefinition.Appearance> looks = new ArrayList<>();
        looks.add(npc.appearance());
        npc.variants().forEach(variant -> {
            if (variant.appearance() != null) {
                looks.add(variant.appearance());
            }
        });
        Set<String> scheduled = new TreeSet<>();
        if (npc.plan().idle().usesPose()) {
            scheduled.add(npc.plan().idle().name());
        }
        npc.plan().schedule().forEach(block -> {
            if (block.activity().usesPose()) {
                scheduled.add(block.activity() instanceof Activity.Stand stand ? stand.pose() : block.activity().name());
            }
        });
        for (NpcDefinition.Appearance look : looks) {
            if (look.model() != null) {
                Set<String> used = poses.computeIfAbsent(look.model(), id -> new TreeSet<>());
                addPose(look.pose(), used);
                scheduled.forEach(pose -> addPose(pose, used));
            }
        }
    }

    private static void addPose(String raw, Set<String> used) {
        String pose = ModelStates.pose(raw);
        if (!pose.equals(ModelStates.STAND)) {
            used.add(pose);
        }
    }

    private void templates() {
        long instances = content.templates().instances().keySet().stream().filter(scope::includes).count();
        if (instances > 0) {
            long used = content.templates().instances().values().stream().filter(instance -> scope.includes(instance.dialogue()))
                    .map(TemplateInstance::template).distinct().count();
            notes.add(instances + " dialogue(s) are built from " + used + " template(s); each one counts in full.");
        }
    }

    private void failedFiles() {
        for (ContentKey key : pack.raw().keySet()) {
            if (content.categories().contains(key.category()) && !content.contains(key) && scope.includes(key.id())) {
                add(StatsReport.FAILED_FILES, key + " (see /talkbox lint)");
            }
        }
    }

    private void markUsed(TbId speaker) {
        if (speaker != null) {
            usedSpeakers.add(speaker);
        }
    }

    private void countSpeaker(TbId speaker, int words, String source) {
        String key = speaker == null ? "" : speaker.toString();
        int[] counts = speakerCounts.computeIfAbsent(key, k -> new int[2]);
        counts[0]++;
        counts[1] += words;
        speakerSources.computeIfAbsent(key, k -> new TreeSet<>()).add(source);
    }

    private boolean inScope(ContentKey file) {
        if (scope.kind() == ExportScope.Kind.DIALOGUE) {
            return file.category().equals(ContentCategories.DIALOGUE) && scope.includes(file.id());
        }
        return scope.includes(file.id());
    }

    private static String where(RawRefs.Use use) {
        return use.file().category() + " " + use.file().id() + (use.location().isEmpty() ? "" : " " + use.location());
    }

    private static String more(List<RawRefs.Use> uses) {
        return uses.size() > 1 ? " and " + (uses.size() - 1) + " more" : "";
    }

    private void add(String section, String item) {
        findings.computeIfAbsent(section, key -> new ArrayList<>()).add(item);
    }
}
