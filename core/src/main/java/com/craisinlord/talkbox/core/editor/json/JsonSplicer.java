package com.craisinlord.talkbox.core.editor.json;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import java.util.ArrayList;
import java.util.List;

public final class JsonSplicer {
    public record Result(String text, List<TextPatch> patches) {
        public Result {
            patches = List.copyOf(patches);
        }

        public List<TextPatch> undo() {
            List<TextPatch> undo = new ArrayList<>();
            for (int i = patches.size() - 1; i >= 0; i--) {
                undo.add(patches.get(i).inverse());
            }
            return undo;
        }
    }

    private JsonSplicer() {}

    public static Result apply(String text, List<? extends JsonEdit> edits) throws JsonEditException {
        String current = text;
        List<TextPatch> patches = new ArrayList<>();
        for (JsonEdit edit : edits) {
            JsonSpans.Span root = JsonSpans.parse(current);
            TextPatch patch = patch(current, root, JsonStyle.detect(current, root), edit);
            if (!patch.before().equals(patch.after())) {
                patches.add(patch);
                current = patch.apply(current);
            }
        }
        JsonSpans.parse(current);
        return new Result(current, patches);
    }

    public static String replay(String text, List<TextPatch> patches) throws JsonEditException {
        String current = text;
        for (TextPatch patch : patches) {
            current = patch.apply(current);
        }
        return current;
    }

    private static TextPatch patch(String text, JsonSpans.Span root, JsonStyle style, JsonEdit edit) throws JsonEditException {
        if (edit instanceof JsonEdit.Set set) {
            return set(text, JsonSpans.resolve(root, set.path()), style, set.value());
        }
        if (edit instanceof JsonEdit.ReplaceString replace) {
            JsonSpans.Span span = JsonSpans.resolve(root, replace.path());
            if (span.kind() != JsonSpans.Kind.STRING) {
                throw new JsonEditException("There is no text at " + replace.path());
            }
            return span.string().equals(replace.text()) ? replaced(text, span.start(), span.start(), "")
                    : set(text, span, style, new JsonPrimitive(replace.text()));
        }
        if (edit instanceof JsonEdit.Insert insert) {
            return insert(text, container(root, insert.path()), style, insert);
        }
        if (edit instanceof JsonEdit.Remove remove) {
            return remove(text, root, remove.path());
        }
        if (edit instanceof JsonEdit.Move move) {
            return move(text, container(root, move.path()), move);
        }
        return rename(text, root, (JsonEdit.RenameKey) edit);
    }

    private static JsonSpans.Span container(JsonSpans.Span root, JsonPath path) throws JsonEditException {
        JsonSpans.Span span = JsonSpans.resolve(root, path);
        if (!span.isContainer()) {
            throw new JsonEditException("There is no list or object at " + path);
        }
        if (span.duplicateKeys()) {
            throw new JsonEditException("A key appears twice at " + path);
        }
        return span;
    }

    private static TextPatch set(String text, JsonSpans.Span span, JsonStyle style, JsonElement value) {
        return replaced(text, span.start(), span.end(),
                JsonText.write(value, style, JsonStyle.lineIndent(text, span.start()), JsonStyle.column(text, span.start())));
    }

    private static TextPatch insert(String text, JsonSpans.Span container, JsonStyle style, JsonEdit.Insert insert) throws JsonEditException {
        boolean object = container.kind() == JsonSpans.Kind.OBJECT;
        int size = container.size();
        if (insert.index() < 0 || insert.index() > size) {
            throw new JsonEditException("Position " + insert.index() + " is outside " + insert.path());
        }
        if (object != (insert.key() != null)) {
            throw new JsonEditException(object ? "A new field needs a name" : "A list entry has no name");
        }
        if (object && container.indexOf(insert.key()) >= 0) {
            throw new JsonEditException("'" + insert.key() + "' already exists at " + insert.path());
        }
        if (size == 0) {
            return insertFirst(text, container, style, insert);
        }
        String name = object ? JsonText.string(insert.key()) + colon(text, container) : "";
        if (insert.index() == 0) {
            int at = container.childStart(0);
            String gap = size > 1 ? gap(text, container, 1) : opening(text, container, style);
            String value = JsonText.write(insert.value(), style, JsonStyle.lineIndent(text, at), JsonStyle.column(text, at) + name.length());
            return new TextPatch(at, "", name + value + "," + gap);
        }
        int at = container.childEnd(insert.index() - 1);
        int neighbor = insert.index() < size ? insert.index() : size - 1;
        String gap = neighbor > 0 ? gap(text, container, neighbor) : opening(text, container, style);
        boolean ownLine = gap.indexOf('\n') >= 0;
        String indent = ownLine ? gap.substring(gap.lastIndexOf('\n') + 1) : JsonStyle.lineIndent(text, at);
        int column = (ownLine ? indent.length() : JsonStyle.column(text, at) + gap.length() + 1) + name.length();
        return new TextPatch(at, "", "," + gap + name + JsonText.write(insert.value(), style, indent, column));
    }

