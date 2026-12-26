package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

final class ProximityService {
    static final long COOLDOWN_TICKS = 6_000;

    private final TalkboxServer server;
    private final ServerSessions sessions;

    ProximityService(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    void update(OnlinePlayer player, Iterable<NpcHandle> handles) {
        Set<String> seen = new HashSet<>();
        long now = server.platform().gameTime();
        for (NpcHandle handle : handles) {
            String key = OnlinePlayer.key(handle);
            seen.add(key);
            Optional<NpcDefinition> found = server.content().content().npc(handle.npc());
            if (found.isEmpty()) {
                continue;
            }
            NpcDefinition npc = found.get();
            double range = npc.behavior().proximityTriggerRange();
            if (range <= 0 || npc.behavior().proximityDialogue() == null) {
                continue;
            }
            double distance = server.platform().distanceTo(player.id(), handle);
            if (!(distance <= range)) {
                player.proximityInRange().remove(key);
                continue;
            }
            if (!player.proximityInRange().add(key)) {
                continue;
            }
            Long last = player.proximityFired().get(key);
            if (last != null && now - last < COOLDOWN_TICKS) {
                continue;
            }
            if (sessions.hasSession(player.id())) {
                continue;
            }
            if (server.startQueue().isBusy(player.id())) {
                player.proximityInRange().remove(key);
                continue;
            }
            NpcPresentation presentation = NpcPresentation.of(npc,
                    server.context(player.id(), npc.id(), handle, new HashMap<>(), new SplittableRandom(now)));
            if (!presentation.visible()) {
                continue;
            }
            StartResult result = sessions.start(player.id(), handle, npc, npc.behavior().proximityDialogue(), null, TriggerKind.PROXIMITY);
            if (result.isStarted()) {
                player.proximityFired().put(key, now);
            }
        }
        player.proximityInRange().retainAll(seen);
    }
}
