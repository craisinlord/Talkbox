package com.craisinlord.talkbox.core.logic.builtin;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.EvalContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public final class CommandTemplate {
    public enum Placeholder {
        PLAYER("player"),
        UUID("uuid"),
        NPC("npc"),
        DIALOGUE("dialogue");

        private final String name;

        Placeholder(String name) {
            this.name = name;
        }

        String resolve(EvalContext ctx) {
            switch (this) {
                case PLAYER:
                    return ctx.playerName();
                case UUID:
                    return ctx.playerId().toString();
                case NPC:
                    return ctx.npcId().map(TbId::toString).orElse("");
                default:
                    return ctx.dialogueId().map(TbId::toString).orElse("");
            }
        }
    }

    private final String source;
    private final List<Object> segments;

    private CommandTemplate(String source, List<Object> segments) {
        this.source = source;
        this.segments = List.copyOf(segments);
    }

    public static CommandTemplate compile(String source) {
        Objects.requireNonNull(source, "source");
        List<Object> segments = new ArrayList<>();
        StringBuilder literal = new StringBuilder();
        int i = 0;
        while (i < source.length()) {
            Match match = match(source, i);
            if (match == null) {
                literal.append(source.charAt(i));
                i++;
                continue;
            }
            if (literal.length() > 0) {
                segments.add(literal.toString());
                literal.setLength(0);
            }
            segments.add(match.placeholder);
            i += match.length;
        }
        if (literal.length() > 0) {
            segments.add(literal.toString());
        }
        return new CommandTemplate(source, segments);
    }

    private record Match(Placeholder placeholder, int length) {}

    private static Match match(String source, int index) {
        char c = source.charAt(index);
        if (c != '{' && c != '[') {
            return null;
        }
        for (Placeholder placeholder : Placeholder.values()) {
            String token = c == '{' ? "{" + placeholder.name + "}" : "[" + placeholder.name + "/]";
            if (source.startsWith(token, index)) {
                return new Match(placeholder, token.length());
            }
        }
        return null;
    }

    public String source() {
        return source;
    }

    public boolean hasPlaceholders() {
        for (Object segment : segments) {
            if (segment instanceof Placeholder) {
                return true;
            }
        }
        return false;
    }

    public String render(EvalContext ctx) {
        StringBuilder out = new StringBuilder(source.length() + 16);
        for (Object segment : segments) {
            if (segment instanceof Placeholder placeholder) {
                out.append(placeholder.resolve(ctx));
            } else {
                out.append((String) segment);
            }
        }
        return out.toString();
    }

    @Override
    public String toString() {
        return source;
    }
}
