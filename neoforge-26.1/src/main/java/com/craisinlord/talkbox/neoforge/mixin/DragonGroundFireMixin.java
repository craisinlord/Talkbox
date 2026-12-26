package com.craisinlord.talkbox.neoforge.mixin;

import com.craisinlord.talkbox.mc.combat.WeaponEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.iafenvoy.iceandfire.entity.util.dragon.IafDragonDestructionManager", remap = false)
public abstract class DragonGroundFireMixin {
    @Inject(method = "attackBlock(Lnet/minecraft/world/level/Level;Lcom/iafenvoy/iceandfire/entity/DragonBaseEntity;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V",
            at = @At("HEAD"), cancellable = true, remap = false)
    private static void talkbox$spareGround(Level level, @Coerce Entity dragon, BlockPos pos, BlockState state, CallbackInfo ci) {
        if (WeaponEffects.npcRides(dragon)) {
            ci.cancel();
        }
    }
}
