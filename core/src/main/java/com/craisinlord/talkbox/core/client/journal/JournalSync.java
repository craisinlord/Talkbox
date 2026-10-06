package com.craisinlord.talkbox.core.client.journal;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.QuestDelta;
import com.craisinlord.talkbox.core.net.message.TrackQuest;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.relationship.net.RelationshipSync;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

public final class JournalSync {
    public static final String TIER_CHANGED_KEY = "talkbox.relationship.tier_changed";
    public static final String TIER_CHANGED_FALLBACK = "Relationship changed";

    private final ClientPlatform platform;
    private final JournalModel model = new JournalModel();
    private final BooleanSupplier toastsEnabled;
    private final QuestText text;

    public JournalSync(ClientPlatform platform) {
        this(platform, () -> true);
    }

    public JournalSync(ClientPlatform platform, BooleanSupplier toastsEnabled) {
        this.platform = Objects.requireNonNull(platform, "platform");
        this.toastsEnabled = Objects.requireNonNull(toastsEnabled, "toastsEnabled");
        this.text = new QuestText(platform::translate);
    }

    public QuestText text() {
        return text;
    }

    public long now() {
        return platform.nowMillis();
    }

    public JournalView view() {
        return model;
    }

    public QuestTransition apply(QuestDelta delta) {
        QuestDelta resolved = delta.localized(platform::translate);
        QuestTransition transition = model.apply(resolved, platform.nowMillis());
        if (transition != QuestTransition.NONE && !delta.initialSync() && toastsEnabled.getAsBoolean()) {
            String title = platform.translate(transition.translationKey(), transition.fallbackTitle());
            String subtitle = resolved.title();
            if (transition == QuestTransition.FAILED && delta.extra().failReason() != null) {
                subtitle = subtitle + " - " + text.failReason(delta.extra().failReason());
            }
            platform.ui().showToast(title == null ? transition.fallbackTitle() : title, subtitle, delta.iconItem());
        }
        return transition;
    }

    public boolean applyRelationships(RelationshipSync message) {
        RelationshipSync sync = message.localized(platform::translate);
        boolean changed = model.applyRelationships(sync);
        if (!toastsEnabled.getAsBoolean()) {
            return changed;
        }
        for (RelationshipSync.Toast toast : sync.toasts()) {
            String title = platform.translate(TIER_CHANGED_KEY, TIER_CHANGED_FALLBACK);
            String subtitle = toast.tierName().isEmpty() ? toast.name() : toast.name() + ": " + toast.tierName();
            platform.ui().showToast(title == null ? TIER_CHANGED_FALLBACK : title, subtitle, null);
        }
        return changed;
    }

    public boolean remove(TbId questId) {
        return model.remove(questId);
    }

    public Optional<TrackQuest> track(TbId questId, boolean tracked) {
        return model.setTracked(questId, tracked) ? Optional.of(new TrackQuest(questId, tracked)) : Optional.empty();
    }

    public void reset() {
        model.clear();
    }
}
