package com.craisinlord.talkbox.core.criterion;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.state.VariableRef;
import java.util.Objects;

public sealed interface CriterionEvent {
    CriterionType type();

    record TalkedTo(TbId npc, TbId dialogue) implements CriterionEvent {
        public TalkedTo {
            Objects.requireNonNull(npc, "npc");
        }

        @Override
        public CriterionType type() {
            return CriterionType.TALKED_TO;
        }
    }

    record NodeReached(TbId dialogue, String node, TbId npc) implements CriterionEvent {
        public NodeReached {
            Objects.requireNonNull(dialogue, "dialogue");
            Objects.requireNonNull(node, "node");
        }

        @Override
        public CriterionType type() {
            return CriterionType.NODE_REACHED;
        }
    }

    record QuestCompleted(TbId quest) implements CriterionEvent {
        public QuestCompleted {
            Objects.requireNonNull(quest, "quest");
        }

        @Override
        public CriterionType type() {
            return CriterionType.QUEST_COMPLETED;
        }
    }

    record FlagSet(VariableRef flag, TbId npc, Value value) implements CriterionEvent {
        public FlagSet {
            Objects.requireNonNull(flag, "flag");
            value = value == null ? Value.ZERO : value;
        }

        @Override
        public CriterionType type() {
            return CriterionType.FLAG_SET;
        }
    }
}
