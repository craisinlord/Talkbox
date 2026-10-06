package com.craisinlord.talkbox.core.typewriter;

public interface ScheduleListener {
    default void onEvent(TimedEvent event) {
    }

    default void onReveal(int index, int timeMs) {
    }

    default void onBlip(Blip blip) {
    }

    default void onComplete(int timeMs) {
    }
}
