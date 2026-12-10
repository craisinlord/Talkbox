package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;

public final class NpcModelAnimations {
    public interface Animator {
        void animate(TalkboxNpcEntity entity, NpcPlayerModel model, float partialTick);
    }

    private static volatile Animator animator;

    private NpcModelAnimations() {}

    public static void use(Animator replacement) {
        animator = replacement;
    }

    static void animate(TalkboxNpcEntity entity, NpcPlayerModel model, float partialTick) {
        Animator current = animator;
        if (current == null) {
            return;
        }
        try {
            current.animate(entity, model, partialTick);
        } catch (RuntimeException | LinkageError e) {
            animator = null;
        }
    }
}
