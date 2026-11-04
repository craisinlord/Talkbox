package com.craisinlord.talkbox.core.authoring;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.google.gson.JsonElement;
import java.util.List;
import java.util.Map;

public final class AuthoringLint {
    private AuthoringLint() {}

    public static int apply(Map<ContentKey, String> raw, ContentProblems problems) {
        return apply(raw, AssetFiles.Found.NONE, problems);
    }

    public static int applyTrees(Map<ContentKey, ? extends JsonElement> trees, ContentProblems problems) {
        return applyTrees(trees, AssetFiles.Found.NONE, problems, LoadMemo.NONE);
    }

    public static int apply(Map<ContentKey, String> raw, AssetFiles.Found files, ContentProblems problems) {
        return apply(RawRefs.scan(raw), files, problems) + TranslationLint.apply(LangKeys.scan(raw), problems);
    }

    public static int applyTrees(Map<ContentKey, ? extends JsonElement> trees, AssetFiles.Found files, ContentProblems problems) {
        return applyTrees(trees, files, problems, LoadMemo.NONE);
    }

    public static int applyTrees(Map<ContentKey, ? extends JsonElement> trees, AssetFiles.Found files, ContentProblems problems, LoadMemo memo) {
        return apply(RawRefs.scanTrees(trees, memo), files, problems) + TranslationLint.apply(LangKeys.scanTrees(trees, memo), problems);
    }

    private static int apply(RawRefs refs, AssetFiles.Found files, ContentProblems problems) {
        int added = AnimationTypos.warn(refs, files, problems);
        for (FlagTypos.Typo typo : FlagTypos.find(refs)) {
            problems.of(typo.use().file().category()).warning(typo.use().file().id(), typo.use().location(),
                    "Flag " + typo.read() + " is read here but nothing sets it; did you mean " + typo.suggestion() + "?");
            added++;
        }
        for (Map.Entry<String, List<RawRefs.Use>> entry : refs.choicePositions().entrySet()) {
            for (RawRefs.Use use : entry.getValue()) {
                problems.of(use.file().category()).warning(use.file().id(), use.location(), "'" + entry.getKey()
                        + "' names a choice by its position, which changes when choices move; give the choice an \"id\" and use that");
                added++;
            }
        }
        return added;
    }
}
