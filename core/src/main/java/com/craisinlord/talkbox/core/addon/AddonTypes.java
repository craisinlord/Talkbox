package com.craisinlord.talkbox.core.addon;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.camera.CameraPreset;
import com.craisinlord.talkbox.core.api.emote.TalkboxEmote;
import com.craisinlord.talkbox.core.api.gesture.TalkboxGesture;
import com.craisinlord.talkbox.core.api.node.NodeTypeParser;
import com.craisinlord.talkbox.core.api.sequence.SequenceStepParser;
import com.craisinlord.talkbox.core.api.text.TextEffectParser;
import com.craisinlord.talkbox.core.api.text.TextTag;
import com.craisinlord.talkbox.core.api.trigger.TriggerTypeParser;
import com.craisinlord.talkbox.core.api.waypoint.WaypointSink;
import com.craisinlord.talkbox.core.registry.Registry;
import java.util.List;
import java.util.Optional;

public final class AddonTypes {
    public static final Registry<NodeTypeParser> NODES = new Registry<>("node type");
    public static final Registry<TriggerTypeParser> TRIGGERS = new Registry<>("trigger event");
    public static final Registry<TriggerTypeParser> BARK_TRIGGERS = new Registry<>("bark trigger");
    public static final Registry<SequenceStepParser> SEQUENCE_STEPS = new Registry<>("sequence step");
    public static final Registry<WaypointSink> WAYPOINT_SINKS = new Registry<>("waypoint sink");
    public static final Registry<TextTag> TEXT_TAGS = new Registry<>("text tag");
    public static final Registry<TextEffectParser> TEXT_EFFECTS = new Registry<>("text effect");
    public static final Registry<CameraPreset> CAMERA_PRESETS = new Registry<>("camera preset");
    public static final Registry<TalkboxGesture> GESTURES = new Registry<>("gesture");
    public static final Registry<TalkboxEmote> EMOTES = new Registry<>("emote");

    private AddonTypes() {}

    public static List<Registry<?>> all() {
        return List.of(NODES, TRIGGERS, BARK_TRIGGERS, SEQUENCE_STEPS, WAYPOINT_SINKS, TEXT_TAGS, TEXT_EFFECTS, CAMERA_PRESETS, GESTURES, EMOTES);
    }

    public static Optional<TbId> idOf(String typeName) {
        TbId id = typeName.indexOf(':') > 0 ? TbId.tryParse(typeName.trim(), TbId.DEFAULT_NAMESPACE) : null;
        return id == null || id.namespace().equals(TbId.DEFAULT_NAMESPACE) ? Optional.empty() : Optional.of(id);
    }

    public static void freeze() {
        all().forEach(Registry::freeze);
    }
}
