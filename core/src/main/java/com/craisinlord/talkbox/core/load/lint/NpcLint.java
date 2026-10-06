package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.load.BarkLint;
import com.craisinlord.talkbox.core.behavior.load.BehaviorLint;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.npc.model.ModelLint;
import com.craisinlord.talkbox.core.relationship.load.RelationshipLint;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class NpcLint {
    private final ContentSet content;
    private final TargetCheck targets;
    private final Map<TbId, List<ContentProblems.Problem>> missingBarks = new HashMap<>();
    private final Map<NpcDefinition.AutoBind, List<NpcDefinition>> autoBinds = new HashMap<>();

    NpcLint(ContentSet content, TargetCheck targets) {
        this.content = content;
        this.targets = targets;
        if (content.categories().contains(ContentCategories.BARK)) {
            for (ContentProblems.Problem problem : BarkLint.missingBarkSets(content)) {
                missingBarks.computeIfAbsent(problem.file(), file -> new ArrayList<>()).add(problem);
            }
        }
        for (NpcDefinition npc : content.npcs()) {
            if (npc.autoBind() != null) {
                autoBinds.computeIfAbsent(npc.autoBind(), bind -> new ArrayList<>()).add(npc);
            }
        }
    }

    void check(NpcDefinition npc, LintSink sink) {
        checkDialogue(npc.dialogue(), "dialogue", sink);
        checkDialogue(npc.behavior().proximityDialogue(), "behavior.proximity_dialogue", sink);
        List<NpcDefinition.Variant> variants = npc.variants();
        Set<String> keys = new HashSet<>();
        boolean anyDialogue = npc.dialogue() != null;
        for (int i = 0; i < variants.size(); i++) {
            NpcDefinition.Variant variant = variants.get(i);
            if (!keys.add(variant.key())) {
                sink.error("variants[" + i + "].id", "Duplicate variant id '" + variant.key() + "'");
            }
            checkDialogue(variant.dialogue(), "variants[" + i + "].dialogue", sink);
            anyDialogue |= variant.dialogue() != null;
        }
        if (!anyDialogue) {
            sink.info("dialogue", "NPC has no dialogue, so players cannot talk to it");
        }
        checkSpeaker(npc, sink);
        checkAutoBind(npc, sink);
        checkBarks(npc, sink);
        BehaviorLint.check(npc, sink);
        ModelLint.check(npc, sink);
        RelationshipLint.checkNpc(npc, content, sink);
    }

    private void checkAutoBind(NpcDefinition npc, LintSink sink) {
        if (npc.autoBind() == null) {
            return;
        }
        String id = npc.id().toString();
        for (NpcDefinition other : autoBinds.getOrDefault(npc.autoBind(), List.of())) {
            if (other.id().toString().compareTo(id) < 0) {
                sink.warning("auto_bind", "Has the same \"auto_bind\" as " + other.id() + ", which wins");
                return;
            }
        }
    }

    private void checkBarks(NpcDefinition npc, LintSink sink) {
        for (ContentProblems.Problem problem : missingBarks.getOrDefault(npc.id(), List.of())) {
            sink.report(problem.severity(), problem.location(), problem.message());
        }
    }

    private void checkDialogue(TbId dialogue, String location, LintSink sink) {
        if (dialogue != null) {
            targets.checkDialogue(dialogue, null, location, sink);
        }
    }

    private void checkSpeaker(NpcDefinition npc, LintSink sink) {
        if (npc.speaker() != null || npc.dialogue() == null) {
            return;
        }
        Optional<DialogueDefinition> dialogue = content.dialogue(npc.dialogue());
        if (dialogue.isPresent() && dialogue.get().defaultSpeaker() == null) {
            sink.info("speaker", "Neither the NPC nor dialogue '" + npc.dialogue() + "' names a speaker; lines without one use the default style");
        }
    }
}
