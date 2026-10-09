package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.client.journal.JournalQuest;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import net.minecraft.network.chat.Component;

public final class JournalText {
    private static final String DONE = "[x] ";
    private static final String OPEN = "[ ] ";
    private static final String TRACKED = "* ";

    private JournalText() {}

    public static String title(JournalQuest quest) {
        return quest.title().isEmpty() ? quest.id().toString() : quest.title();
    }

    public static String header(JournalQuest quest) {
        return (quest.tracked() ? TRACKED : "") + title(quest) + "  " + state(quest).getString();
    }

    public static Component state(JournalQuest quest) {
        return switch (quest.state()) {
            case ACTIVE -> Component.translatableWithFallback("talkbox.journal.state.active", "(active)");
            case COMPLETED -> Component.translatableWithFallback("talkbox.journal.state.completed", "(ready to turn in)");
            case TURNED_IN -> Component.translatableWithFallback("talkbox.journal.state.turned_in", "(done)");
            case FAILED -> Component.translatableWithFallback("talkbox.journal.state.failed", "(failed)");
            case NOT_STARTED -> Component.translatableWithFallback("talkbox.journal.state.not_started", "(not started)");
        };
    }

    public static String objective(QuestDelta.Objective objective) {
        StringBuilder text = new StringBuilder(objective.done() ? DONE : OPEN).append(objective.label());
        if (objective.required() > 1) {
            text.append(" (").append(objective.progress()).append('/').append(objective.required()).append(')');
        }
        if (objective.optional()) {
            text.append(' ').append(Component.translatableWithFallback("talkbox.journal.optional", "(optional)").getString());
        }
        return text.toString();
    }
}
