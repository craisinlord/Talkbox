package com.craisinlord.talkbox.client.entity;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.craisinlord.talkbox.client.platform.McIds;
import com.craisinlord.talkbox.core.npc.VillagerDress;
import com.craisinlord.talkbox.mc.entity.TalkboxNpcEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerDataHolder;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.level.Level;
import org.slf4j.LoggerFactory;

public final class NpcDisguiseCache {
    private final Map<Integer, Dummy> dummies = new HashMap<>();
    private final Set<ResourceLocation> rejected = new HashSet<>();
    private final NpcDisguiseEquipment equipment = new NpcDisguiseEquipment();
    private static final int EVICT_TICKS = 100;

    private final Map<Entity, VillagerDress> dressed = new IdentityHashMap<>();

    private final VillagerPieces pieces = new VillagerPieces();

    private Level level;
    private int ticks;
    private int frame;

    public void nextFrame() {
        frame++;
    }

    public Entity dummyFor(TalkboxNpcEntity npc) {
        ResourceLocation typeId = npc.disguiseType().orElse(null);
        if (typeId == null || rejected.contains(typeId)) {
            return null;
        }
        if (npc.level() != level) {
            clear();
            level = npc.level();
        }
        try {
            return dummyOf(npc, typeId);
        } catch (RuntimeException e) {
            reject(typeId, e);
            return null;
        }
    }

    public VillagerDress dressOf(Entity drawn) {
        return dressed.get(drawn);
    }

    public VillagerPieces.Look pieces(VillagerDress dress) {
        return pieces.of(dress.profession());
    }

    public void reloadPieces() {
        pieces.reload();
    }

    public void failed(Entity dummy, RuntimeException error) {
        reject(BuiltInRegistries.ENTITY_TYPE.getKey(dummy.getType()), error);
    }

    private void reject(ResourceLocation typeId, RuntimeException error) {
        if (rejected.add(typeId)) {
            LoggerFactory.getLogger("Talkbox").error("Talkbox stops drawing NPCs as {} until the world is left: it failed", typeId, error);
        }
    }

    private Entity dummyOf(TalkboxNpcEntity npc, ResourceLocation typeId) {
        Dummy dummy = dummies.get(npc.getId());
        EntityType<?> type = typeFor(typeId);
        if (type == null) {
            rejected.add(typeId);
            return null;
        }
        if (dummy == null || dummy.entity.getType() != type) {
            Entity created = type.create(npc.level());
            if (created == null) {
                rejected.add(typeId);
                return null;
            }
            dummy = new Dummy(created, frame - 1);
            dummies.put(npc.getId(), dummy);
            equipment.forget(npc.getId());
        }
        if (dummy.frame != frame || !same(npc, dummy.entity)) {
            copyState(npc, dummy.entity);
            if (dummy.entity instanceof VillagerDataHolder villager) {
                dress(npc.villagerDress(), villager);
                if (npc.villagerDress() == null) {
                    dressed.remove(dummy.entity);
                } else {
                    dressed.put(dummy.entity, npc.villagerDress());
                }
            }
            if (dummy.entity instanceof LivingEntity living) {
                equipment.copy(npc, living);
            }
            dummy.frame = frame;
        }
        return dummy.entity;
    }

    private static boolean same(TalkboxNpcEntity npc, Entity dummy) {
        if (dummy.tickCount != npc.tickCount || dummy.getX() != npc.getX() || dummy.getY() != npc.getY() || dummy.getZ() != npc.getZ()
                || dummy.getYRot() != npc.getYRot() || dummy.yRotO != npc.yRotO || dummy.getXRot() != npc.getXRot() || dummy.xRotO != npc.xRotO) {
            return false;
        }
        if (dummy instanceof LivingEntity living) {
            return living.yBodyRot == npc.yBodyRot && living.yBodyRotO == npc.yBodyRotO && living.yHeadRot == npc.yHeadRot
                    && living.yHeadRotO == npc.yHeadRotO;
        }
        return true;
    }

