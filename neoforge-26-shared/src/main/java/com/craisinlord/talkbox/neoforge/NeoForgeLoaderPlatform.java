package com.craisinlord.talkbox.neoforge;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.mc.LoaderPlatform;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import java.nio.file.Path;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

public final class NeoForgeLoaderPlatform implements LoaderPlatform {
    private final NpcBindingStore bindingStore;

    public NeoForgeLoaderPlatform(NpcBindingStore bindingStore) {
        this.bindingStore = bindingStore;
    }

    @Override
    public String loaderName() {
        return "NeoForge";
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public Path configDirectory() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Path gameDirectory() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public void sendToPlayer(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }

    @Override
    public Boolean permission(ServerPlayer player, TalkboxPermission permission) {
        return NeoForgePermissions.check(player, permission);
    }

    @Override
    public NpcBindingStore bindingStore() {
        return bindingStore;
    }
}
