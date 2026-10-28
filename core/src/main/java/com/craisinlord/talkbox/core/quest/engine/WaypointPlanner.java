package com.craisinlord.talkbox.core.quest.engine;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.quest.def.ObjectiveDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestDefinition;
import com.craisinlord.talkbox.core.quest.def.QuestLookup;
import com.craisinlord.talkbox.core.quest.def.QuestStage;
import com.craisinlord.talkbox.core.quest.def.WaypointSpec;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class WaypointPlanner {
    public static final int MAX_WAYPOINTS = 32;

    @FunctionalInterface
    public interface NpcLocator {
        Optional<Located> locate(TbId npc);
    }

    public record Located(TbId dimension, Vec3 pos, NpcHandle handle) {
        public Located(TbId dimension, Vec3 pos) {
            this(dimension, pos, null);
        }

        public Located {
            Objects.requireNonNull(pos, "pos");
        }
    }

    public record Planned(TbId quest, String objective, TextSource label, int progress, int required, TbId dimension, Vec3 pos,
            boolean npc, NpcHandle handle) {
        public Planned {
            Objects.requireNonNull(quest, "quest");
            Objects.requireNonNull(objective, "objective");
            Objects.requireNonNull(pos, "pos");
            label = label == null ? TextSource.EMPTY : label;
        }
    }

    private WaypointPlanner() {}

    public static List<Planned> plan(QuestLookup lookup, QuestProgress progress, NpcLocator locator) {
        List<Planned> result = new ArrayList<>();
        for (TbId quest : progress.tracked()) {
            Optional<QuestDefinition> def = lookup.quest(quest);
            Optional<QuestRecord> record = progress.get(quest);
            if (def.isEmpty() || record.isEmpty() || record.get().state() != QuestState.ACTIVE) {
                continue;
            }
            Optional<QuestStage> stage = def.get().stage(record.get().stage());
            if (stage.isEmpty()) {
                continue;
            }
            List<ObjectiveDefinition> objectives = stage.get().objectives();
            for (int i = 0; i < objectives.size() && result.size() < MAX_WAYPOINTS; i++) {
                ObjectiveDefinition objective = objectives.get(i);
                WaypointSpec spec = objective.waypoint();
                QuestRecord current = record.get();
                if (spec == null || !stage.get().accepts(i, current::objective) || objective.isDone(current.objective(objective.key()))) {
                    continue;
                }
                if (objective.grouped() && stage.get().groupSatisfied(objective.group(), current::objective)) {
                    continue;
                }
                resolve(spec, locator).ifPresent(at -> result.add(new Planned(quest, objective.key(),
                        spec.label().isEmpty() ? objective.label() : spec.label(), current.objective(objective.key()),
                        objective.required(), at.dimension(), at.pos(), spec.followsNpc(), at.handle())));
            }
        }
        return result;
    }

    public static Optional<Located> resolve(WaypointSpec spec, NpcLocator locator) {
        if (spec.npc() != null) {
            Optional<Located> found = locator.locate(spec.npc());
            if (found.isPresent()) {
                return found;
            }
        }
        return spec.pos() == null ? Optional.empty() : Optional.of(new Located(spec.dimension(), spec.pos()));
    }
}
