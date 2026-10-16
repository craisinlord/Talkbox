package com.craisinlord.talkbox.mc.text;

import com.craisinlord.talkbox.core.platform.ChatLine;
import com.google.gson.JsonParseException;
import net.minecraft.ChatFormatting;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

public final class McText {
    private McText() {}

    public static Component parse(String raw) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (looksLikeJson(raw)) {
            try {
                MutableComponent parsed = Component.Serializer.fromJson(raw);
                if (parsed != null) {
                    return parsed;
                }
            } catch (JsonParseException | IllegalArgumentException | IllegalStateException e) {
                return Component.literal(raw);
            }
        }
        return Component.literal(raw);
    }

    public static Component parse(String raw, RegistryAccess registries) {
        return parse(raw);
    }

    public static Component line(String text, boolean success) {
        return Component.literal(text).withStyle(success ? ChatFormatting.GRAY : ChatFormatting.RED);
    }

    public static Component chat(ChatLine line) {
        MutableComponent text = Component.literal(line.text()).withStyle(tone(line.tone()));
        if (line.copyable()) {
            Component hover = Component.literal(line.hover() == null ? line.clipboard() : line.hover());
            text = text.withStyle(style -> style.withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, line.clipboard()))
                    .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, hover)));
        }
        return text;
    }

    private static ChatFormatting tone(ChatLine.Tone tone) {
        return switch (tone) {
            case SUCCESS -> ChatFormatting.GREEN;
            case WARNING -> ChatFormatting.YELLOW;
            case ERROR -> ChatFormatting.RED;
            default -> ChatFormatting.GRAY;
        };
    }

    public static Component highlight(String text) {
        return Component.literal(text).withStyle(ChatFormatting.GOLD);
    }

    private static boolean looksLikeJson(String raw) {
        char first = raw.trim().isEmpty() ? ' ' : raw.trim().charAt(0);
        return first == '{' || first == '[' || first == '"';
    }
}
