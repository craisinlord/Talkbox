package com.craisinlord.talkbox.core.editor.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.source.ContentFile;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.server.ContentReloader;
import java.util.ArrayList;
import java.util.List;

public final class CandidateSource implements ContentSource {
    private final String name;
    private final ContentSource base;
    private final ContentKey key;
    private final String text;

    private CandidateSource(String name, ContentSource base, ContentKey key, String text) {
        this.name = name;
        this.base = base;
        this.key = key;
        this.text = text;
    }

    public static List<ContentSource> in(List<? extends ContentSource> sources, String source, ContentKey key, String textOrNull) {
        List<ContentSource> result = new ArrayList<>();
        boolean found = false;
        for (ContentSource each : sources) {
            boolean match = each.name().equals(source);
            result.add(match ? new CandidateSource(source, each, key, textOrNull) : each);
            found |= match;
        }
        if (!found && textOrNull != null) {
            result.add(position(result, source), new CandidateSource(source, null, key, textOrNull));
        }
        return result;
    }

    private static int position(List<ContentSource> sources, String source) {
        int at = 0;
        while (at < sources.size() && before(sources.get(at).name(), source)) {
            at++;
        }
        return at;
    }

    private static boolean before(String other, String source) {
        boolean global = source.startsWith(ContentReloader.GLOBAL_PREFIX);
        if (other.startsWith(ContentReloader.GLOBAL_PREFIX)) {
            return !global || other.compareTo(source) < 0;
        }
        if (other.startsWith(ContentReloader.DEV_PREFIX)) {
            return !global && other.compareTo(source) < 0;
        }
        return true;
    }

    @Override
    public String name() {
        return name;
    }

    @Override
    public List<ContentFile> files(ContentProblems problems) {
        List<ContentFile> files = new ArrayList<>();
        if (base != null) {
            for (ContentFile file : base.files(problems)) {
                if (!file.category().equals(key.category()) || !file.id().equals(key.id())) {
                    files.add(file);
                }
            }
        }
        if (text != null) {
            files.add(ContentFile.of(key.id(), key.category(), name, text));
        }
        return files;
    }
}
