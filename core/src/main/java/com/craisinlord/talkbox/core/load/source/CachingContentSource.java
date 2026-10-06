package com.craisinlord.talkbox.core.load.source;

import com.craisinlord.talkbox.core.api.ContentProblems;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

public final class CachingContentSource implements ContentSource {
    private final ContentSource delegate;
    private List<ContentFile> files;
    private ContentProblems listing;

    private CachingContentSource(ContentSource delegate) {
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    public static List<ContentSource> wrap(List<? extends ContentSource> sources) {
        List<ContentSource> wrapped = new ArrayList<>();
        for (ContentSource source : sources) {
            wrapped.add(source instanceof CachingContentSource ? source : new CachingContentSource(source));
        }
        return wrapped;
    }

    @Override
    public String name() {
        return delegate.name();
    }

    @Override
    public synchronized List<ContentFile> files(ContentProblems problems) {
        if (files == null) {
            listing = new ContentProblems();
            List<ContentFile> cached = new ArrayList<>();
            for (ContentFile file : delegate.files(listing)) {
                cached.add(new ContentFile(file.id(), file.category(), file.sourceName(), memoize(file.json())));
            }
            files = List.copyOf(cached);
        }
        problems.addAll(listing);
        return files;
    }

    private static Supplier<String> memoize(Supplier<String> supplier) {
        return new Supplier<>() {
            private String value;
            private RuntimeException failure;

            @Override
            public synchronized String get() {
                if (value == null && failure == null) {
                    try {
                        value = supplier.get();
                    } catch (RuntimeException e) {
                        failure = e;
                    }
                }
                if (failure != null) {
                    throw failure;
                }
                return value;
            }
        };
    }
}
