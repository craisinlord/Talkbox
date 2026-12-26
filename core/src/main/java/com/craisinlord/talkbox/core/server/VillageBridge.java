package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import com.craisinlord.talkbox.core.village.PlayerVillages;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.village.VillageLink;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class VillageBridge implements ServerService {
    private static final int TRACK_TICKS = 20;
    private static final int NPC_TICKS = 100;
    private static final int MAX_NPCS = 2_048;

    private record Focus(UUID player, TbId quest) {}

    private record Seen(Optional<Village> village, long until) {}

    private final TalkboxServer server;
    private final Map<UUID, Village> current = new HashMap<>();
    private final Map<String, Seen> npcs = new HashMap<>();
    private final Deque<Focus> focus = new ArrayDeque<>();

    VillageBridge(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "villages";
    }

    @Override
    public void playerLeft(UUID player) {
        current.remove(player);
    }

    @Override
    public void stop() {
        current.clear();
        npcs.clear();
        focus.clear();
    }

    void tick() {
        for (OnlinePlayer player : new ArrayList<>(server.onlineStates())) {
            if (Math.floorMod(server.ticks() + player.id().hashCode(), TRACK_TICKS) == 0) {
                track(player);
            }
        }
    }

    private void track(OnlinePlayer player) {
        Village now = server.platform().villageAt(player.id()).orElse(null);
        if (now == null) {
            current.remove(player.id());
            return;
        }
        boolean entered = !now.equals(current.put(player.id(), now));
        boolean visited = villages(player).visit(now);
        if (visited) {
            player.state().markDirty();
        }
        if (entered || visited) {
            player.markMarkersDirty();
        }
    }

    public Optional<Village> current(UUID player) {
        return Optional.ofNullable(current.get(player));
    }

    List<UUID> inside(Village village) {
        return current.entrySet().stream().filter(entry -> entry.getValue().equals(village)).map(Map.Entry::getKey).toList();
    }

    VillageLink link(OnlinePlayer playerOrNull, NpcHandle npc) {
        return new VillageLink() {
            @Override
            public Optional<Village> village() {
                return resolve(playerOrNull, npc);
            }

            @Override
            public Optional<Village> village(TbId structure) {
                Optional<Village> usual = resolve(playerOrNull, npc).filter(village -> village.structure().equals(structure));
                return usual.isPresent() || playerOrNull == null ? usual : villages(playerOrNull).visited(structure);
            }

            @Override
            public void missed(String variable) {
                server.platform().log().warn("Talkbox could not set " + variable + ": neither the NPC nor the player belongs to a village");
            }
        };
    }

    private Optional<Village> resolve(OnlinePlayer player, NpcHandle npc) {
        if (player != null) {
            for (Focus open : focus) {
                Optional<Village> bound = open.player().equals(player.id()) ? villages(player).quest(open.quest()) : Optional.empty();
                if (bound.isPresent()) {
                    return bound;
                }
            }
        }
        Optional<Village> theirs = npc == null ? Optional.empty() : ofNpc(npc);
        if (theirs.isPresent() || player == null) {
            return theirs;
        }
        Village here = current.get(player.id());
        return here == null ? villages(player).last() : Optional.of(here);
    }

    private Optional<Village> ofNpc(NpcHandle npc) {
        long now = server.ticks();
        Seen seen = npcs.get(npc.handle());
        if (seen != null && seen.until() > now) {
            return seen.village();
        }
        if (npcs.size() >= MAX_NPCS) {
            npcs.clear();
        }
        Optional<Village> found = server.platform().villageOf(npc);
        npcs.put(npc.handle(), new Seen(found, now + NPC_TICKS));
        return found;
    }

    void within(UUID player, TbId quest, Runnable body) {
        focus.push(new Focus(player, quest));
        try {
            body.run();
        } finally {
            focus.pop();
        }
    }

    void questChanged(OnlinePlayer player, QuestChange change) {
        if (change instanceof QuestChange.Started) {
            villages(player).bind(change.quest(), null);
            villages(player).bind(change.quest(), resolve(player, null).orElse(null));
        } else if (change instanceof QuestChange.Reset) {
            villages(player).bind(change.quest(), null);
        }
    }

    private static PlayerVillages villages(OnlinePlayer player) {
        return player.state().sections().get(PlayerVillages.SECTION);
    }
}