    private static TextPatch insertFirst(String text, JsonSpans.Span container, JsonStyle style, JsonEdit.Insert insert) {
        boolean object = container.kind() == JsonSpans.Kind.OBJECT;
        String name = object ? JsonText.string(insert.key()) + (style.minified() ? ":" : ": ") : "";
        String pad = object && !style.minified() ? " " : "";
        String inline = pad + name + JsonText.inline(insert.value(), style.minified()) + pad;
        int from = container.start() + 1;
        int to = container.end() - 1;
        if (style.minified() || JsonStyle.column(text, from) + inline.length() + 1 <= JsonStyle.MAX_COLUMNS) {
            return replaced(text, from, to, inline);
        }
        String indent = JsonStyle.lineIndent(text, container.start());
        String inner = indent + style.indent();
        return replaced(text, from, to, style.newline() + inner + name
                + JsonText.write(insert.value(), style, inner, inner.length() + name.length()) + style.newline() + indent);
    }

    private static TextPatch remove(String text, JsonSpans.Span root, JsonPath path) throws JsonEditException {
        if (path.isRoot()) {
            throw new JsonEditException("The whole file cannot be removed");
        }
        JsonSpans.Span container = container(root, path.parent());
        JsonSpans.resolve(root, path);
        int index = path.last() instanceof JsonPath.Key key ? container.indexOf(key.name()) : ((JsonPath.Index) path.last()).index();
        int size = container.size();
        if (size == 1) {
            return replaced(text, container.start() + 1, container.end() - 1, "");
        }
        if (index < size - 1) {
            return replaced(text, container.childStart(index), container.childStart(index + 1), "");
        }
        return replaced(text, container.childEnd(index - 1), container.childEnd(index), "");
    }

    private static TextPatch move(String text, JsonSpans.Span container, JsonEdit.Move move) throws JsonEditException {
        int size = container.size();
        if (move.from() < 0 || move.to() < 0 || move.from() >= size || move.to() >= size) {
            throw new JsonEditException("Cannot move " + move.from() + " to " + move.to() + " at " + move.path());
        }
        List<String> children = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            children.add(text.substring(container.childStart(i), container.childEnd(i)));
        }
        children.add(move.to(), children.remove(move.from()));
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < size; i++) {
            out.append(children.get(i));
            if (i < size - 1) {
                out.append(text, container.childEnd(i), container.childStart(i + 1));
            }
        }
        return replaced(text, container.childStart(0), container.childEnd(size - 1), out.toString());
    }

    private static TextPatch rename(String text, JsonSpans.Span root, JsonEdit.RenameKey rename) throws JsonEditException {
        if (rename.path().isRoot() || !(rename.path().last() instanceof JsonPath.Key old)) {
            throw new JsonEditException("There is no field name at " + rename.path());
        }
        JsonSpans.Span container = container(root, rename.path().parent());
        JsonSpans.resolve(root, rename.path());
        if (!old.name().equals(rename.key()) && container.indexOf(rename.key()) >= 0) {
            throw new JsonEditException("'" + rename.key() + "' already exists at " + rename.path().parent());
        }
        JsonSpans.Member member = container.members().get(container.indexOf(old.name()));
        return replaced(text, member.keyStart(), member.keyEnd(), JsonText.string(rename.key()));
    }

    private static String gap(String text, JsonSpans.Span container, int child) {
        String between = text.substring(container.childEnd(child - 1), container.childStart(child));
        return between.substring(between.indexOf(',') + 1);
    }

    private static String opening(String text, JsonSpans.Span container, JsonStyle style) {
        String gap = text.substring(container.start() + 1, container.childStart(0));
        return gap.isEmpty() && !style.minified() ? " " : gap;
    }

    private static String colon(String text, JsonSpans.Span container) {
        JsonSpans.Member member = container.members().get(0);
        return text.substring(member.keyEnd(), member.value().start());
    }

    private static TextPatch replaced(String text, int from, int to, String after) {
        return new TextPatch(from, text.substring(from, to), after);
    }
}
