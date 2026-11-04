package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.content.Target;
import java.util.List;

final class GraphHtml {
    private static final String STYLE = String.join("\n",
            ":root{--bg:#fbfaf7;--fg:#1f2328;--muted:#656d76;--line:#d8dee4;--card:#ffffff;--accent:#8a5a00;--warn:#b42318}",
            "@media (prefers-color-scheme: dark){:root{--bg:#16181c;--fg:#e6e6e6;--muted:#9aa4af;--line:#30363d;--card:#1e2126;--accent:#f0b429;--warn:#ff7b72}}",
            "*{box-sizing:border-box}body{margin:0;background:var(--bg);color:var(--fg);font:15px/1.5 system-ui,-apple-system,Segoe UI,sans-serif}",
            "header,main{max-width:1200px;margin:0 auto;padding:16px}h1{font-size:1.5rem;margin:0 0 4px}h2{font-size:1.2rem;margin:0}",
            "a{color:var(--accent)}.muted{color:var(--muted)}nav ul{columns:2 260px;padding-left:18px}",
            "section.dialogue{background:var(--card);border:1px solid var(--line);border-radius:10px;padding:16px;margin:0 0 24px}",
            ".graph{overflow-x:auto;margin:12px 0;padding:8px;border:1px dashed var(--line);border-radius:8px;background:#ffffff}",
            "table{border-collapse:collapse;width:100%;font-size:.9rem}th,td{border-top:1px solid var(--line);padding:6px 8px;text-align:left;vertical-align:top}",
            "th{color:var(--muted);font-weight:600}code{font-family:ui-monospace,Consolas,monospace;font-size:.85em}",
            ".tag{display:inline-block;border:1px solid var(--line);border-radius:999px;padding:0 8px;font-size:.8em;color:var(--muted)}",
            ".warn{color:var(--warn)}pre.offline{white-space:pre-wrap;font-size:.8rem}tr:target{outline:2px solid var(--accent)}",
            "@media (max-width:640px){th:nth-child(4),td:nth-child(4){display:none}}");

    private GraphHtml() {}

    static String render(GraphExport export) {
        StringBuilder out = new StringBuilder();
        String title = "Talkbox graph: " + export.scope().describe();
        out.append("<!doctype html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
                .append("<title>").append(html(title)).append("</title>\n<style>\n").append(STYLE).append("\n</style>\n</head>\n<body>\n");
        out.append("<header><h1>").append(html(title)).append("</h1><p class=\"muted\">").append(export.charts().size())
                .append(" dialogue(s). Diagrams are drawn by Mermaid ").append(GraphExport.MERMAID_VERSION)
                .append(" from a pinned CDN; without a connection the node tables below still work and the Mermaid source is shown instead.</p>");
        out.append("<p class=\"muted\">Rectangles are lines, diamonds choices, hexagons branches, double-edged boxes calls, rounded boxes ")
                .append("hand-in, input and gift nodes. Dotted arrows are calls and exits that end the conversation without <code>@end</code>. ")
                .append("Grey dashed nodes are unreachable.</p>");
        if (export.charts().size() > 1) {
            out.append("<nav><ul>");
            for (DialogueChart chart : export.charts()) {
                out.append("<li><a href=\"#").append(DialogueChart.anchor(chart.dialogue().id())).append("\">")
                        .append(html(chart.dialogue().id().toString())).append("</a></li>");
            }
            out.append("</ul></nav>");
        }
        out.append("</header>\n<main>\n");
        for (DialogueChart chart : export.charts()) {
            appendDialogue(out, export, chart);
        }
        out.append("</main>\n<script src=\"").append(GraphExport.MERMAID_URL).append("\"></script>\n<script>\n")
                .append("if (window.mermaid) {\n")
                .append("  mermaid.initialize({ startOnLoad: true, securityLevel: 'loose', theme: 'default', flowchart: { htmlLabels: true, useMaxWidth: false } });\n")
                .append("} else {\n")
                .append("  document.querySelectorAll('pre.mermaid').forEach(function (pre) { pre.className = 'offline'; });\n")
                .append("  document.querySelectorAll('.offline-note').forEach(function (note) { note.hidden = false; });\n")
                .append("}\n</script>\n</body>\n</html>\n");
        return out.toString();
    }

    private static void appendDialogue(StringBuilder out, GraphExport export, DialogueChart chart) {
        out.append("<section class=\"dialogue\" id=\"").append(DialogueChart.anchor(chart.dialogue().id())).append("\">\n<h2><code>")
                .append(html(export.title(chart.dialogue().id()))).append("</code></h2>\n");
        long unreachable = chart.nodes().stream().filter(DialogueChart.ChartNode::unreachable).count();
        out.append("<p class=\"muted\">").append(chart.dialogue().nodes().size()).append(" node(s), ").append(chart.dialogue().entries().size())
                .append(" entr").append(chart.dialogue().entries().size() == 1 ? "y" : "ies");
        if (unreachable > 0) {
            out.append(", <span class=\"warn\">").append(unreachable).append(" unreachable</span>");
        }
        out.append("</p>\n<p class=\"offline-note muted\" hidden>Mermaid could not be loaded; this is the diagram source.</p>\n");
        out.append("<div class=\"graph\"><pre class=\"mermaid\">\n").append(html(export.standalone(chart))).append("</pre></div>\n");
        out.append("<table><thead><tr><th>Node</th><th>Type</th><th>Text</th><th>Exits</th></tr></thead><tbody>\n");
        for (String name : DialogueFlow.order(chart.dialogue(), null)) {
            String chartId = chart.idOf(name);
            DialogueChart.ChartNode node = chart.node(chartId);
            out.append("<tr id=\"").append(DialogueChart.anchor(chart.dialogue().id(), name)).append("\"><td><code>").append(html(name))
                    .append("</code>");
            if (node.unreachable()) {
                out.append(" <span class=\"tag warn\">unreachable</span>");
            }
            if (node.deadEnd()) {
                out.append(" <span class=\"tag\">no exit</span>");
            }
            out.append("</td><td>").append(html(node.kind())).append("</td><td>").append(html(node.text())).append("</td><td>");
            appendExits(out, export, chart, chart.edgesFrom(chartId));
            out.append("</td></tr>\n");
        }
        out.append("</tbody></table>\n</section>\n");
    }

    private static void appendExits(StringBuilder out, GraphExport export, DialogueChart chart, List<DialogueChart.ChartEdge> edges) {
        boolean first = true;
        for (DialogueChart.ChartEdge edge : edges) {
            if (!first) {
                out.append("<br>");
            }
            first = false;
            if (!edge.label().isEmpty()) {
                out.append(html(edge.label())).append(" ");
            }
            out.append("→ ");
            DialogueChart.ChartNode target = chart.node(edge.to());
            String text = edge.target() == null ? "end (no exit)" : edge.target() instanceof Target.Node node ? node.node() : edge.target().toString();
            String href = target == null ? null : export.href(chart, target);
            if (href != null) {
                out.append("<a href=\"").append(href).append("\"><code>").append(html(text)).append("</code></a>");
            } else {
                out.append("<code>").append(html(text)).append("</code>");
            }
        }
    }

    static String html(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
