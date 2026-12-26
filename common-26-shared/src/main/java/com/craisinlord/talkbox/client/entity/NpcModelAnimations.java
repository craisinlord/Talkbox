package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;

public final class NpcModelAnimations {
    public interface Animator {
        Pose sample(TalkboxNpcEntity entity, float partialTick);
    }

    public interface Pose {
        void apply(NpcPlayerModel model);
    }

    private static volatile Animator animator;

    private NpcModelAnimations() {}

    public static void use(Animator replacement) {
        animator = replacement;
    }

    static Pose sample(TalkboxNpcEntity entity, float partialTick) {
        Animator current = animator;
        if (current == null) {
            return null;
        }
        try {
            return current.sample(entity, partialTick);
        } catch (RuntimeException | LinkageError e) {
            stop(e);
            return null;
        }
    }

    static void apply(Pose pose, NpcPlayerModel model) {
        if (pose == null) {
            return;
        }
        try {
            pose.apply(model);
        } catch (RuntimeException | LinkageError e) {
            stop(e);
        }
    }

    private static void stop(Throwable error) {
        animator = null;
        Talkbox.LOGGER.error("Talkbox stops playing attack animations on NPCs until the game restarts", error);
    }
}
