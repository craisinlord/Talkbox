package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.net.message.ClientboundMessage;
import com.craisinlord.talkbox.core.net.message.NpcEmoteMessage;
import com.craisinlord.talkbox.core.net.message.NpcGestureMessage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import java.util.Collection;
import java.util.UUID;
import java.util.function.BiPredicate;

final class EmoteBroadcast {
    static final double RANGE = 48.0;

    private EmoteBroadcast() {}

    static int send(ServerPlatform platform, Outbound outbound, Collection<UUID> recipients, BiPredicate<UUID, NpcHandle> sees,
            NpcHandle npc, String emote, int ticks) {
        if (npc == null || npc.kind() == NpcHandle.Kind.VIRTUAL) {
            return 0;
        }
        String name = emote == null ? "" : emote.trim();
        if (name.length() > EmoteCatalog.MAX_NAME_CHARS) {
            platform.log().warn("Talkbox emote name is too long: " + name.substring(0, EmoteCatalog.MAX_NAME_CHARS));
            return 0;
        }
        int duration = Math.max(EmoteCatalog.OWN_TICKS, Math.min(EmoteCatalog.MAX_TICKS, ticks));
        return send(platform, outbound, recipients, sees, npc, new NpcEmoteMessage(npc, name, duration));
    }

    static int gesture(ServerPlatform platform, Outbound outbound, Collection<UUID> recipients, BiPredicate<UUID, NpcHandle> sees,
            NpcHandle npc, String gesture, int ticks) {
        if (npc == null || npc.kind() != NpcHandle.Kind.ENTITY) {
            return 0;
        }
        String name = gesture == null ? "" : gesture.trim();
        if (!GestureCatalog.isWellFormed(name)) {
            platform.log().warn("Talkbox cannot play a gesture named '" + Texts.clip(name, GestureCatalog.MAX_NAME_CHARS) + "'");
            return 0;
        }
        int duration = Math.max(0, Math.min(GestureCatalog.MAX_TICKS, ticks));
        return send(platform, outbound, recipients, sees, npc, new NpcGestureMessage(npc, name, duration));
    }

    private static int send(ServerPlatform platform, Outbound outbound, Collection<UUID> recipients, BiPredicate<UUID, NpcHandle> sees,
            NpcHandle npc, ClientboundMessage message) {
        int sent = 0;
        for (UUID player : recipients) {
            double distance;
            try {
                distance = platform.distanceTo(player, npc);
            } catch (RuntimeException e) {
                platform.log().error("Talkbox could not measure the distance from " + player + " to " + npc.npc(), e);
                continue;
            }
            if (distance <= RANGE && sees.test(player, npc) && outbound.send(player, message)) {
                sent++;
            }
        }
        return sent;
    }
}
