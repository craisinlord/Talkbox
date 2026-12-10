package com.craisinlord.talkbox.client.entity;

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
            animator = null;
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
            animator = null;
        }
    }
}
