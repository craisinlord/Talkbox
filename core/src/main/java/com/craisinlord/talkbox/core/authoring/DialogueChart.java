package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Entry;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.ContentIndex;
import com.craisinlord.talkbox.core.load.NodeLinks;
import com.craisinlord.talkbox.core.load.lint.DialogueGraphs;
import com.craisinlord.talkbox.core.logic.Action;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class DialogueChart {
    public enum Shape { LINES, CHOICE, BRANCH, ACTION, CALL, INTERACT, JUMP, START, END, RETURN, DIALOGUE, TRADE, SEQUENCE, MISSING }

    public enum Style { NORMAL, DOTTED }

    public record ChartNode(String id, String name, Shape shape, String kind, String text, boolean unreachable, boolean deadEnd, Target external) {}

    public record ChartEdge(String from, String to, String label, Style style, String field, Target target) {}

    private static final int TEXT_PREVIEW = 48;
    private static final int LABEL_PREVIEW = 40;

    private final DialogueDefinition dialogue;
    private final String prefix;
    private final Map<String, ChartNode> nodes = new LinkedHashMap<>();
    private final List<ChartEdge> edges = new ArrayList<>();
    private final Map<String, String> nodeIds = new LinkedHashMap<>();
    private final Map<String, String> externals = new LinkedHashMap<>();
    private int missing;

    private DialogueChart(DialogueDefinition dialogue, String prefix) {
        this.dialogue = dialogue;
        this.prefix = prefix;
    }

    public static DialogueChart of(DialogueDefinition dialogue, int index, ContentIndex contentIndex) {
        DialogueChart chart = new DialogueChart(dialogue, "d" + index);
        chart.build(contentIndex);
        return chart;
    }

    public DialogueDefinition dialogue() {
        return dialogue;
    }

    public List<ChartNode> nodes() {
        return List.copyOf(nodes.values());
    }

    public List<ChartEdge> edges() {
        return List.copyOf(edges);
    }

    public String prefix() {
        return prefix;
    }

    public String startId() {
        return prefix + "s";
    }

    public String idOf(String node) {
        return nodeIds.get(node);
    }

    public List<ChartEdge> edgesFrom(String chartId) {
        return edges.stream().filter(edge -> edge.from().equals(chartId)).collect(Collectors.toList());
    }

    public ChartNode node(String chartId) {
        return nodes.get(chartId);
    }

    private void build(ContentIndex index) {
        Set<String> unreachable = index == null ? Set.of() : DialogueGraphs.unreachableNodes(dialogue, index).orElse(Set.of());
        List<String> order = DialogueFlow.order(dialogue, index);
        int counter = 0;
        for (String name : order) {
            nodeIds.put(name, prefix + "n" + counter++);
        }
        if (!dialogue.entries().isEmpty()) {
            nodes.put(startId(), new ChartNode(startId(), "Start", Shape.START, "start", "", false, false, null));
            for (Entry entry : dialogue.entries()) {
                String label = entry.fallback() ? "fallback" : "when " + Texts.shorten(Texts.condition(entry.condition()), LABEL_PREVIEW);
                if (entry.priority() != 0) {
                    label = label + " (priority " + entry.priority() + ")";
                }
                edges.add(new ChartEdge(startId(), targetId(entry.target(), false), label, Style.NORMAL, "entries." + entry.key(), entry.target()));
            }
        }
        String bridge = dialogue.resumable() ? dialogue.resume().bridgeNode() : null;
        if (bridge != null && nodeIds.containsKey(bridge) && !dialogue.entries().isEmpty()) {
            edges.add(new ChartEdge(startId(), nodeIds.get(bridge), "on resume", Style.DOTTED, "resume.bridge_node", new Target.Node(bridge)));
        }
        for (String name : order) {
            Node node = dialogue.nodes().get(name);
            boolean deadEnd = false;
            for (NodeLinks.Link link : NodeLinks.of(node)) {
                if (link.target() == null) {
                    deadEnd = true;
                }
            }
            nodes.put(nodeIds.get(name), new ChartNode(nodeIds.get(name), name, shape(node), kind(node), text(node), unreachable.contains(name), deadEnd,
                    null));
        }
        for (String name : order) {
            Node node = dialogue.nodes().get(name);
            for (NodeLinks.Link link : NodeLinks.of(node)) {
                String label = label(node, link);
                if (link.target() == null) {
                    edges.add(new ChartEdge(nodeIds.get(name), endId(), label.isEmpty() ? "no exit" : label + " (no exit)", Style.DOTTED, link.field(),
                            null));
                } else {
                    edges.add(new ChartEdge(nodeIds.get(name), targetId(link.target(), link.isCall()), label, link.isCall() ? Style.DOTTED : Style.NORMAL,
                            link.field(), link.target()));
                }
            }
        }
    }

    private String targetId(Target target, boolean call) {
        if (target instanceof Target.Node node) {
            String id = nodeIds.get(node.node());
            if (id != null) {
                return id;
            }
            return external("missing:" + node.node(), Shape.MISSING, "missing node", node.node(), target);
        }
        if (target instanceof Target.End) {
            return endId();
        }
        if (target instanceof Target.Return) {
            String id = prefix + "r";
            nodes.putIfAbsent(id, new ChartNode(id, "Return", Shape.RETURN, "return", "", false, false, target));
            return id;
        }
        if (target instanceof Target.Dialogue other) {
            if (other.dialogue().equals(dialogue.id()) && other.node() != null && nodeIds.containsKey(other.node())) {
                return nodeIds.get(other.node());
            }
            return external(target.toString(), Shape.DIALOGUE, call ? "call" : "dialogue", target.toString().substring("@dialogue:".length()), target);
        }
        if (target instanceof Target.Trade trade) {
            return external(target.toString(), Shape.TRADE, "trade", trade.trade().toString(), target);
        }
        if (target instanceof Target.Sequence sequence) {
            return external(target.toString(), Shape.SEQUENCE, "sequence", sequence.sequence().toString(), target);
        }
        return endId();
    }

    private String external(String key, Shape shape, String kind, String text, Target target) {
        String existing = externals.get(key);
        if (existing != null) {
            return existing;
        }
        String id = prefix + "x" + missing++;
        externals.put(key, id);
        nodes.put(id, new ChartNode(id, text, shape, kind, text, false, false, target));
        return id;
    }

    private String endId() {
        String id = prefix + "e";
        nodes.putIfAbsent(id, new ChartNode(id, "End", Shape.END, "end", "", false, false, Target.END));
        return id;
    }

    private static Shape shape(Node node) {
        if (node instanceof Node.Lines) {
            return Shape.LINES;
        }
        if (node instanceof Node.Choices) {
            return Shape.CHOICE;
        }
        if (node instanceof Node.BranchNode) {
            return Shape.BRANCH;
        }
        if (node instanceof Node.ActionNode) {
            return Shape.ACTION;
        }
        if (node instanceof Node.Call) {
            return Shape.CALL;
        }
        if (node instanceof Node.Jump) {
            return Shape.JUMP;
        }
        return Shape.INTERACT;
    }

    static String kind(Node node) {
        if (node instanceof Node.Lines lines) {
            return lines.mode() == Node.LineMode.ALL ? "lines" : "lines (" + lines.mode().name().toLowerCase(java.util.Locale.ROOT) + ")";
        }
        if (node instanceof Node.Choices) {
            return "choice";
        }
        if (node instanceof Node.BranchNode) {
            return "branch";
        }
        if (node instanceof Node.ActionNode) {
            return "action";
        }
        if (node instanceof Node.Call) {
            return "call";
        }
        if (node instanceof Node.HandIn) {
            return "hand_in";
        }
        if (node instanceof Node.Input) {
            return "input";
        }
        if (node instanceof Node.Gift) {
            return "gift";
        }
        if (node instanceof Node.Addon addon) {
            return addon.type().toString();
        }
        return "jump";
    }

    private static String text(Node node) {
        if (node instanceof Node.Lines lines) {
            if (lines.lines().isEmpty()) {
                return "";
            }
            Line first = lines.lines().get(0);
            String text = Texts.shorten(Texts.plain(first.text()), TEXT_PREVIEW);
            return lines.lines().size() > 1 ? text + " (+" + (lines.lines().size() - 1) + ")" : text;
        }
        if (node instanceof Node.Choices choices) {
            return Texts.shorten(Texts.plain(choices.prompt()), TEXT_PREVIEW);
        }
        if (node instanceof Node.ActionNode action) {
            return Texts.shorten(describe(action.actions()), TEXT_PREVIEW);
        }
        if (node instanceof Node.Call call) {
            return call.dialogue() + (call.node() == null ? "" : "#" + call.node());
        }
        if (node instanceof Node.HandIn handIn) {
            return handIn.count() + " × " + handIn.item();
        }
        if (node instanceof Node.Input input) {
            return "→ " + input.variable();
        }
        if (node instanceof Node.Gift gift) {
            return gift.npc() == null ? "" : gift.npc().toString();
        }
        return "";
    }

    private static String label(Node node, NodeLinks.Link link) {
        String field = link.field();
        if (node instanceof Node.Choices choices && field.startsWith("choices[")) {
            Choice choice = choices.choices().get(index(field));
            String text = Texts.shorten(Texts.plain(choice.text()), LABEL_PREVIEW);
            String condition = Texts.condition(choice.condition());
            return condition.isEmpty() ? text : text + " [if " + Texts.shorten(condition, LABEL_PREVIEW) + "]";
        }
        if (node instanceof Node.BranchNode branch && field.startsWith("branches[")) {
            return "if " + Texts.shorten(Texts.condition(branch.branches().get(index(field)).condition()), LABEL_PREVIEW);
        }
        if (node instanceof Node.Call) {
            return field.equals("dialogue") ? "call" : "after call";
        }
        if (node instanceof Node.Lines || node instanceof Node.ActionNode || node instanceof Node.Jump) {
            return "";
        }
        if (node instanceof Node.Input) {
            return field.equals("then") ? "answered" : "invalid";
        }
        if (node instanceof Node.HandIn) {
            return field.equals("on_success") ? "handed in" : "cancelled";
        }
        if (field.equals("on_timeout")) {
            return "timeout";
        }
        if (field.equals("then")) {
            return "otherwise";
        }
        return field.startsWith("on_") ? field.substring(3) : field;
    }

    private static int index(String field) {
        int open = field.indexOf('[');
        int close = field.indexOf(']');
        return Integer.parseInt(field.substring(open + 1, close));
    }

    private static String describe(List<Action> actions) {
        return actions.stream().map(action -> {
            try {
                return action.describe();
            } catch (RuntimeException e) {
                return action.getClass().getSimpleName();
            }
        }).collect(Collectors.joining(", "));
    }

    public static String anchor(TbId dialogue) {
        return "dlg-" + slug(dialogue.toString());
    }

    public static String anchor(TbId dialogue, String node) {
        return "node-" + slug(dialogue.toString()) + "--" + slug(node);
    }

    private static String slug(String text) {
        StringBuilder out = new StringBuilder();
        for (char c : text.toCharArray()) {
            out.append(Character.isLetterOrDigit(c) || c == '_' ? c : '-');
        }
        return out.toString();
    }
}
