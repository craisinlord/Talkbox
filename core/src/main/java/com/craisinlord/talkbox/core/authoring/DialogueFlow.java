package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentIndex;
import com.craisinlord.talkbox.core.load.NodeLinks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class DialogueFlow {
    private DialogueFlow() {}

    public static List<String> order(DialogueDefinition dialogue, ContentIndex index) {
        Set<String> ordered = new LinkedHashSet<>();
        for (Entry entry : dialogue.entries()) {
            if (entry.target() instanceof Target.Node node) {
                visit(dialogue, node.node(), ordered);
            }
        }
        if (index != null) {
            for (String node : index.nodesEnteredFromOutside(dialogue.id())) {
                visit(dialogue, node, ordered);
            }
        }
        for (String node : dialogue.nodes().keySet()) {
            visit(dialogue, node, ordered);
        }
        return List.copyOf(ordered);
    }

    private static void visit(DialogueDefinition dialogue, String start, Set<String> ordered) {
        if (!dialogue.nodes().containsKey(start) || ordered.contains(start)) {
            return;
        }
        Deque<String> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            String current = stack.pop();
            if (!ordered.add(current)) {
                continue;
            }
            Node node = dialogue.nodes().get(current);
            List<String> next = new ArrayList<>();
            for (NodeLinks.Link link : NodeLinks.of(node)) {
                if (link.target() instanceof Target.Node target && dialogue.nodes().containsKey(target.node()) && !ordered.contains(target.node())) {
                    next.add(target.node());
                } else if (link.isCall() && link.target() instanceof Target.Dialogue call && call.dialogue().equals(dialogue.id())
                        && call.node() != null && dialogue.nodes().containsKey(call.node()) && !ordered.contains(call.node())) {
                    next.add(call.node());
                }
            }
            for (int i = next.size() - 1; i >= 0; i--) {
                stack.push(next.get(i));
            }
        }
    }
}
