package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.ContentProblems;
import java.util.List;
import java.util.Objects;

final class TranslationLint {
    private static final int PREVIEW = 40;

    private TranslationLint() {}

    static int apply(LangKeys keys, ContentProblems problems) {
        int added = 0;
        for (var entry : keys.uses().entrySet()) {
            String key = entry.getKey();
            List<LangKeys.Use> uses = entry.getValue();
            String first = keys.fallback(key).orElse(null);
            if (first == null) {
                LangKeys.Use use = uses.get(0);
                problems.of(use.file().category()).info(use.file().id(), use.location(),
                        "Text \"" + key + "\" has no \"fallback\"; players whose language file lacks it see the key");
                added++;
                continue;
            }
            LangKeys.Use source = uses.stream().filter(use -> first.equals(use.fallback())).findFirst().orElseThrow();
            for (LangKeys.Use use : uses) {
                if (use.fallback() != null && !use.fallback().equals(first)) {
                    problems.of(use.file().category()).warning(use.file().id(), use.location(), "Text \"" + key + "\" has the fallback \""
                            + Texts.shorten(use.fallback(), PREVIEW) + "\" here and \"" + Texts.shorten(first, PREVIEW) + "\" in "
                            + source.where() + "; one key has one translation");
                    added++;
                }
            }
        }
        return added;
    }

    static List<String> texts(List<LangKeys.Use> uses) {
        return uses.stream().map(LangKeys.Use::fallback).filter(Objects::nonNull).distinct().toList();
    }
}
