package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.gesture.client.ClientGestureModel;
import java.util.Optional;
import java.util.function.Function;

public final class ModelPlayback {
    public record Frame(String pose, boolean moving, boolean talking, Optional<ClientGestureModel.Running> gesture, long nowMillis) {}

    private final ModelAnimations animations;
    private final Function<String, Optional<ModelGesturePlayer.Clip>> clips;
    private final ModelGesturePlayer gestures;
    private final long startMillis;
    private String base = "";
    private String pose = ModelStates.STAND;
    private long now;
    private int endings;
    private boolean wasPlaying;

    public ModelPlayback(NpcModelDefinition definition, ModelAnimations animations, Function<String, Optional<ModelGesturePlayer.Clip>> clips,
            long startMillis) {
        this.animations = animations;
        this.clips = clips;
        this.gestures = new ModelGesturePlayer(definition.blendMillis());
        this.startMillis = startMillis;
        this.now = startMillis;
    }

    public void update(Frame frame) {
        now = Math.max(now, frame.nowMillis());
        pose = ModelStates.pose(frame.pose());
        base = animations.state(frame.pose(), frame.moving(), frame.talking());
        gestures.update(pose.equals(ModelStates.SLEEP) ? Optional.empty() : frame.gesture(), this::clip, now);
        boolean playing = gestures.playing(now);
        if (wasPlaying && !playing) {
            endings++;
        }
        wasPlaying = playing;
    }

    private Optional<ModelGesturePlayer.Clip> clip(String gesture) {
        String animation = animations.gesture(gesture);
        return animation.isEmpty() ? Optional.empty() : clips.apply(animation);
    }

    public String base() {
        return base;
    }

    public boolean asleep() {
        return pose.equals(ModelStates.SLEEP);
    }

    public String gesture() {
        return gestures.playing(now) ? gestures.animation() : "";
    }

    public int gesturePlays() {
        return gestures.plays();
    }

    public int gestureEndings() {
        return endings;
    }

    public boolean gestureReplaced() {
        return gestures.replaced();
    }

    public float gestureWeight() {
        return gestures.weight(now);
    }

    public double ticks() {
        return (now - startMillis) / (double) NpcModelDefinition.MILLIS_PER_TICK;
    }
}
