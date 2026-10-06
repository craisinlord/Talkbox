package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.net.message.OpenNpcPicker;
import com.craisinlord.talkbox.core.net.message.PickNpc;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

final class WandBridge implements ServerService {
    private final TalkboxServer server;
    private final Map<UUID, WandTarget> open = new HashMap<>();

    WandBridge(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "wands";
    }

    boolean open(UUID player, WandTarget target, String label, TbId current) {
        if (!server.isReady(player) || !server.platform().hasPermission(player, TalkboxPermission.WAND)) {
            return false;
        }
        List<NpcDefinition> npcs = server.content().content().npcs().stream()
                .sorted(Comparator.comparing(npc -> npc.id().toString())).toList();
        List<OpenNpcPicker.Entry> entries = npcs.stream().limit(OpenNpcPicker.MAX_ENTRIES)
                .map(npc -> new OpenNpcPicker.Entry(npc.id(), Texts.clip(Texts.plain(npc.name()), OpenNpcPicker.MAX_NAME_CHARS),
                        Texts.translateKey(npc.name()))).toList();
        open.put(player, target);
        server.outbound().send(player, new OpenNpcPicker(target, Texts.clip(label, OpenNpcPicker.MAX_LABEL_CHARS), current, entries,
                Math.min(npcs.size(), OpenNpcPicker.MAX_TOTAL)));
        return true;
    }

    void pick(UUID player, PickNpc message) {
        WandTarget opened = open.remove(player);
        if (opened == null || !message.target().isWand() && !message.target().equals(opened)) {
            return;
        }
        if (!server.platform().hasPermission(player, TalkboxPermission.WAND)) {
            return;
        }
        if (message.npc() != null && server.content().content().npc(message.npc()).isEmpty()) {
            server.platform().sendChat(player, List.of(ChatLine.of("No NPC definition " + message.npc() + " is loaded", ChatLine.Tone.ERROR)));
            return;
        }
        server.platform().useWand(player, message.target(), message.npc());
    }

    @Override
    public void playerLeft(UUID player) {
        open.remove(player);
    }

    @Override
    public void stop() {
        open.clear();
    }
}
