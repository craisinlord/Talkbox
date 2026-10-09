package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.Talkbox;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(IntegratedServer.class)
public abstract class IntegratedServerMixin {
    // sp pause skips tickServer so no loader tick event fires, convos would just freeze w/o this
    @Inject(method = "tickPaused", at = @At("TAIL"))
    private void talkbox$tickPaused(CallbackInfo ci) {
        if (Talkbox.isInitialized()) {
            Talkbox.runtime().tickPaused((MinecraftServer) (Object) this);
        }
    }
}
