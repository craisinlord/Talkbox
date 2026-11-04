package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Target;
import com.craisinlord.talkbox.core.load.template.TemplateSet;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class GraphExport {
    public static final String MERMAID_VERSION = "10.9.1";
    public static final String MERMAID_URL = "https://cdn.jsdelivr.net/npm/mermaid@" + MERMAID_VERSION + "/dist/mermaid.min.js";

    public enum Format {
        MERMAID("mmd"), HTML("html");

        private final String extension;

        Format(String extension) {
            this.extension = extension;
        }

        public String extension() {
            return extension;
        }

        public static Format parse(String text) {
            if (text == null || text.isBlank()) {
                return MERMAID;
            }
            String key = text.strip().toLowerCase(Locale.ROOT);
            if (key.equals("mermaid") || key.equals("mmd")) {
                return MERMAID;
            }
            if (key.equals("html")) {
                return HTML;
            }
            throw new IllegalArgumentException("Unknown graph format '" + text + "' (use mermaid or html)");
        }
    }

    private final List<DialogueChart> charts = new ArrayList<>();
    private final Map<TbId, DialogueChart> byId = new LinkedHashMap<>();
    private final ExportScope scope;
    private final TemplateSet templates;

    private GraphExport(AuthoringPack pack, ExportScope scope) {
        this.scope = scope;
        this.templates = pack.content().templates();
        List<DialogueDefinition> dialogues = pack.content().dialogues().stream()
                .filter(dialogue -> scope.includes(dialogue.id()))
                .sorted(Comparator.comparing(DialogueDefinition::id))
                .toList();
        for (int i = 0; i < dialogues.size(); i++) {
            DialogueChart chart = DialogueChart.of(dialogues.get(i), i, pack.content().index());
            charts.add(chart);
            byId.put(chart.dialogue().id(), chart);
        }
    }

    public static GraphExport of(AuthoringPack pack, ExportScope scope) {
        return new GraphExport(pack, scope);
    }

    public List<DialogueChart> charts() {
        return List.copyOf(charts);
    }

    public ExportScope scope() {
        return scope;
    }

    public String render(Format format) {
        return format == Format.MERMAID ? mermaid() : GraphHtml.render(this);
    }

    public String mermaid() {
        StringBuilder out = new StringBuilder("flowchart TD\n");
        List<String> cross = new ArrayList<>();
        for (DialogueChart chart : charts) {
            out.append("  subgraph ").append(chart.prefix()).append("g[")
                    .append(quote(title(chart.dialogue().id()))).append("]\n");
            appendChart(out, chart, "    ", true, cross, false);
            out.append("  end\n");
        }
        cross.forEach(line -> out.append("  ").append(line).append('\n'));
        appendClasses(out, "  ");
        return out.toString();
    }

    String title(TbId dialogue) {
        return dialogue + templates.instance(dialogue).map(instance -> " (template " + instance.template() + ")").orElse("");
    }

    String standalone(DialogueChart chart) {
        StringBuilder out = new StringBuilder("flowchart TD\n");
        appendChart(out, chart, "  ", false, new ArrayList<>(), true);
        appendClasses(out, "  ");
        return out.toString();
    }

    private void appendChart(StringBuilder out, DialogueChart chart, String indent, boolean combined, List<String> cross, boolean clicks) {
        Map<String, List<String>> classes = new LinkedHashMap<>();
        for (DialogueChart.ChartNode node : chart.nodes()) {
            String redirect = combined ? crossTarget(node) : null;
            if (redirect != null) {
                continue;
            }
            out.append(indent).append(node.id()).append(shape(node)).append('\n');
            classes.computeIfAbsent(className(node), key -> new ArrayList<>()).add(node.id());
            if (clicks) {
                String href = href(chart, node);
                if (href != null) {
                    out.append(indent).append("click ").append(node.id()).append(" href \"").append(href).append("\"\n");
                }
            }
        }
        for (DialogueChart.ChartEdge edge : chart.edges()) {
            DialogueChart.ChartNode target = chart.node(edge.to());
            String redirect = combined && target != null ? crossTarget(target) : null;
            String line = edge.from() + arrow(edge) + (redirect == null ? edge.to() : redirect);
            if (redirect != null) {
                cross.add(line);
            } else {
                out.append(indent).append(line).append('\n');
            }
        }
        classes.forEach((name, ids) -> {
            if (!name.isEmpty()) {
                out.append(indent).append("class ").append(String.join(",", ids)).append(' ').append(name).append('\n');
            }
        });
    }

    private String crossTarget(DialogueChart.ChartNode node) {
        if (node.shape() != DialogueChart.Shape.DIALOGUE || !(node.external() instanceof Target.Dialogue target)) {
            return null;
        }
        DialogueChart other = byId.get(target.dialogue());
        if (other == null) {
            return null;
        }
        if (target.node() == null) {
            return other.dialogue().entries().isEmpty() ? null : other.startId();
        }
        return other.idOf(target.node());
    }

    String href(DialogueChart chart, DialogueChart.ChartNode node) {
        if (node.shape() == DialogueChart.Shape.DIALOGUE && node.external() instanceof Target.Dialogue target) {
            DialogueChart other = byId.get(target.dialogue());
            if (other == null) {
                return null;
            }
            if (target.node() != null && other.idOf(target.node()) != null) {
                return "#" + DialogueChart.anchor(target.dialogue(), target.node());
            }
            return "#" + DialogueChart.anchor(target.dialogue());
        }
        if (chart.dialogue().nodes().containsKey(node.name()) && chart.idOf(node.name()) != null && chart.idOf(node.name()).equals(node.id())) {
            return "#" + DialogueChart.anchor(chart.dialogue().id(), node.name());
        }
        return null;
    }

    private static String arrow(DialogueChart.ChartEdge edge) {
        String head = edge.style() == DialogueChart.Style.DOTTED ? " -.->" : " -->";
        return edge.label().isEmpty() ? head + " " : head + "|" + quote(edge.label()) + "| ";
    }

    private static String shape(DialogueChart.ChartNode node) {
        String label = label(node);
        return switch (node.shape()) {
            case LINES -> "[" + label + "]";
            case CHOICE -> "{" + label + "}";
            case BRANCH -> "{{" + label + "}}";
            case ACTION -> "[/" + label + "/]";
            case CALL -> "[[" + label + "]]";
            case INTERACT -> "([" + label + "])";
            case JUMP -> ">" + label + "]";
            case START -> "((" + quote("Start") + "))";
            case END -> "(((" + quote("End") + ")))";
            case RETURN -> "((" + quote("Return") + "))";
            case DIALOGUE -> "[/" + label + "\\]";
            case TRADE, SEQUENCE -> "[(" + label + ")]";
            case MISSING -> "[" + label + "]";
        };
    }

    private static String label(DialogueChart.ChartNode node) {
        StringBuilder text = new StringBuilder("\"");
        switch (node.shape()) {
            case DIALOGUE -> text.append(escape(node.kind().equals("call") ? "call " : "go to ")).append("<b>").append(escape(node.text())).append("</b>");
            case TRADE -> text.append("Trade<br/>").append(escape(node.text()));
            case SEQUENCE -> text.append("Sequence<br/>").append(escape(node.text()));
            case MISSING -> text.append("missing node<br/>").append(escape(node.text()));
            default -> {
                text.append("<b>").append(escape(node.name())).append("</b>");
                if (!node.kind().startsWith("lines")) {
                    text.append(" <i>").append(escape(node.kind())).append("</i>");
                }
                if (!node.text().isEmpty()) {
                    text.append("<br/>").append(escape(node.text()));
                }
            }
        }
        return text.append('"').toString();
    }

    private static String className(DialogueChart.ChartNode node) {
        if (node.unreachable()) {
            return "unreachable";
        }
        return switch (node.shape()) {
            case CHOICE -> "choice";
            case BRANCH, ACTION, JUMP, CALL -> "logic";
            case INTERACT -> "interact";
            case START, END, RETURN -> "terminal";
            case DIALOGUE, TRADE, SEQUENCE -> "external";
            case MISSING -> "missing";
            default -> "";
        };
    }

    private static void appendClasses(StringBuilder out, String indent) {
        out.append(indent).append("classDef choice fill:#fff3cd,stroke:#b8860b\n");
        out.append(indent).append("classDef logic fill:#e8eaf6,stroke:#5c6bc0\n");
        out.append(indent).append("classDef interact fill:#e0f2f1,stroke:#00897b\n");
        out.append(indent).append("classDef terminal fill:#eeeeee,stroke:#616161\n");
        out.append(indent).append("classDef external fill:#f3e5f5,stroke:#8e24aa\n");
        out.append(indent).append("classDef missing fill:#ffebee,stroke:#c62828,color:#c62828\n");
        out.append(indent).append("classDef unreachable fill:#fafafa,stroke:#9e9e9e,stroke-dasharray:4 3,color:#757575\n");
    }

    static String quote(String text) {
        return "\"" + escape(text) + "\"";
    }

    static String escape(String text) {
        String flat = text.replace('\r', ' ').replace('\n', ' ');
        StringBuilder out = new StringBuilder(flat.length() + 8);
        for (char c : flat.toCharArray()) {
            switch (c) {
                case '#' -> out.append("#35;");
                case '"' -> out.append("#quot;");
                case '<' -> out.append("#lt;");
                case '>' -> out.append("#gt;");
                case '|' -> out.append("#124;");
                case '`' -> out.append("#96;");
                case '&' -> out.append("#amp;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
