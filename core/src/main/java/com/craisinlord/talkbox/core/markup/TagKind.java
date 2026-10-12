package com.craisinlord.talkbox.core.markup;

public enum TagKind {
    RANGE,
    POINT,
    BOTH;

    public boolean allowsRange() {
        return this != POINT;
    }

    public boolean allowsPoint() {
        return this != RANGE;
    }
}
