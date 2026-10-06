package com.craisinlord.talkbox.core.load;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.content.Target;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

public final class ContentIndex {
    public static final ContentIndex EMPTY = build(List.of(), List.of());

    private final Map<TbId, Set<TbId>> npcsByDialogue;
    private final Map<TbId, Set<TbId>> dialoguesByNpc;
    private final Map<TbId, Set<TbId>> referrersByDialogue;
    private final Map<TbId, Set<String>> enteredNodes;
    private final Set<TbId> enteredAtStart;
    private final Map<String, Line> lines;
    private final Map<String, Choice> choices;

    private ContentIndex(Builder builder) {
        this.npcsByDialogue = freeze(builder.npcsByDialogue);
        this.dialoguesByNpc = freeze(builder.dialoguesByNpc);
        this.referrersByDialogue = freeze(builder.referrersByDialogue);
        this.enteredNodes = freezeStrings(builder.enteredNodes);
        this.enteredAtStart = Collections.unmodifiableSet(builder.enteredAtStart);
        this.lines = Collections.unmodifiableMap(builder.lines);
        this.choices = Collections.unmodifiableMap(builder.choices);
    }

    public static ContentIndex build(Collection<NpcDefinition> npcs, Collection<DialogueDefinition> dialogues) {
        Builder builder = new Builder();
        for (NpcDefinition npc : npcs) {
            builder.npc(npc);
        }
        for (DialogueDefinition dialogue : dialogues) {
            builder.dialogue(dialogue);
        }
        return new ContentIndex(builder);
    }

    public static Set<TbId> dialoguesOf(NpcDefinition npc) {
        Set<TbId> result = new TreeSet<>();
        addIfPresent(result, npc.dialogue());
        addIfPresent(result, npc.behavior().proximityDialogue());
        for (NpcDefinition.Variant variant : npc.variants()) {
            addIfPresent(result, variant.dialogue());
        }
        return result;
    }

    public Set<TbId> npcsUsing(TbId dialogue) {
        return npcsByDialogue.getOrDefault(dialogue, Set.of());
    }

    public Set<TbId> dialoguesUsedBy(TbId npc) {
        return dialoguesByNpc.getOrDefault(npc, Set.of());
    }

    public Set<TbId> referrersOf(TbId dialogue) {
        return referrersByDialogue.getOrDefault(dialogue, Set.of());
    }

    public Set<String> nodesEnteredFromOutside(TbId dialogue) {
        return enteredNodes.getOrDefault(dialogue, Set.of());
    }

    public boolean enteredAtStart(TbId dialogue) {
        return enteredAtStart.contains(dialogue) || npcsByDialogue.containsKey(dialogue);
    }

    public boolean isReferenced(TbId dialogue) {
        return npcsByDialogue.containsKey(dialogue) || referrersByDialogue.containsKey(dialogue);
    }

    public Optional<Line> line(String contentRef) {
        return Optional.ofNullable(lines.get(contentRef));
    }

    public Optional<Choice> choice(String contentRef) {
        return Optional.ofNullable(choices.get(contentRef));
    }

    public Map<String, Line> lines() {
        return lines;
    }

    public Map<String, Choice> choices() {
        return choices;
    }

    private static void addIfPresent(Set<TbId> set, TbId id) {
        if (id != null) {
            set.add(id);
        }
    }

    private static Map<TbId, Set<TbId>> freeze(Map<TbId, Set<TbId>> map) {
        Map<TbId, Set<TbId>> result = new TreeMap<>();
        map.forEach((key, value) -> result.put(key, Collections.unmodifiableSet(value)));
        return Collections.unmodifiableMap(result);
    }

    private static Map<TbId, Set<String>> freezeStrings(Map<TbId, Set<String>> map) {
        Map<TbId, Set<String>> result = new TreeMap<>();
        map.forEach((key, value) -> result.put(key, Collections.unmodifiableSet(value)));
        return Collections.unmodifiableMap(result);
    }

    private static final class Builder {
        private final Map<TbId, Set<TbId>> npcsByDialogue = new HashMap<>();
        private final Map<TbId, Set<TbId>> dialoguesByNpc = new HashMap<>();
        private final Map<TbId, Set<TbId>> referrersByDialogue = new HashMap<>();
        private final Map<TbId, Set<String>> enteredNodes = new HashMap<>();
        private final Set<TbId> enteredAtStart = new TreeSet<>();
        private final Map<String, Line> lines = new TreeMap<>();
        private final Map<String, Choice> choices = new TreeMap<>();

        void npc(NpcDefinition npc) {
            Set<TbId> used = dialoguesOf(npc);
            dialoguesByNpc.put(npc.id(), used);
            for (TbId dialogue : used) {
                npcsByDialogue.computeIfAbsent(dialogue, key -> new TreeSet<>()).add(npc.id());
            }
        }

        void dialogue(DialogueDefinition dialogue) {
            if (dialogue.resumable() && dialogue.resume().bridge() != null) {
                Line bridge = dialogue.resume().bridge();
                lines.putIfAbsent(dialogue.contentRef(ResumeSettings.BRIDGE_NODE, bridge.key()), bridge);
            }
            for (Entry entry : dialogue.entries()) {
                reference(dialogue.id(), entry.target());
            }
            for (Node node : dialogue.nodes().values()) {
                for (NodeLinks.Link link : NodeLinks.of(node)) {
                    reference(dialogue.id(), link.target());
                }
                if (node instanceof Node.Lines linesNode) {
                    for (Line line : linesNode.lines()) {
                        lines.putIfAbsent(dialogue.contentRef(node.id(), line.key()), line);
                    }
                } else if (node instanceof Node.Choices choicesNode) {
                    for (Choice choice : choicesNode.choices()) {
                        choices.putIfAbsent(dialogue.contentRef(node.id(), choice.key()), choice);
                    }
                }
            }
        }

        private void reference(TbId from, Target target) {
            if (target instanceof Target.Dialogue dialogueTarget) {
                TbId to = dialogueTarget.dialogue();
                if (!to.equals(from)) {
                    referrersByDialogue.computeIfAbsent(to, key -> new TreeSet<>()).add(from);
                }
                if (dialogueTarget.node() == null) {
                    enteredAtStart.add(to);
                } else {
                    enteredNodes.computeIfAbsent(to, key -> new TreeSet<>()).add(dialogueTarget.node());
                }
            }
        }
    }
}
