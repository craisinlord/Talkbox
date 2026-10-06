package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.client.camera.CameraPresets;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.ResumeSettings;
import com.craisinlord.talkbox.core.load.ContentIndex;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.NodeLinks;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

final class DialogueLint {
    private final LintLimits limits;
    private final TargetCheck targets;
    private final TextCheck text;
    private final ContentIndex index;
    private final ContentSet content;

    DialogueLint(LintLimits limits, TargetCheck targets, TextCheck text, ContentSet content) {
        this.limits = limits;
        this.targets = targets;
        this.text = text;
        this.content = content;
        this.index = content.index();
    }

    void check(DialogueDefinition dialogue, LintSink sink) {
        if (dialogue.nodes().size() > limits.maxNodesPerDialogue()) {
            sink.error("nodes", "Too many nodes: " + dialogue.nodes().size() + " (limit " + limits.maxNodesPerDialogue() + ")");
        }
        checkEntries(dialogue, sink);
        for (Node node : dialogue.nodes().values()) {
            checkNode(dialogue, node, sink);
        }
        checkResume(dialogue, sink);
        checkCast(dialogue, sink);
        checkCamera(dialogue, sink);
        GraphCheck graph = new GraphCheck(dialogue);
        graph.checkReachability(index, sink);
        graph.checkLoops(sink);
        text.check(dialogue, sink);
    }

    private void checkEntries(DialogueDefinition dialogue, LintSink sink) {
        List<Entry> entries = dialogue.entries();
        if (entries.isEmpty()) {
            return;
        }
        duplicates(entries, Entry::key, i -> "entries[" + i + "].id", "entry", sink);
        int fallbackPriority = Integer.MIN_VALUE;
        for (Entry entry : entries) {
            if (entry.fallback()) {
                fallbackPriority = Math.max(fallbackPriority, entry.priority());
            }
        }
        if (fallbackPriority == Integer.MIN_VALUE) {
            sink.error("entries", "No fallback entry: every entry has a \"when\". Add a last entry without \"when\" so the conversation always has a start");
        }
        for (int i = 0; i < entries.size(); i++) {
            Entry entry = entries.get(i);
            targets.check(dialogue, entry.target(), "entries[" + i + "].goto", sink);
            if (!entry.fallback() && entry.priority() < fallbackPriority) {
                sink.warning("entries[" + i + "]", "Entry can never be chosen: a fallback entry has a higher priority (" + fallbackPriority + " > " + entry.priority() + ")");
            }
        }
    }

    private void checkNode(DialogueDefinition dialogue, Node node, LintSink sink) {
        String base = "nodes." + node.id();
        for (NodeLinks.Link link : NodeLinks.of(node)) {
            if (link.target() != null) {
                targets.check(dialogue, link.target(), base + "." + link.field(), sink);
            }
        }
        if (node instanceof Node.Lines lines) {
            if (lines.lines().size() > limits.maxLinesPerNode()) {
                sink.error(base + ".lines", "Too many lines: " + lines.lines().size() + " (limit " + limits.maxLinesPerNode() + ")");
            }
            duplicates(lines.lines(), Line::key, i -> base + ".lines[" + i + "]", "line", sink);
        } else if (node instanceof Node.Choices choices) {
            if (choices.choices().size() > limits.maxChoicesPerNode()) {
                sink.error(base + ".choices", "Too many choices: " + choices.choices().size() + " (limit " + limits.maxChoicesPerNode() + ")");
            }
            duplicates(choices.choices(), Choice::key, i -> base + ".choices[" + i + "]", "choice", sink);
        }
    }

    private void checkCast(DialogueDefinition dialogue, LintSink sink) {
        for (int i = 0; i < dialogue.cast().size(); i++) {
            if (content.npc(dialogue.cast().get(i)).isEmpty()) {
                sink.error("cast[" + i + "]", "Unknown NPC '" + dialogue.cast().get(i) + "'");
            }
        }
    }

    private static void checkCamera(DialogueDefinition dialogue, LintSink sink) {
        String problem = dialogue.camera() == null ? null : CameraPresets.unknownProblem(dialogue.camera());
        if (problem != null) {
            sink.warning("camera", problem + "; the default camera is used");
        }
    }

    private static void checkResume(DialogueDefinition dialogue, LintSink sink) {
        if (!dialogue.resumable()) {
            return;
        }
        ResumeSettings resume = dialogue.resume();
        for (String checkpoint : resume.checkpoints()) {
            if (dialogue.node(checkpoint).isEmpty()) {
                sink.error("resume.checkpoints", "Unknown node '" + checkpoint + "'");
            }
        }
        if (resume.bridgeNode() != null && dialogue.node(resume.bridgeNode()).isEmpty()) {
            sink.error("resume.bridge_node", "Unknown node '" + resume.bridgeNode() + "'");
        }
    }

    private static <T> void duplicates(List<T> items, Function<T, String> key, Function<Integer, String> location, String what, LintSink sink) {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < items.size(); i++) {
            String value = key.apply(items.get(i));
            if (!seen.add(value)) {
                sink.error(location.apply(i), "Duplicate " + what + " id '" + value + "'; ids must be unique within their list");
            }
        }
    }
}
