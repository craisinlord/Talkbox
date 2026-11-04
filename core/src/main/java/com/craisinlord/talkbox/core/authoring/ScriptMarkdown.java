package com.craisinlord.talkbox.core.authoring;

import java.util.List;

public final class ScriptMarkdown {
    private ScriptMarkdown() {}

    public static String render(ScriptExport.Script script) {
        StringBuilder out = new StringBuilder();
        List<ScriptRow> all = script.rows();
        int words = all.stream().mapToInt(ScriptRow::words).sum();
        out.append("# Talkbox script: ").append(script.scope().describe()).append("\n\n");
        out.append(all.size()).append(" rows, ").append(words).append(" words. Line ids are stable: `dialogue#node:line`. ")
                .append("Markup is shown under the plain text when it differs.\n\n");
        appendContents(out, script);
        for (ScriptExport.Section section : script.sections()) {
            appendSection(out, section);
        }
        return out.toString();
    }

    private static void appendContents(StringBuilder out, ScriptExport.Script script) {
        if (script.sections().size() < 2) {
            return;
        }
        out.append("## Contents\n\n");
        for (ScriptExport.Section section : script.sections()) {
            out.append("- [").append(section.kind()).append(' ').append(escape(section.title())).append("](#")
                    .append(anchor(section)).append(") (").append(section.rows().size()).append(" rows)\n");
        }
        out.append('\n');
    }

    private static void appendSection(StringBuilder out, ScriptExport.Section section) {
        out.append("<a id=\"").append(anchor(section)).append("\"></a>\n\n");
        out.append("## ").append(capitalize(section.kind())).append(" `").append(section.title()).append("`\n\n");
        for (String detail : section.details()) {
            out.append("- ").append(escape(detail)).append('\n');
        }
        if (!section.details().isEmpty()) {
            out.append('\n');
        }
        String node = null;
        boolean open = false;
        for (ScriptRow row : section.rows()) {
            if (!row.node().equals(node)) {
                node = row.node();
                if (open) {
                    out.append('\n');
                }
                if (!node.isEmpty()) {
                    out.append("### ").append(escape(node)).append("\n\n");
                }
                out.append("| ID | Kind | Speaker | Text | If | Next | Voice / mood | Notes |\n");
                out.append("|---|---|---|---|---|---|---|---|\n");
                open = true;
            }
            out.append("| `").append(shortId(row)).append("` | ").append(row.kind()).append(" | ").append(cell(speaker(row))).append(" | ")
                    .append(textCell(row)).append(" | ").append(cell(row.condition())).append(" | ").append(cell(next(row))).append(" | ")
                    .append(cell(voice(row))).append(" | ").append(cell(row.notes())).append(" |\n");
        }
        if (open) {
            out.append('\n');
        }
    }

    private static String textCell(ScriptRow row) {
        String plain = cell(row.plain());
        if (!row.translateKey().isEmpty()) {
            plain = plain + "<br>`" + row.translateKey().replace("`", "'") + "`";
        }
        if (!row.text().equals(row.plain()) && !row.text().isEmpty()) {
            plain = plain + "<br><sub>" + cell(row.text()) + "</sub>";
        }
        return plain;
    }

    private static String speaker(ScriptRow row) {
        if (row.speakerName().isEmpty()) {
            return row.speaker();
        }
        return row.speakerName() + " (" + row.speaker() + ")";
    }

    private static String next(ScriptRow row) {
        if (!row.choices().isEmpty()) {
            return row.choices();
        }
        return row.next();
    }

    private static String voice(ScriptRow row) {
        return ScriptExport.joinNotes(row.voice(), row.mood());
    }

    private static String shortId(ScriptRow row) {
        int hash = row.id().indexOf('#');
        return (hash >= 0 ? row.id().substring(hash + 1) : row.id()).replace("`", "'");
    }

    private static String anchor(ScriptExport.Section section) {
        StringBuilder out = new StringBuilder(section.kind()).append('-');
        for (char c : section.title().toCharArray()) {
            out.append(Character.isLetterOrDigit(c) ? c : '-');
        }
        return out.toString();
    }

    private static String capitalize(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    static String cell(String text) {
        return escape(text).replace("\r\n", "<br>").replace("\n", "<br>").replace("|", "\\|");
    }

    static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
