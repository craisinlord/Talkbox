package com.craisinlord.talkbox.core.sequence.server;

import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.Anchor;
import com.craisinlord.talkbox.core.sequence.StepAction;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.sequence.net.Cue;
import com.craisinlord.talkbox.core.sequence.net.SequenceNetLimits;
import com.craisinlord.talkbox.core.sequence.net.WireAnchor;
import com.craisinlord.talkbox.core.sequence.timeline.TimedStep;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

final class CueEncoder {
    private final Map<String, NpcHandle> cast;
    private final SequenceStage stage;
    private final ValueResolver values;
    private final Consumer<String> warnings;
    private final UUID player;
    private final Map<String, StructureFrame> frames = new HashMap<>();
    private final Set<String> optional;

    CueEncoder(UUID player, Map<String, NpcHandle> cast, SequenceStage stage, ValueResolver values, Consumer<String> warnings) {
        this(player, cast, stage, values, warnings, Set.of());
    }

    CueEncoder(UUID player, Map<String, NpcHandle> cast, SequenceStage stage, ValueResolver values, Consumer<String> warnings, Set<String> optional) {
        this.optional = optional;
        this.player = player;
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
            case STRUCTURE:
            case PIECE:
                return WireAnchor.world(structurePoint(anchor));
            case SHIP:
                return WireAnchor.world(SequenceActors.shipPoint(anchor, player, stage, warnings));
            default:
                NpcHandle handle = cast.get(anchor.participant());
                if (handle != null && handle.kind() == NpcHandle.Kind.ENTITY && handle.networkId() >= 0) {
                    return WireAnchor.entity(handle.networkId(), anchor.offset());
                }
                Optional<Vec3> position = handle == null ? Optional.empty() : stage.npcPosition(handle);
                if (position.isPresent()) {
                    return WireAnchor.world(position.get().add(anchor.offset()));
                }
                if (!optional.contains(anchor.participant())) {
                    warnings.accept("Participant '" + anchor.participant() + "' is not present; anchoring to the player instead");
                }
                return WireAnchor.player(anchor.offset());
        }
    }

    Vec3 structurePoint(Anchor anchor) {
        if (anchor.kind() == Anchor.Kind.PIECE) {
            String selector = anchor.pieceSelector().orElse("");
            StructureFrame frame = frames.computeIfAbsent(SequenceActors.PIECE_KEY + selector, key -> stage.pieceAt(player, selector.isEmpty() ? null : selector)
                    .orElseGet(() -> {
                        warnings.accept((selector.isEmpty() ? "The player is not in a structure piece" : "No piece '" + selector + "' is around the player")
                                + "; framing the player instead");
                        return StructureFrame.around(stage.playerPosition(player));
                    }));
            return frame.point(anchor.offset(), anchor.scale());
        }
        String selector = anchor.structureSelector().orElse("");
        StructureFrame frame = frames.computeIfAbsent(selector, key -> stage.structureAt(player, key.isEmpty() ? null : key).orElseGet(() -> {
            warnings.accept((key.isEmpty() ? "No structure" : "Structure '" + key + "' is not") + " around the player; framing the player instead");
            return StructureFrame.around(stage.playerPosition(player));
        }));
        return frame.point(anchor.offset(), anchor.scale());
    }
}
