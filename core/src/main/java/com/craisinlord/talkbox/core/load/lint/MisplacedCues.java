package com.craisinlord.talkbox.core.load.lint;

import java.util.regex.Pattern;

public final class MisplacedCues {
    public static final String MESSAGE = "[action], [gesture] and [emote] only work in dialogue lines";
    private static final Pattern TAG = Pattern.compile("(?<!\\\\)\\[\\s*(action|gesture|emote)\\s*=");

    private MisplacedCues() {}

    public static boolean in(String text) {
        return text != null && TAG.matcher(text).find();
    }
}
