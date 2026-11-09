package com.craisinlord.talkbox.core.api.gesture;

@FunctionalInterface
public interface GestureMotion {
    void pose(float seconds, GestureFigure figure);
}
