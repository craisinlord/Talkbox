package com.craisinlord.talkbox.mc.text;

import com.craisinlord.talkbox.core.platform.ChatLine;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.ComponentSerialization;

public final class McText {
    private McText() {}

    public static Component parse(String raw, HolderLookup.Provider registries) {
        if (raw == null || raw.isEmpty()) {
            return Component.empty();
        }
        if (looksLikeJson(raw) && registries != null) {
            try {
                JsonElement json = JsonParser.parseString(raw);
                Component parsed = ComponentSerialization.CODEC.parse(registries.createSerializationContext(JsonOps.INSTANCE), json)
                        .result().orElse(null);
                if (parsed != null) {
                    return parsed;
                }
            } catch (JsonParseException | IllegalArgumentException | IllegalStateException e) {
                return Component.literal(raw);
            }
        }
        return Component.literal(raw);
    }

    public static Component line(String text, boolean success) {
        return Component.literal(text).withStyle(success ? ChatFormatting.GRAY : ChatFormatting.RED);
    }

    public static Component chat(ChatLine line) {
        MutableComponent text = Component.literal(line.text()).withStyle(tone(line.tone()));
        if (line.copyable()) {
            Component hover = Component.literal(line.hover() == null ? line.clipboard() : line.hover());
            text = text.withStyle(style -> style.withClickEvent(new ClickEvent.CopyToClipboard(line.clipboard()))
                    .withHoverEvent(new HoverEvent.ShowText(hover)));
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
