package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.core.client.conversation.ConversationView;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.facing.FacingTurns;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class NpcFacingSync {
    public void sync(FacingTurns turns, long nowMillis, float partialTick) {
        if (turns.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        for (NpcHandle npc : turns.active()) {
            Entity entity = level == null ? null : level.getEntity(npc.networkId());
            if (!(entity instanceof LivingEntity living) || !entity.getStringUUID().equals(npc.handle())) {
                turns.finish(npc);
                continue;
            }
            Optional<Facing> facing = minecraft.isPaused() ? turns.advance(npc, shown(living, partialTick), nowMillis) : turns.finish(npc);
            facing.ifPresent(value -> apply(living, value));
        }
    }

    public void restLegs(ConversationView conversation) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!conversation.isActive() || minecraft.level == null || !minecraft.isPaused()) {
            return;
        }
        for (int npc : conversation.actorEntities()) {
            if (minecraft.level.getEntity(npc) instanceof LivingEntity living && !(living instanceof Player)) {
                restLegs(living);
            }
        }
    }

    public static void restLegs(LivingEntity living) {
        if (living.walkAnimation.isMoving() || living.walkAnimation.speed(0f) > 0f) {
            living.walkAnimation.update(0f, 1f);
            living.walkAnimation.update(0f, 1f);
        }
    }

    private static Facing shown(LivingEntity living, float partialTick) {
        return new Facing(Mth.rotLerp(partialTick, living.yBodyRotO, living.yBodyRot),
                Mth.rotLerp(partialTick, living.yHeadRotO, living.yHeadRot), Mth.lerp(partialTick, living.xRotO, living.getXRot()));
    }

    private static void apply(LivingEntity living, Facing facing) {
        living.setYRot(facing.bodyYaw());
        living.yRotO = facing.bodyYaw();
        living.yBodyRot = facing.bodyYaw();
        living.yBodyRotO = facing.bodyYaw();
        living.yHeadRot = facing.headYaw();
        living.yHeadRotO = facing.headYaw();
        living.setXRot(facing.pitch());
        living.xRotO = facing.pitch();
    }
}
