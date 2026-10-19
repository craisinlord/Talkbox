package com.craisinlord.talkbox.core.bark;

import com.craisinlord.talkbox.core.addon.AddonBarks;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.logic.builtin.WeatherCondition;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.api.trigger.TriggerMatcher;
import java.util.Objects;
import java.util.Set;

public sealed interface BarkTriggerSpec {
    double DEFAULT_PROXIMITY_RADIUS = 6.0;
    double DEFAULT_IDLE_RADIUS = 8.0;
    double DEFAULT_ITEM_RADIUS = 5.0;
    double DEFAULT_AMBIENT_RADIUS = 16.0;
    double RADIUS_EPSILON = 1e-6;

    BarkTriggerType type();

    boolean matches(BarkTrigger trigger, double distance);

    default boolean matches(BarkTrigger trigger) {
        return matches(trigger, Double.NaN);
    }

    default int specificity() {
        return 0;
    }

    default boolean covers(BarkTriggerSpec other) {
        return equals(other);
    }

    static boolean within(double distance, double radius) {
        return Double.isNaN(distance) || distance <= radius;
    }

    record Proximity(double radius, boolean leave) implements BarkTriggerSpec {
        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.PROXIMITY;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            if (!(trigger instanceof BarkTrigger.Proximity proximity) || proximity.entered() == leave) {
                return false;
            }
            if (Double.isNaN(proximity.radius())) {
                return leave || within(distance, radius);
            }
            return Math.abs(proximity.radius() - radius) < RADIUS_EPSILON;
        }
    }

    record Idle(double radius, int minIntervalTicks, int maxIntervalTicks) implements BarkTriggerSpec {
        public Idle {
            minIntervalTicks = Math.max(1, minIntervalTicks);
            maxIntervalTicks = Math.max(minIntervalTicks, maxIntervalTicks);
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.IDLE;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.Idle && within(distance, radius);
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof Idle idle && idle.radius <= radius;
        }
    }

    record Hit() implements BarkTriggerSpec {
        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.HIT;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.Hit;
        }
    }

    record Item(ItemMatcher matcher, ItemMode mode, double radius) implements BarkTriggerSpec {
        public Item {
            Objects.requireNonNull(matcher, "matcher");
            mode = mode == null ? ItemMode.ANY : mode;
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.ITEM;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            if (!(trigger instanceof BarkTrigger.ItemNearby item) || !within(distance, radius)) {
                return false;
            }
            if (mode == ItemMode.HELD && item.dropped() || mode == ItemMode.DROPPED && !item.dropped()) {
                return false;
            }
            return matcher.tag() ? item.tags().contains(matcher.id()) : matcher.id().equals(item.item());
        }

        @Override
        public int specificity() {
            return matcher.tag() ? 1 : 2;
        }
    }

    enum ItemMode { HELD, DROPPED, ANY }

    record Time(TimeCondition.Period phase, double radius) implements BarkTriggerSpec {
        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.TIME;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.TimePhase time
                    && (phase == null || phase == time.phase())
                    && within(distance, radius);
        }

        @Override
        public int specificity() {
            return phase == null ? 0 : 1;
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof Time time && (phase == null || phase == time.phase) && time.radius <= radius;
        }
    }

    record Weather(WeatherCondition.Weather to, double radius) implements BarkTriggerSpec {
        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.WEATHER;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.Weather weather
                    && (to == null || to == weather.weather())
                    && within(distance, radius);
        }

        @Override
        public int specificity() {
            return to == null ? 0 : 1;
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof Weather weather && (to == null || to == weather.to) && weather.radius <= radius;
        }
    }

    record Quest(TbId quest, QuestState state, String stage, double radius) implements BarkTriggerSpec {
        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.QUEST;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.QuestChanged changed
                    && (quest == null || quest.equals(changed.quest()))
                    && (state == null || state == changed.state())
                    && (stage == null || stage.equals(changed.stage()))
                    && within(distance, radius);
        }

        @Override
        public int specificity() {
            return (quest == null ? 0 : 1) + (state == null ? 0 : 1) + (stage == null ? 0 : 1);
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof Quest q
                    && (quest == null || quest.equals(q.quest))
                    && (state == null || state == q.state)
                    && (stage == null || stage.equals(q.stage))
                    && q.radius <= radius;
        }
    }

    record DialogueEnd(Set<String> outcomes, TbId dialogue) implements BarkTriggerSpec {
        public DialogueEnd {
            outcomes = outcomes == null ? Set.of() : Set.copyOf(outcomes);
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.DIALOGUE_END;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.DialogueEnded ended
                    && (outcomes.isEmpty() || outcomes.contains(ended.outcome()))
                    && (dialogue == null || dialogue.equals(ended.dialogue()));
        }

        @Override
        public int specificity() {
            return (outcomes.isEmpty() ? 0 : 1) + (dialogue == null ? 0 : 1);
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof DialogueEnd end
                    && (outcomes.isEmpty() || !end.outcomes.isEmpty() && outcomes.containsAll(end.outcomes))
                    && (dialogue == null || dialogue.equals(end.dialogue));
        }
    }

    record Addon(TbId kind, TriggerMatcher matcher, int specificity, double radius) implements BarkTriggerSpec {
        public Addon {
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(matcher, "matcher");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.ADDON;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.Addon addon && kind.equals(addon.kind()) && within(distance, radius)
                    && AddonBarks.matches(kind, matcher, addon.payload());
        }
    }

    record Custom(TbId event, double radius) implements BarkTriggerSpec {
        public Custom {
            Objects.requireNonNull(event, "event");
        }

        @Override
        public BarkTriggerType type() {
            return BarkTriggerType.CUSTOM;
        }

        @Override
        public boolean matches(BarkTrigger trigger, double distance) {
            return trigger instanceof BarkTrigger.Custom custom && event.equals(custom.event()) && within(distance, radius);
        }

        @Override
        public int specificity() {
            return 1;
        }

        @Override
        public boolean covers(BarkTriggerSpec other) {
            return other instanceof Custom custom && event.equals(custom.event) && custom.radius <= radius;
        }
    }
}
