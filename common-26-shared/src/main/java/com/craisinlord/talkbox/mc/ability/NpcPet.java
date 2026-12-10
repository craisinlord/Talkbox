package com.craisinlord.talkbox.mc.ability;

import com.craisinlord.talkbox.core.ability.PetSpec;
import com.craisinlord.talkbox.mc.combat.CombatTags;
import com.craisinlord.talkbox.mc.server.EntityActions;
import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.phys.Vec3;

public final class NpcPet {
    private static final int RECONCILE_TICKS = 20;
    private static final int FOLLOW_TICKS = 10;
    private static final double TELEPORT_DISTANCE = 24.0;
    private static final double FOLLOW_SPEED = 1.15;

    private final LivingEntity npc;
    private PetSpec spec;
    private Entity pet;
    private boolean ownAi;
    private int reconcileIn;
    private int followIn;

    public NpcPet(LivingEntity npc) {
        this.npc = npc;
    }

    public void setSpec(PetSpec replacement) {
        if (spec == null ? replacement == null : spec.equals(replacement)) {
            return;
        }
        spec = replacement;
        remove();
        reconcileIn = 0;
    }

    public Optional<Entity> pet() {
        return pet == null || pet.isRemoved() ? Optional.empty() : Optional.of(pet);
    }

    public void tick() {
        if (!(npc.level() instanceof ServerLevel level)) {
            return;
        }
        if (--reconcileIn <= 0) {
            reconcileIn = RECONCILE_TICKS;
            reconcile(level);
        }
        if (pet == null || ownAi || --followIn > 0) {
            return;
        }
        followIn = FOLLOW_TICKS;
        follow();
    }

    public void remove() {
        if (pet != null && !pet.isRemoved()) {
            pet.discard();
        }
        Entity stray = Companions.find(npc, AbilityTags.PET);
        if (stray != null) {
            stray.discard();
        }
        pet = null;
        ownAi = false;
    }

    private void reconcile(ServerLevel level) {
        boolean away = npc.entityTags().contains(CombatTags.AWAY) || npc.isInvisible();
        if (spec == null || away) {
            if (pet != null || spec != null) {
                remove();
            }
            return;
        }
        if (pet != null && (pet.isRemoved() || !pet.isAlive())) {
            pet = null;
        }
        if (pet != null && pet.level() != npc.level()) {
            pet.discard();
            pet = null;
        }
        if (pet == null) {
            pet = Companions.find(npc, AbilityTags.PET);
            if (pet != null) {
                adopt(pet);
            }
        }
        if (pet != null) {
            return;
        }
        Vec3 at = npc.position().add(npc.getRandom().nextDouble() * 2 - 1, 0, npc.getRandom().nextDouble() * 2 - 1);
        Entity created = Companions.spawn(level, spec.entity(), spec.nbt(), at, npc.getYRot(), npc, AbilityTags.PET);
        if (created == null) {
            return;
        }
        if (spec.invulnerable()) {
            EntityActions.setInvulnerable(created, true);
        }
        pet = created;
        adopt(created);
    }

    private void adopt(Entity created) {
        Optional<AbilityHooks.Pets> hook = AbilityHooks.petsFor(created);
        if (hook.isPresent()) {
            hook.get().adopt(created, npc);
            ownAi = true;
            return;
        }
        ownAi = false;
        if (created instanceof TamableAnimal tamable) {
            tamable.setTame(true, false);
            tamable.setOwner(npc);
        }
    }

    private void follow() {
        double distance = pet.distanceTo(npc);
        if (distance > TELEPORT_DISTANCE) {
            pet.teleportTo(npc.getX(), npc.getY(), npc.getZ());
            if (pet instanceof Mob mob) {
                mob.getNavigation().stop();
            }
            return;
        }
        if (!(pet instanceof Mob mob)) {
            return;
        }
        if (distance > spec.distance() + 1.5) {
            mob.getNavigation().moveTo(npc, FOLLOW_SPEED);
        } else if (distance < spec.distance()) {
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(npc, 10.0F, 10.0F);
        }
    }
}
