package com.craisinlord.talkbox.core.authoring;

import java.util.List;

public record ScriptRow(
        String id,
        String kind,
        String source,
        String node,
        String speaker,
        String speakerName,
        String text,
        String plain,
        String condition,
        String choices,
        String next,
        String voice,
        String mood,
        String translateKey,
        String notes) {
    public static final String LINE = "line";
    public static final String PROMPT = "prompt";
    public static final String CHOICE = "choice";
    public static final String LOCKED_HINT = "locked_hint";
    public static final String BARK = "bark";
    public static final String QUEST_TITLE = "quest_title";
    public static final String QUEST_DESCRIPTION = "quest_description";
    public static final String QUEST_JOURNAL = "quest_journal";
    public static final String QUEST_OBJECTIVE = "quest_objective";

    public static final List<String> HEADER = List.of("line_id", "kind", "source", "node", "speaker", "speaker_name", "text_markup", "text_plain",
            "condition", "choices", "goto", "voice_clip", "mood", "translate_key", "words", "notes");

    public ScriptRow {
        id = orEmpty(id);
        kind = orEmpty(kind);
        source = orEmpty(source);
        node = orEmpty(node);
        speaker = orEmpty(speaker);
        speakerName = orEmpty(speakerName);
        text = orEmpty(text);
        plain = orEmpty(plain);
        condition = orEmpty(condition);
        choices = orEmpty(choices);
        next = orEmpty(next);
        voice = orEmpty(voice);
        mood = orEmpty(mood);
        translateKey = orEmpty(translateKey);
        notes = orEmpty(notes);
    }

    public int words() {
        return Texts.words(plain);
    }

    public List<String> cells() {
        return List.of(id, kind, source, node, speaker, speakerName, text, plain, condition, choices, next, voice, mood, translateKey,
                Integer.toString(words()), notes);
    }

    private static String orEmpty(String value) {
        return value == null ? "" : value;
    }
}
