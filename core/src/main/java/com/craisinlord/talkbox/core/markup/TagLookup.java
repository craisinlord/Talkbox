package com.craisinlord.talkbox.core.markup;

import java.util.Optional;

@FunctionalInterface
public interface TagLookup {
    Optional<TagSpec> find(String name);

    static TagLookup registry() {
        return MarkupTags::find;
    }
}
