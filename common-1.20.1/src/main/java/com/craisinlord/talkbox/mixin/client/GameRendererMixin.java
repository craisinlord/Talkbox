package com.craisinlord.talkbox.mixin.client;

import com.craisinlord.talkbox.client.TalkboxClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class GameRendererMixin {
    @Inject(method = "render(FJZ)V", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/gui/components/toasts/ToastComponent;render(Lnet/minecraft/client/gui/GuiGraphics;)V"))
    private void talkbox$renderOverlaysWithHiddenGui(float partialTick, long nanoTime, boolean renderLevel, CallbackInfo ci) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!renderLevel || !TalkboxClient.ready() || !minecraft.options.hideGui || minecraft.screen != null
                || minecraft.level == null || minecraft.getOverlay() != null) {
            return;
        }
        GuiGraphics graphics = new GuiGraphics(minecraft, minecraft.renderBuffers().bufferSource());
        TalkboxClient.onRenderOverlays(graphics);
        graphics.flush();
    }
}
