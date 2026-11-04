package com.craisinlord.talkbox.core.authoring;

import java.util.List;

public final class ScriptCsv {
    public static final String BOM = "﻿";
    private static final String NEWLINE = "\r\n";

    private ScriptCsv() {}

    public static String render(ScriptExport.Script script) {
        StringBuilder out = new StringBuilder(BOM);
        appendRow(out, ScriptRow.HEADER);
        for (ScriptRow row : script.rows()) {
            appendRow(out, row.cells());
        }
        return out.toString();
    }

    public static void appendRow(StringBuilder out, List<String> cells) {
        for (int i = 0; i < cells.size(); i++) {
            if (i > 0) {
                out.append(',');
            }
            out.append(cell(cells.get(i)));
        }
        out.append(NEWLINE);
    }

    public static String cell(String value) {
        String text = value == null ? "" : value;
        if (startsLikeFormula(text)) {
            text = "'" + text;
        }
        return '"' + text.replace("\"", "\"\"") + '"';
    }

    private static boolean startsLikeFormula(String text) {
        if (text.isEmpty()) {
            return false;
        }
        char first = text.charAt(0);
        if (first == '=' || first == '+' || first == '@' || first == '\t' || first == '\r') {
            return true;
        }
        if (first == '-') {
            return !isNumber(text);
        }
        return false;
    }

    private static boolean isNumber(String text) {
        try {
            Double.parseDouble(text);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
