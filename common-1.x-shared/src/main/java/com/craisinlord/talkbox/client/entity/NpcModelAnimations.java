package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import net.minecraft.client.model.geom.ModelPart;

public final class NpcModelAnimations {
    public interface Animator {
        void animate(TalkboxNpcEntity entity, Limbs limbs, float partialTick);
    }

    public record Limbs(ModelPart head, ModelPart body, ModelPart rightArm, ModelPart leftArm, ModelPart rightLeg, ModelPart leftLeg) {}

    private static volatile Animator animator;

    private NpcModelAnimations() {}

    public static void use(Animator replacement) {
        animator = replacement;
    }

    static void animate(TalkboxNpcEntity entity, NpcPlayerModel model, float partialTick) {
        animate(entity, new Limbs(model.head, model.body, model.rightArm, model.leftArm, model.rightLeg, model.leftLeg), partialTick);
    }

    static void animate(TalkboxNpcEntity entity, Limbs limbs, float partialTick) {
        Animator current = animator;
        if (current == null) {
            return;
        }
        try {
            current.animate(entity, limbs, partialTick);
        } catch (RuntimeException | LinkageError e) {
            animator = null;
            Talkbox.LOGGER.error("Talkbox stops playing attack animations on NPCs until the game restarts", e);
        }
    }
}
