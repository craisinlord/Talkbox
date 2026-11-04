package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.client.editor.QuickFixModel;
import com.craisinlord.talkbox.core.client.editor.QuickFixTool;
import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.net.message.EditorResult;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;

public final class QuickFixText {
    public static final Component TITLE = text("title", "Talkbox editor");
    public static final Component EDIT = text("text", "Text");
    public static final Component UNDO = text("undo", "Undo");
    public static final Component REDO = text("redo", "Redo");
    public static final Component REPLAY = text("replay", "Replay");
    public static final Component CLOSE = text("close", "Close");
    public static final Component PAGE = text("page", "Open editor");
    public static final Component LINK = text("link", "Open the Talkbox editor in your browser?");
    public static final Component PENCIL = Component.literal("✎");
    public static final Component PENCIL_HINT = text("pencil", "Edit this text");
    private static final Component SAVE = text("save", "Save");
    private static final Component SAVE_ANYWAY = text("save_anyway", "Save anyway");
    private static final Component TAKE_OVER = text("take_over", "Take over");
    private static final Component UNSAVED = text("unsaved", "Not saved. Press Close again to drop the change");

    public record Line(Component text, boolean error) {}

    private QuickFixText() {}

    private static Component text(String key, String fallback, Object... arguments) {
        return Component.translatableWithFallback("talkbox.editor." + key, fallback, arguments);
    }

    public static Component header(QuickFixModel model) {
        return Component.literal(model.opened().dialogue() + "#" + model.opened().node());
    }

    public static Component source(QuickFixModel model) {
        return Component.literal(model.place().map(EditorOpened.PlaceInfo::source).orElse(""));
    }

    public static Component primary(QuickFixModel.Action action) {
        return switch (action) {
            case SAVE_ANYWAY -> SAVE_ANYWAY;
            case TAKE_OVER -> TAKE_OVER;
            default -> SAVE;
        };
    }

    public static Component tool(QuickFixTool tool) {
        return Component.translatableWithFallback(tool.key(), tool.label());
    }

    public static Component fieldButton(QuickFixModel model) {
        EditorOpened.FieldKind kind = model.field().map(EditorOpened.Field::kind).orElse(EditorOpened.FieldKind.LINE);
        String name = kind.name().toLowerCase(Locale.ROOT);
        String fallback = switch (kind) {
            case LINE -> "Line";
            case PROMPT -> "Prompt";
            case CHOICE -> "Choice";
            case HINT -> "Locked hint";
        };
        return text("field", "%s (%s of %s)", text("field." + name, fallback), model.fieldIndex() + 1, model.fieldCount());
    }

    public static Component placeButton(QuickFixModel model) {
        EditorOpened.PlaceInfo place = model.place().orElse(null);
        if (place == null) {
            return Component.empty();
        }
        return switch (place.kind()) {
            case FILE -> text("place.file", "In this dialogue");
            case TEMPLATE -> text("place.template", "In the template (%s dialogues)", place.uses());
            case OVERRIDE -> text("place.override", "Only here");
            case PARAMETER -> text("place.parameter", "Parameter %s", place.parameter());
        };
    }

    public static List<Line> status(QuickFixModel model, ClientPlatform platform, boolean closing) {
        List<Line> lines = new ArrayList<>();
        if (closing) {
            lines.add(new Line(UNSAVED, true));
        }
        model.message().ifPresent(message -> lines.add(new Line(
                Component.translatableWithFallback(message.key(), message.fallback(), message.arguments().toArray()), message.error())));
        for (MarkupDiagnostic problem : model.markupProblems()) {
            lines.add(new Line(text("markup", "Column %s: %s", problem.column(), problem.message()), problem.isError()));
        }
        for (EditorResult.Problem problem : model.problems()) {
            lines.add(new Line(Component.literal(problem.text()), problem.error()));
        }
        model.field().map(EditorOpened.Field::translateKey).filter(key -> !key.isEmpty()).ifPresent(key -> lines.add(new Line(
                platform.hasTranslation(key) ? text("translated", "What you see comes from the language file (%s). This changes the fallback", key)
                        : text("translate_fallback", "Translation key %s. This changes the fallback", key), false)));
        return lines;
    }
}
