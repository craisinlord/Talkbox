package com.craisinlord.talkbox.mc.command;

import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.context.CommandContext;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

final class TalkboxStringArguments {
    private static final Class<?> SERIALIZABLE_STRING_ARGUMENT = serializableStringArgument();

    private TalkboxStringArguments() {}

    static ArgumentType<String> word() {
        return argumentType("word");
    }

    static ArgumentType<String> string() {
        return argumentType("string");
    }

    static ArgumentType<String> greedyString() {
        return argumentType("greedyString");
    }

    static String getString(CommandContext<?> context, String name) {
        if (SERIALIZABLE_STRING_ARGUMENT == null) {
            return com.mojang.brigadier.arguments.StringArgumentType.getString(context, name);
        }
        try {
            Method getter = SERIALIZABLE_STRING_ARGUMENT.getMethod("getString", CommandContext.class, String.class);
            return (String) getter.invoke(null, context, name);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not read a serializable string command argument", exception);
        }
    }

    private static ArgumentType<String> argumentType(String factory) {
        if (SERIALIZABLE_STRING_ARGUMENT == null) {
            return switch (factory) {
                case "word" -> com.mojang.brigadier.arguments.StringArgumentType.word();
                case "string" -> com.mojang.brigadier.arguments.StringArgumentType.string();
                default -> com.mojang.brigadier.arguments.StringArgumentType.greedyString();
            };
        }
        try {
            return (ArgumentType<String>) SERIALIZABLE_STRING_ARGUMENT.getMethod(factory).invoke(null);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Could not create a serializable string command argument", exception);
        }
    }

    private static Class<?> serializableStringArgument() {
        try {
            return Class.forName("net.minecraft.commands.arguments.StringArgument");
        } catch (ClassNotFoundException exception) {
            return null;
        }
    }
}