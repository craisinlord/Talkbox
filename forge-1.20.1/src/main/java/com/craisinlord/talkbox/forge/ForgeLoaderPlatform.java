package com.craisinlord.talkbox.forge;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.mc.LoaderPlatform;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import java.nio.file.Path;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;

public final class ForgeLoaderPlatform implements LoaderPlatform {
    private final NpcBindingStore bindingStore;

    public ForgeLoaderPlatform(NpcBindingStore bindingStore) {
        this.bindingStore = bindingStore;
    }

    @Override
    public String loaderName() {
        return "Forge";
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
    public void sendToPlayer(ServerPlayer player, TalkboxPayload payload) {
        ForgeNetwork.sendToPlayer(player, payload);
    }

    @Override
    public Boolean permission(ServerPlayer player, TalkboxPermission permission) {
        return ForgePermissions.check(player, permission);
    }

    @Override
    public NpcBindingStore bindingStore() {
        return bindingStore;
    }
}
