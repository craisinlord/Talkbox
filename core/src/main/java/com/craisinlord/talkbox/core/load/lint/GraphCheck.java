package com.craisinlord.talkbox.core.load.lint;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentIndex;
import com.craisinlord.talkbox.core.load.NodeLinks;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class GraphCheck {
    private final DialogueDefinition dialogue;
    private final Map<String, Set<String>> edges = new LinkedHashMap<>();

    GraphCheck(DialogueDefinition dialogue) {
        this.dialogue = dialogue;
        for (Node node : dialogue.nodes().values()) {
            Set<String> targets = new LinkedHashSet<>();
            for (NodeLinks.Link link : NodeLinks.of(node)) {
                if (!link.isCall() && link.target() instanceof Target.Node next && dialogue.nodes().containsKey(next.node())) {
                    targets.add(next.node());
                }
            }
            edges.put(node.id(), targets);
        }
    }

    void checkReachability(ContentIndex index, LintSink sink) {
        Set<String> unreachable = unreachable(index);
        if (unreachable == null) {
            if (!dialogue.nodes().isEmpty()) {
                sink.info("", "Dialogue is never used: it has no entries and nothing calls or jumps into it");
            }
            return;
        }
        for (String node : unreachable) {
            sink.warning("nodes." + node, "Node '" + node + "' is unreachable: no entry or link leads to it");
        }
    }

    Set<String> unreachable(ContentIndex index) {
        Set<String> roots = new LinkedHashSet<>();
        for (Entry entry : dialogue.entries()) {
            if (entry.target() instanceof Target.Node node) {
                roots.add(node.node());
            }
        }
        roots.addAll(index.nodesEnteredFromOutside(dialogue.id()));
        if (dialogue.resumable() && dialogue.resume().bridgeNode() != null) {
            roots.add(dialogue.resume().bridgeNode());
        }
        if (dialogue.entries().isEmpty() && roots.isEmpty()) {
            return null;
        }
        Set<String> reached = new LinkedHashSet<>();
        Deque<String> queue = new ArrayDeque<>();
        for (String root : roots) {
            if (edges.containsKey(root) && reached.add(root)) {
                queue.add(root);
            }
        }
        while (!queue.isEmpty()) {
            for (String next : edges.get(queue.poll())) {
                if (reached.add(next)) {
                    queue.add(next);
                }
            }
        }
        Set<String> unreachable = new LinkedHashSet<>();
        for (String node : dialogue.nodes().keySet()) {
            if (!reached.contains(node)) {
                unreachable.add(node);
            }
        }
        return unreachable;
    }

    void checkLoops(LintSink sink) {
        for (List<String> component : trappedLoops()) {
            String members = component.size() == 1 ? "Node '" + component.get(0) + "' links back to itself" : "Nodes " + String.join(", ", component) + " form a loop";
            sink.warning("nodes." + component.get(0), members + " with no way out: no choice, @end, or link leaving the loop");
        }
    }

    List<List<String>> trappedLoops() {
        List<List<String>> trapped = new ArrayList<>();
        for (List<String> component : new Tarjan().components()) {
            if (isCycle(component) && !canLeave(component)) {
                trapped.add(component);
            }
        }
        return trapped;
    }

    private boolean isCycle(List<String> component) {
        return component.size() > 1 || edges.get(component.get(0)).contains(component.get(0));
    }

    private boolean canLeave(List<String> component) {
        Set<String> members = new LinkedHashSet<>(component);
        for (String id : component) {
            Node node = dialogue.nodes().get(id);
            if (NodeLinks.isInteractive(node)) {
                return true;
            }
            for (NodeLinks.Link link : NodeLinks.of(node)) {
                if (link.isCall()) {
                    continue;
                }
                if (!(link.target() instanceof Target.Node next) || !members.contains(next.node())) {
                    return true;
                }
            }
        }
        return false;
    }

    private record Visit(String node, Iterator<String> rest) {}

    private final class Tarjan {
        private final Map<String, Integer> order = new HashMap<>();
        private final Map<String, Integer> indexOf = new HashMap<>();
        private final Map<String, Integer> lowLink = new HashMap<>();
        private final Deque<String> stack = new ArrayDeque<>();
        private final Set<String> onStack = new LinkedHashSet<>();
        private final List<List<String>> result = new ArrayList<>();
        private int counter;

        List<List<String>> components() {
            for (String node : edges.keySet()) {
                order.put(node, order.size());
            }
            for (String node : edges.keySet()) {
                if (!indexOf.containsKey(node)) {
                    visit(node);
                }
            }
            return result;
        }

        private void visit(String start) {
            Deque<Visit> open = new ArrayDeque<>();
            open.push(enter(start));
            while (!open.isEmpty()) {
                Visit visit = open.peek();
                if (visit.rest().hasNext()) {
                    String next = visit.rest().next();
                    if (!indexOf.containsKey(next)) {
                        open.push(enter(next));
                    } else if (onStack.contains(next)) {
                        lowLink.merge(visit.node(), indexOf.get(next), Math::min);
                    }
                    continue;
                }
                open.pop();
                leave(visit.node());
                if (!open.isEmpty()) {
                    lowLink.merge(open.peek().node(), lowLink.get(visit.node()), Math::min);
                }
            }
        }

        private Visit enter(String node) {
            indexOf.put(node, counter);
            lowLink.put(node, counter);
            counter++;
            stack.push(node);
            onStack.add(node);
            return new Visit(node, edges.get(node).iterator());
        }

        private void leave(String node) {
            if (lowLink.get(node).equals(indexOf.get(node))) {
                List<String> component = new ArrayList<>();
                String member;
                do {
                    member = stack.pop();
                    onStack.remove(member);
                    component.add(member);
                } while (!member.equals(node));
                component.sort(Comparator.comparing(order::get));
                result.add(component);
            }
        }
    }
}
