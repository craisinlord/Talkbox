package com.craisinlord.talkbox.compat.jade;

import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.server.NpcPresentation;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

public final class NpcJadeData {
    public static final String TAG_NPC = "TalkboxNpc";
    public static final String TAG_TALK = "TalkboxTalk";
    public static final String TAG_NAME = "TalkboxName";
    public static final String TAG_TITLE = "TalkboxTitle";

    private NpcJadeData() {}

    public static void write(CompoundTag data, NpcHandle handle, Player player) {
        Optional<NpcPresentation> presentation = RunningServer.get()
                .flatMap(server -> server.presentation(player.getUUID(), handle));
        if (presentation.isPresent() && !presentation.get().visible()) {
            return;
        }
        data.putString(TAG_NPC, handle.npc().toString());
        data.putBoolean(TAG_TALK, presentation.map(shown -> shown.dialogue() != null).orElse(false));
        presentation.ifPresent(shown -> {
            data.putString(TAG_NAME, shown.nameJson());
            shown.titleJson().ifPresent(title -> data.putString(TAG_TITLE, title));
        });
    }
}
