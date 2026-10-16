package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.mc.binding.NpcBindingStore;
import com.craisinlord.talkbox.mc.net.TalkboxPayload;
import java.nio.file.Path;
import net.minecraft.server.level.ServerPlayer;

public interface LoaderPlatform {
    String loaderName();

    boolean isModLoaded(String modId);

    Path configDirectory();

    Path gameDirectory();

    void sendToPlayer(ServerPlayer player, TalkboxPayload payload);

    Boolean permission(ServerPlayer player, TalkboxPermission permission);

    NpcBindingStore bindingStore();
}
