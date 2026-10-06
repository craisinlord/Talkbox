package com.craisinlord.talkbox.core.load.lint;

import java.util.List;

@FunctionalInterface
public interface TextValidator {
    TextValidator NONE = text -> List.of();

    List<TextIssue> validate(String text);
}
