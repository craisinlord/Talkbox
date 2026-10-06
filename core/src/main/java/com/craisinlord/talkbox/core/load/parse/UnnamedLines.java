package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.content.Choice;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.content.TextSource;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;

final class UnnamedLines {
    private UnnamedLines() {}

    static void warn(DialogueDefinition dialogue, JsonObject nodes, ParseContext ctx) {
        if (!needsStableKeys(dialogue)) {
            return;
        }
        for (Node node : dialogue.nodes().values()) {
            JsonElement json = nodes.get(node.id());
            ParseContext nodeCtx = ctx.at(node.id());
            if (node instanceof Node.Lines lines) {
                warn("line", lines.lines().stream().map(Line::text).toList(), list(json, "lines"), nodeCtx.at("lines"));
            } else if (node instanceof Node.Choices choices) {
                warn("choice", choices.choices().stream().map(Choice::text).toList(), list(json, "choices"), nodeCtx.at("choices"));
            }
        }
    }

    private static void warn(String what, List<TextSource> texts, JsonElement json, ParseContext ctx) {
        for (int i = 0; i < texts.size(); i++) {
            JsonElement element = json.isJsonArray() ? json.getAsJsonArray().get(i) : json;
            if (texts.get(i) instanceof TextSource.Literal && !StableKeys.isNamed(element)) {
                ctx.at(i).warn("This " + what + " has no \"id\"; the dialogue is translated or voiced, so give every " + what
                        + " an id that survives changing its text");
            }
        }
    }

    private static JsonElement list(JsonElement node, String field) {
        return node.isJsonObject() ? node.getAsJsonObject().get(field) : node;
    }

    private static boolean needsStableKeys(DialogueDefinition dialogue) {
        for (Node node : dialogue.nodes().values()) {
            if (node instanceof Node.Lines lines) {
                for (Line line : lines.lines()) {
                    if (line.voiceClip() != null || line.text() instanceof TextSource.Translated) {
                        return true;
                    }
                }
            } else if (node instanceof Node.Choices choices) {
                if (choices.prompt() instanceof TextSource.Translated) {
                    return true;
                }
                for (Choice choice : choices.choices()) {
                    if (choice.text() instanceof TextSource.Translated) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}
