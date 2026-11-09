package com.craisinlord.talkbox.core.api;

import com.craisinlord.talkbox.core.api.camera.CameraPreset;
import com.craisinlord.talkbox.core.api.emote.TalkboxEmote;
import com.craisinlord.talkbox.core.api.event.TalkboxListener;
import com.craisinlord.talkbox.core.api.gesture.TalkboxGesture;
import com.craisinlord.talkbox.core.api.integration.Currency;
import com.craisinlord.talkbox.core.api.integration.ExternalQuestSystem;
import com.craisinlord.talkbox.core.api.logic.ActionParser;
import com.craisinlord.talkbox.core.api.logic.ConditionParser;
import com.craisinlord.talkbox.core.api.logic.ObjectiveParser;
import com.craisinlord.talkbox.core.api.node.NodeTypeParser;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepParser;
import com.craisinlord.talkbox.core.api.text.TextEffectParser;
import com.craisinlord.talkbox.core.api.text.TextTag;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.api.waypoint.WaypointSink;

public interface TalkboxRegistrar {
    void condition(TbId id, ConditionParser parser);

    void action(TbId id, ActionParser parser);

    void objective(TbId id, ObjectiveParser parser);

    void node(TbId id, NodeTypeParser parser);

    void trigger(TbId id, TriggerTypeParser parser);

    void barkTrigger(TbId id, TriggerTypeParser parser);

    void sequenceStep(TbId id, SequenceStepParser parser);

    void waypointSink(TbId id, WaypointSink sink);

    void textTag(TbId id, TextTag tag);

    void textEffect(TbId id, TextEffectParser parser);

    void cameraPreset(TbId id, CameraPreset preset);

    void gesture(TbId id, TalkboxGesture gesture);

    void emote(TbId id, TalkboxEmote emote);

    void currency(Currency currency);

    void questSystem(ExternalQuestSystem system);

    void listener(TalkboxListener listener);
}
