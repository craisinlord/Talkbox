package com.craisinlord.talkbox.mc.command;

import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import java.util.Collection;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Stream;

final class TalkboxCommandSuggestions {
    private TalkboxCommandSuggestions() {}

    static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> strings(
            Collection<String> values, SuggestionsBuilder builder) {
        for (String value : values) {
            builder.suggest(value);
        }
        return builder.buildFuture();
    }

    static CompletableFuture<com.mojang.brigadier.suggestion.Suggestions> identifiers(
            Stream<?> values, SuggestionsBuilder builder) {
        values.forEach(identifier -> builder.suggest(identifier.toString()));
        return builder.buildFuture();
    }
}
