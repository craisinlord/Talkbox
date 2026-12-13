package com.craisinlord.talkbox.mc.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.arguments.StringArgument;

final class TalkboxStringArguments {
    private TalkboxStringArguments() {}

    static ArgumentType<String> word() {
        return StringArgument.word();
    }

    static ArgumentType<String> string() {
        return StringArgument.string();
    }

    static ArgumentType<String> greedyString() {
        return StringArgument.greedyString();
    }

    static String getString(CommandContext<?> context, String name) {
        return StringArgument.getString(context, name);
    }
}