    public void tick(Level current) {
        if (level == null) {
            return;
        }
        if (current != level) {
            clear();
        } else if (++ticks % EVICT_TICKS == 0) {
            dummies.keySet().removeIf(id -> {
                boolean gone = current.getEntity(id) == null;
                if (gone) {
                    equipment.forget(id);
                }
                return gone;
            });
            dressed.keySet().removeIf(entity -> dummies.values().stream().noneMatch(dummy -> dummy.entity == entity));
        }
    }

    public void clear() {
        dummies.clear();
        dressed.clear();
        rejected.clear();
        equipment.clear();
        level = null;
    }

    private static EntityType<?> typeFor(ResourceLocation id) {
        Optional<EntityType<?>> type = BuiltInRegistries.ENTITY_TYPE.getOptional(id);
        return type.filter(t -> t != EntityType.PLAYER).orElse(null);
    }

    private static void dress(VillagerDress dress, VillagerDataHolder villager) {
        VillagerProfession profession = dress == null || dress.profession() == null ? VillagerProfession.NONE
                : BuiltInRegistries.VILLAGER_PROFESSION.getOptional(McIds.toMc(dress.profession())).orElse(VillagerProfession.NONE);
        VillagerType biome = dress == null || dress.biome() == null ? VillagerType.PLAINS
                : BuiltInRegistries.VILLAGER_TYPE.getOptional(McIds.toMc(dress.biome())).orElse(VillagerType.PLAINS);
        VillagerData worn = villager.getVillagerData();
        if (worn.getProfession() != profession || worn.getType() != biome) {
            villager.setVillagerData(new VillagerData(biome, profession, 1));
        }
    }

    private static void swing(TalkboxNpcEntity npc, LivingEntity living) {
        float progress = TalkboxClient.state().models().playsGesture(npc, living) ? 0f : Math.max(0f, NpcGestures.swing(npc));
        living.swingingArm = InteractionHand.MAIN_HAND;
        living.attackAnim = progress;
        living.oAttackAnim = progress;
    }

    private static void walk(TalkboxNpcEntity npc, LivingEntity dummy, boolean ticked) {
        if (!npc.walkAnimation.isMoving() && npc.walkAnimation.speed(0f) <= 0f) {
            dummy.walkAnimation.update(0f, 1f);
            dummy.walkAnimation.update(0f, 1f);
        } else if (ticked) {
            dummy.walkAnimation.update(npc.walkAnimation.speed(), 1f);
        } else {
            dummy.walkAnimation.setSpeed(npc.walkAnimation.speed());
        }
    }

    private static void copyState(TalkboxNpcEntity npc, Entity dummy) {
        dummy.setPos(npc.getX(), npc.getY(), npc.getZ());
        dummy.xo = npc.xo;
        dummy.yo = npc.yo;
        dummy.zo = npc.zo;
        dummy.xOld = npc.xOld;
        dummy.yOld = npc.yOld;
        dummy.zOld = npc.zOld;
        dummy.setYRot(npc.getYRot());
        dummy.yRotO = npc.yRotO;
        dummy.setXRot(npc.getXRot());
        dummy.xRotO = npc.xRotO;
        boolean ticked = dummy.tickCount != npc.tickCount;
        dummy.tickCount = npc.tickCount;
        dummy.setOnGround(npc.onGround());
        if (dummy instanceof LivingEntity living) {
            living.yBodyRot = npc.yBodyRot;
            living.yBodyRotO = npc.yBodyRotO;
            living.yHeadRot = npc.yHeadRot;
            living.yHeadRotO = npc.yHeadRotO;
            living.hurtTime = npc.hurtTime;
            walk(npc, living, ticked);
            swing(npc, living);
        }
    }

    private static final class Dummy {
        private final Entity entity;
        private int frame;

        private Dummy(Entity entity, int frame) {
            this.entity = entity;
            this.frame = frame;
        }
    }
}
