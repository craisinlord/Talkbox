package com.craisinlord.talkbox.mc.command;

import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;

public final class TalkboxSuggestionProviders {
    private TalkboxSuggestionProviders() {}

    @SuppressWarnings("unchecked")
    public static SuggestionProvider<CommandSourceStack> serverOnly(SuggestionProvider<CommandSourceStack> provider) {
        return SuggestionProviders.serverOnly((server, context, builder) -> provider.getSuggestions(
                (CommandContext<CommandSourceStack>) (CommandContext<?>) context, builder));
    }
}
