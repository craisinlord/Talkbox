package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.SequenceNetLimits;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import com.craisinlord.talkbox.core.sequence.timeline.TimedStep;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

final class CueEncoder {
    private final Map<String, NpcHandle> cast;
    private final SequenceStage stage;
    private final ValueResolver values;
    private final Consumer<String> warnings;

    CueEncoder(Map<String, NpcHandle> cast, SequenceStage stage, ValueResolver values, Consumer<String> warnings) {
        this.cast = cast;
        this.stage = stage;
        this.values = values;
        this.warnings = warnings;
    }

    Cue encode(TimedStep step, StepAction.Client action, double absoluteSeconds) {
        return new Cue(SequenceNetLimits.clampTime(absoluteSeconds), action.cue(new CueContext() {
            @Override
            public WireAnchor anchor(Anchor anchor) {
                return CueEncoder.this.anchor(anchor);
            }

            @Override
            public TextPacker texts() {
                return new TextPacker(values);
            }

            @Override
            public int barrier() {
                return step.barrier();
            }
        }));
    }

    WireAnchor anchor(Anchor anchor) {
        switch (anchor.kind()) {
            case WORLD:
                return WireAnchor.world(anchor.offset());
            case PLAYER:
                return WireAnchor.player(anchor.offset());
            default:
                NpcHandle handle = cast.get(anchor.participant());
                if (handle != null && handle.kind() == NpcHandle.Kind.ENTITY && handle.networkId() >= 0) {
                    return WireAnchor.entity(handle.networkId(), anchor.offset());
                }
                Optional<Vec3> position = handle == null ? Optional.empty() : stage.npcPosition(handle);
                if (position.isPresent()) {
                    return WireAnchor.world(position.get().add(anchor.offset()));
                }
                warnings.accept("Participant '" + anchor.participant() + "' is not present; anchoring to the player instead");
                return WireAnchor.player(anchor.offset());
        }
    }
}
