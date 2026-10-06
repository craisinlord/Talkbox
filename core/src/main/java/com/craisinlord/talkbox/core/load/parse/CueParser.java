package com.craisinlord.talkbox.core.load.parse;

import com.craisinlord.talkbox.core.api.ContentException;
import com.craisinlord.talkbox.core.api.ParseContext;
import com.craisinlord.talkbox.core.content.TextCue;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.logic.Action;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.text.StyledText;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

final class CueParser {
    private static final String DURATION = "duration";
    private static final String TYPE = "type";
    private static final int MAX_IDENTITY = 80;
    private static final Pattern NUMBER = Pattern.compile("-?\\d{1,9}(\\.\\d{1,9})?");

    private final LogicReader logic;
    private final Map<String, List<Action>> named;

    CueParser(LogicReader logic, Map<String, List<Action>> named) {
        this.logic = logic;
        this.named = Map.copyOf(named);
    }

    List<TextCue> parse(TextSource text, ParseContext ctx) throws ContentException {
        String markup = markup(text);
        if (markup == null || markup.indexOf('[') < 0) {
            return List.of();
        }
        List<TextCue> cues = new ArrayList<>();
        for (StyledText.Event event : MarkupParser.lenient().parse(markup).text().events()) {
            if (TextCue.isCue(event.tag())) {
                cues.add(cue(event, ctx));
            }
        }
        if (cues.size() > NetLimits.MAX_LINE_CUES) {
            throw ctx.fail("A line can have at most " + NetLimits.MAX_LINE_CUES + " [action], [gesture] and [emote] tags, not " + cues.size());
        }
        return cues;
    }

    private TextCue cue(StyledText.Event event, ParseContext ctx) throws ContentException {
        String value = event.value() == null ? "" : event.value().trim();
        switch (event.tag()) {
            case TextCue.GESTURE_TAG:
                GestureCatalog.problem(value).ifPresent(problem -> ctx.warn(problem + " in [gesture]"));
                return new TextCue.Gesture(value, GestureCatalog.ticks(seconds(event)));
            case TextCue.EMOTE_TAG:
                EmoteCatalog.problem(value).ifPresent(problem -> ctx.warn(problem + " in [emote]"));
                return new TextCue.Emote(value, EmoteCatalog.ticks(seconds(event)));
            default:
                return new TextCue.Run(value, actions(value, event, ctx), identity(value, event));
        }
    }

    private List<Action> actions(String value, StyledText.Event event, ParseContext ctx) throws ContentException {
        List<Action> declared = named.get(value);
        if (declared != null) {
            if (!event.attributes().isEmpty()) {
                ctx.warn("[action=" + value + "] runs the dialogue's own \"actions\" entry, so its other values are ignored");
            }
            return declared;
        }
        if (event.attributes().containsKey(TYPE)) {
            throw ctx.fail("[action=" + value + "] cannot have a \"" + TYPE + "\"; the action is the part after action=");
        }
        JsonObject json = new JsonObject();
        json.addProperty(TYPE, value);
        event.attributes().forEach((key, attribute) -> json.add(key, primitive(attribute)));
        return logic.actions(json, ctx.at("[action=" + value + "]"));
    }

    private static String identity(String value, StyledText.Event event) {
        String name = TextCue.ACTION_TAG + " " + (value.length() <= MAX_IDENTITY ? value : StableKeys.fingerprint(value));
        if (event.attributes().isEmpty()) {
            return name;
        }
        String attributes = new TreeMap<>(event.attributes()).toString();
        return name + " " + (attributes.length() <= MAX_IDENTITY ? attributes : StableKeys.fingerprint(attributes));
    }

    private static JsonPrimitive primitive(String value) {
        if (value.equals("true") || value.equals("false")) {
            return new JsonPrimitive(Boolean.valueOf(value));
        }
        return NUMBER.matcher(value).matches() ? new JsonPrimitive(new BigDecimal(value)) : new JsonPrimitive(value);
    }

    private static double seconds(StyledText.Event event) {
        String value = event.attributes().get(DURATION);
        if (value == null) {
            return 0;
        }
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static String markup(TextSource text) {
        if (text instanceof TextSource.Literal literal) {
            return literal.text();
        }
        return text instanceof TextSource.Translated translated ? translated.fallback() : null;
    }
}
