package com.craisinlord.talkbox.fabric.mixin;

import com.craisinlord.talkbox.Talkbox;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
public abstract class PlayerListMixin {
    // not DISCONNECT, want the same spot neoforge uses so leave runs on the server thread w/ player still listed
    @Inject(method = "remove", at = @At("HEAD"))
    private void talkbox$playerLeaving(ServerPlayer player, CallbackInfo ci) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().playerLeave(player);
        }
    }
}
