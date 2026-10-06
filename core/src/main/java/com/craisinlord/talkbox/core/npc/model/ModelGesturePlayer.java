package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.gesture.client.ClientGestureModel;
import java.util.Optional;
import java.util.function.Function;

public final class ModelGesturePlayer {
    public record Clip(String animation, boolean loops, long lengthMillis) {}

    private final int blendMillis;
    private ClientGestureModel.Running seen;
    private Clip clip;
    private long start;
    private long end;
    private int plays;
    private boolean replaced;

    public ModelGesturePlayer(int blendMillis) {
        this.blendMillis = Math.max(0, blendMillis);
    }

    public void update(Optional<ClientGestureModel.Running> running, Function<String, Optional<Clip>> clips, long now) {
        ClientGestureModel.Running next = running.orElse(null);
        if (next != null && !next.equals(seen)) {
            begin(next, clips.apply(next.gesture()).orElse(null), now);
        } else if (next == null && seen != null && now < seen.startMillis() + seen.durationMillis()) {
            end = Math.min(end, now + blendMillis);
        }
        seen = next;
        if (clip != null && now >= end) {
            clip = null;
        }
    }

    private void begin(ClientGestureModel.Running next, Clip found, long now) {
        if (found == null) {
            end = Math.min(end, now + blendMillis);
            return;
        }
        replaced = playing(now);
        clip = found;
        start = Math.min(now, next.startMillis());
        long asked = Math.max(next.durationMillis(), 2L * blendMillis);
        end = start + (found.loops() ? asked : Math.max(asked, found.lengthMillis()));
        plays++;
    }

    public boolean playing(long now) {
        return clip != null && now < end;
    }

    public String animation() {
        return clip == null ? "" : clip.animation();
    }

    public int plays() {
        return plays;
    }

    public boolean replaced() {
        return replaced;
    }

    public float weight(long now) {
        if (!playing(now)) {
            return 0f;
        }
        if (blendMillis == 0) {
            return 1f;
        }
        float in = replaced ? 1f : clamp((now - start) / (float) blendMillis);
        float t = Math.min(in, clamp((end - now) / (float) blendMillis));
        return t * t * (3f - 2f * t);
    }

    private static float clamp(float value) {
        return Math.max(0f, Math.min(1f, value));
    }
}
