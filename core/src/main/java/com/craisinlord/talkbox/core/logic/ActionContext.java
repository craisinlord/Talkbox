package com.craisinlord.talkbox.core.logic;

import com.craisinlord.talkbox.core.behavior.server.NpcDirector;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.quest.QuestControl;
import com.craisinlord.talkbox.core.relationship.server.RelationshipControl;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.world.WorldEffects;
import java.util.List;

public interface ActionContext extends EvalContext {
    WorldEffects effects();

    QuestControl questControl();

    default void itemsReceived(List<ReceivedItem> items, boolean toast) {}

    default NpcDirector npcDirector() {
        return NpcDirector.NONE;
    }

    default BuildControl builds() {
        return BuildControl.NONE;
    }

    default RelationshipControl relationshipControl() {
        return RelationshipControl.NONE;
    }
}
