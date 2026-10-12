package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.text.StyledText;

@FunctionalInterface
public interface SubstitutionResolver {
    String resolve(StyledText.Event event);
}
