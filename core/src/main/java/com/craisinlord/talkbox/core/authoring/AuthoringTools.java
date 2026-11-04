package com.craisinlord.talkbox.core.authoring;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class AuthoringTools {
    public static final List<String> SCRIPT_FORMATS = List.of("csv", "md");
    public static final List<String> GRAPH_FORMATS = List.of("mermaid", "html");
    public static final List<String> LANG_FORMATS = List.of("json", "report");
    public static final int CHAT_ITEMS_PER_SECTION = 4;
    private static final int CHAT_LIST = 200;

    public record Outcome(boolean success, List<String> lines) {
        public Outcome {
            lines = List.copyOf(lines);
        }

        static Outcome ok(String line) {
            return new Outcome(true, List.of(line));
        }

        static Outcome failed(String line) {
            return new Outcome(false, List.of(line));
        }
    }

    private final AuthoringPack pack;
    private final AuthoringExports exports;

    public AuthoringTools(AuthoringPack pack, AuthoringExports exports) {
        this.pack = Objects.requireNonNull(pack, "pack");
        this.exports = Objects.requireNonNull(exports, "exports");
    }

    public AuthoringPack pack() {
        return pack;
    }

    public Outcome exportScript(String scopeText, String formatText) {
        try {
            ExportScope scope = ExportScope.resolve(scopeText, pack.content());
            ScriptExport.Format format = ScriptExport.Format.parse(formatText);
            ScriptExport.Script script = ScriptExport.build(pack, scope);
            List<ScriptRow> rows = script.rows();
            int words = rows.stream().mapToInt(ScriptRow::words).sum();
            AuthoringExports.Written written = exports.write("script", scope, format.extension(), ScriptExport.render(script, format));
            return Outcome.ok("Wrote the script for " + scope.describe() + " (" + rows.size() + " rows, " + words + " words) to " + written.file());
        } catch (IllegalArgumentException e) {
            return Outcome.failed(e.getMessage());
        } catch (IOException e) {
            return Outcome.failed("Could not write the script export to " + exports.folder() + ": " + e.getMessage());
        }
    }

    public Outcome exportGraph(String scopeText, String formatText) {
        try {
            if (scopeText == null || scopeText.isBlank()) {
                throw new IllegalArgumentException("Name a dialogue id or a namespace to graph");
            }
            ExportScope scope = ExportScope.resolve(scopeText, pack.content());
            GraphExport.Format format = GraphExport.Format.parse(formatText);
            GraphExport graph = GraphExport.of(pack, scope);
            if (graph.charts().isEmpty()) {
                return Outcome.failed("No dialogues in " + scope.describe());
            }
            AuthoringExports.Written written = exports.write("graph", scope, format.extension(), graph.render(format));
            List<String> lines = new ArrayList<>();
            lines.add("Wrote the " + (format == GraphExport.Format.HTML ? "HTML" : "Mermaid") + " graph of " + scope.describe() + " ("
                    + graph.charts().size() + " dialogue(s)) to " + written.file());
            if (format == GraphExport.Format.HTML) {
                lines.add("The page loads Mermaid " + GraphExport.MERMAID_VERSION + " from jsdelivr; offline it shows node tables and the diagram source");
            }
            return new Outcome(true, lines);
        } catch (IllegalArgumentException e) {
            return Outcome.failed(e.getMessage());
        } catch (IOException e) {
            return Outcome.failed("Could not write the graph export to " + exports.folder() + ": " + e.getMessage());
        }
    }

    public boolean hasTranslations() {
        return !pack.langKeys().uses().isEmpty();
    }

    public Outcome exportLang(String scopeText, String formatText) {
        try {
            ExportScope scope = ExportScope.resolve(scopeText, pack.content());
            if (LangExport.Format.parse(formatText) == LangExport.Format.REPORT) {
                LangReport report = LangReport.compute(pack, scope);
                AuthoringExports.Written written = exports.write("lang-report", scope, "md", report.markdown());
                List<String> lines = new ArrayList<>(report.chatLines());
                lines.add("Wrote the translation report to " + written.file());
                return new Outcome(true, lines);
            }
            LangExport lang = LangExport.build(pack, scope);
            if (lang.entries().isEmpty() && lang.withoutText().isEmpty()) {
                return Outcome.failed("No \"translate\" texts in " + scope.describe());
            }
            AuthoringExports.Written written = exports.write("lang", scope, "json", lang.render());
            List<String> lines = new ArrayList<>();
            lines.add("Wrote " + lang.entries().size() + " translation key(s) of " + scope.describe() + " to " + written.file());
            if (!lang.withoutText().isEmpty()) {
                lines.add(lang.withoutText().size() + " key(s) have no fallback and are not in the file: "
                        + Texts.shorten(String.join(", ", lang.withoutText()), CHAT_LIST));
            }
            return new Outcome(true, lines);
        } catch (IllegalArgumentException e) {
            return Outcome.failed(e.getMessage());
        } catch (IOException e) {
            return Outcome.failed("Could not write the lang export to " + exports.folder() + ": " + e.getMessage());
        }
    }

    public Outcome stats(String scopeText) {
        try {
            ExportScope scope = ExportScope.resolve(scopeText, pack.content());
            return new Outcome(true, PackStats.compute(pack, scope).chatLines(CHAT_ITEMS_PER_SECTION));
        } catch (IllegalArgumentException e) {
            return Outcome.failed(e.getMessage());
        }
    }

    public Outcome exportStats(String scopeText) {
        try {
            ExportScope scope = ExportScope.resolve(scopeText, pack.content());
            StatsReport report = PackStats.compute(pack, scope);
            AuthoringExports.Written written = exports.write("stats", scope, "md", report.markdown());
            return Outcome.ok("Wrote stats for " + scope.describe() + " (" + report.findingCount() + " finding(s)) to " + written.file());
        } catch (IllegalArgumentException e) {
            return Outcome.failed(e.getMessage());
        } catch (IOException e) {
            return Outcome.failed("Could not write the stats export to " + exports.folder() + ": " + e.getMessage());
        }
    }
}
