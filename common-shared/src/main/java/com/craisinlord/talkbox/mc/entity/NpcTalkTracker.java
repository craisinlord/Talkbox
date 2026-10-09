package com.craisinlord.talkbox.mc.entity;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;

public final class NpcTalkTracker {
    private static final float LOOK_TURN_SPEED = 30.0F;

    private final Map<UUID, Set<UUID>> partnersByEntity = new HashMap<>();
    private Predicate<UUID> scripted = id -> false;

    public void setScripted(Predicate<UUID> scripted) {
        this.scripted = scripted == null ? id -> false : scripted;
    }

    public boolean isTalking(Entity entity) {
        if (entity instanceof TalkboxNpcEntity npc) {
            return npc.isTalking();
        }
        Set<UUID> partners = entity == null ? null : partnersByEntity.get(entity.getUUID());
        return partners != null && !partners.isEmpty();
    }

    public void setTalking(Entity entity, UUID player, boolean talking) {
        if (entity instanceof TalkboxNpcEntity npc) {
            npc.setNpcTalking(player, talking);
            return;
        }
        if (!(entity instanceof Mob mob)) {
            return;
        }
        if (talking) {
            partnersByEntity.computeIfAbsent(mob.getUUID(), key -> new LinkedHashSet<>()).add(player);
            mob.getNavigation().stop();
            return;
        }
        Set<UUID> partners = partnersByEntity.get(mob.getUUID());
        if (partners != null) {
            partners.remove(player);
            if (partners.isEmpty()) {
                partnersByEntity.remove(mob.getUUID());
            }
        }
    }

    public void tick(MinecraftServer server) {
        if (partnersByEntity.isEmpty()) {
            return;
        }
        Iterator<Map.Entry<UUID, Set<UUID>>> iterator = partnersByEntity.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Set<UUID>> entry = iterator.next();
            Mob mob = findMob(server, entry.getKey());
            if (mob == null || entry.getValue().isEmpty()) {
                iterator.remove();
                continue;
            }
            if (!scripted.test(mob.getUUID())) {
                mob.getNavigation().stop();
            }
            Player partner = mob.level().getPlayerByUUID(entry.getValue().iterator().next());
            if (partner != null) {
                mob.getLookControl().setLookAt(partner, LOOK_TURN_SPEED, LOOK_TURN_SPEED);
            }
        }
    }

    public void forgetPlayer(UUID player) {
        partnersByEntity.values().forEach(partners -> partners.remove(player));
        partnersByEntity.values().removeIf(Set::isEmpty);
    }

    public void clear() {
        partnersByEntity.clear();
    }

    private static Mob findMob(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof Mob mob && mob.isAlive()) {
                return mob;
            }
        }
        return null;
    }
}
