package com.craisinlord.talkbox.mc.entity;

import com.craisinlord.talkbox.mc.server.EntityActions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;

public final class NpcProtection {
    public static final String INVULNERABLE_TAG = "talkbox.invulnerable";

    private NpcProtection() {}

    public static void apply(Entity entity, boolean invulnerable, boolean persistent) {
        if (entity instanceof TalkboxNpcEntity npc) {
            EntityActions.setInvulnerable(npc, invulnerable);
            npc.setPersistent(persistent);
            return;
        }
        if (!invulnerable) {
            release(entity);
        } else if (!EntityActions.isInvulnerable(entity)) {
            EntityActions.setInvulnerable(entity, true);
            entity.addTag(INVULNERABLE_TAG);
        }
        if (persistent && entity instanceof Mob mob) {
            mob.setPersistenceRequired();
        }
    }

    public static void clear(Entity entity) {
        if (entity instanceof TalkboxNpcEntity) {
            apply(entity, true, true);
        } else {
            release(entity);
        }
    }

    private static void release(Entity entity) {
        if (entity.removeTag(INVULNERABLE_TAG)) {
            EntityActions.setInvulnerable(entity, false);
        }
    }
}
