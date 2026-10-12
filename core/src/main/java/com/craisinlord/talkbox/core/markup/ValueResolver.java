package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.text.StyledText;

@FunctionalInterface
public interface ValueResolver {
    Localized resolve(StyledText.Event event);
}
