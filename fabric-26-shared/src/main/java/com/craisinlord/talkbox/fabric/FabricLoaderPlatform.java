package com.craisinlord.talkbox.fabric;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.mc.LoaderPlatform;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import java.nio.file.Path;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

public final class FabricLoaderPlatform implements LoaderPlatform {
    private final NpcBindingStore bindingStore;

    public FabricLoaderPlatform(NpcBindingStore bindingStore) {
        this.bindingStore = bindingStore;
    }

    @Override
    public String loaderName() {
        return "Fabric";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return FabricLoader.getInstance().isModLoaded(modId);
    }

    @Override
    public Path configDirectory() {
        return FabricLoader.getInstance().getConfigDir();
    }

    @Override
    public Path gameDirectory() {
        return FabricLoader.getInstance().getGameDir();
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        ServerPlayNetworking.send(player, payload);
    }

    @Override
    public Boolean permission(ServerPlayer player, TalkboxPermission permission) {
        return FabricPermissions.check(player, permission);
    }

    @Override
    public NpcBindingStore bindingStore() {
        return bindingStore;
    }
}
