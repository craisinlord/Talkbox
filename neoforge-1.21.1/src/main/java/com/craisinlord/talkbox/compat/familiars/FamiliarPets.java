package com.craisinlord.talkbox.compat.familiars;

import com.craisinlord.talkbox.mc.ability.AbilityHooks;
import net.alshanex.familiarslib.entity.AbstractSpellCastingPet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

final class FamiliarPets implements AbilityHooks.Pets {
    @Override
    public boolean handles(Entity pet) {
        return pet instanceof AbstractSpellCastingPet;
    }

    @Override
    public void adopt(Entity pet, LivingEntity owner) {
        if (pet instanceof AbstractSpellCastingPet familiar && !owner.getUUID().equals(familiar.getOwnerUUID())) {
            familiar.setOwnerUUID(owner.getUUID());
            familiar.setSitting(false);
        }
    }
}
