package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.json.Suggestions;
import com.craisinlord.talkbox.core.bark.BarkStyle;
import com.craisinlord.talkbox.core.bark.net.BarkClear;
import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.net.message.BarkClearMessage;
import com.craisinlord.talkbox.core.net.message.BarkShowMessage;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

final class OrphanNotices implements ServerService {
    static final double SHOW_RANGE = 32.0;
    static final int BUBBLE_TICKS = 600;
    static final long RENEW_TICKS = 500L;
    static final long CHAT_COOLDOWN_TICKS = 40L;
    static final String PREFIX = "[Talkbox] ";
    private static final String BARK_REF = "talkbox:missing_npc";
    private static final TbId SPEAKER = TbId.talkbox("narrator");
    private static final String COPY_HOVER = "Click to copy ";

    private final TalkboxServer server;
    private final Map<UUID, Map<String, Shown>> shown = new HashMap<>();
    private final Map<UUID, Map<String, Long>> told = new HashMap<>();
    private final Set<TbId> logged = new HashSet<>();

    private record Shown(NpcHandle handle, long since) {}

    OrphanNotices(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "orphan notices";
    }

    @Override
    public void npcChanged(NpcChange change) {
        unbound(change.handle());
    }

    boolean isOrphan(NpcHandle handle) {
        return handle.kind() != NpcHandle.Kind.VIRTUAL && server.content() != ServerContent.EMPTY
                && server.content().content().npc(handle.npc()).isEmpty();
    }

    void nearby(UUID player, Collection<NpcHandle> handles) {
        Map<String, NpcHandle> wanted = new LinkedHashMap<>();
        for (NpcHandle handle : handles) {
            if (isOrphan(handle)) {
                logOnce(handle);
                wanted.put(OnlinePlayer.key(handle), handle);
            }
        }
        if (wanted.isEmpty() && !shown.containsKey(player)) {
            return;
        }
        if (!wanted.isEmpty() && !mayKnow(player)) {
            wanted.clear();
        }
        wanted.values().removeIf(handle -> !(server.platform().distanceTo(player, handle) <= SHOW_RANGE));
        Map<String, Shown> mine = shown.computeIfAbsent(player, key -> new LinkedHashMap<>());
        for (Map.Entry<String, Shown> entry : new ArrayList<>(mine.entrySet())) {
            if (!wanted.containsKey(entry.getKey())) {
                mine.remove(entry.getKey());
                hide(player, entry.getValue().handle());
            }
        }
        long now = server.platform().gameTime();
        wanted.forEach((key, handle) -> {
            Shown last = mine.get(key);
            if (last == null || now - last.since() >= RENEW_TICKS || now < last.since()) {
                mine.put(key, new Shown(handle, now));
                server.outbound().send(player, new BarkShowMessage(new BarkShow(handle, BARK_REF, SPEAKER,
                        "[b]Missing NPC[/b]: " + handle.npc(), null, "", null, BUBBLE_TICKS, BarkStyle.INSTANT | BarkStyle.NO_VOICE)));
            }
        });
        if (mine.isEmpty()) {
            shown.remove(player);
        }
    }

    boolean interact(UUID player, NpcHandle handle) {
        if (!isOrphan(handle)) {
            return false;
        }
        logOnce(handle);
        if (!mayKnow(player)) {
            return false;
        }
        long now = server.platform().gameTime();
        Map<String, Long> mine = told.computeIfAbsent(player, key -> new HashMap<>());
        Long last = mine.get(OnlinePlayer.key(handle));
        if (last == null || now - last >= CHAT_COOLDOWN_TICKS || now < last) {
            mine.put(OnlinePlayer.key(handle), now);
            server.platform().sendChat(player, lines(handle));
        }
        return true;
    }

    void unbound(String handleText) {
        for (Map.Entry<UUID, Map<String, Shown>> entry : shown.entrySet()) {
            entry.getValue().values().removeIf(last -> {
                boolean gone = last.handle().handle().equals(handleText);
                if (gone) {
                    hide(entry.getKey(), last.handle());
                }
                return gone;
            });
        }
    }

    @Override
    public void contentReloaded(ContentSet content) {
        logged.clear();
        told.clear();
        shown.forEach((player, mine) -> mine.values().removeIf(last -> {
            boolean restored = !isOrphan(last.handle());
            if (restored) {
                hide(player, last.handle());
            }
            return restored;
        }));
    }

    @Override
    public void playerLeft(UUID player) {
        shown.remove(player);
        told.remove(player);
    }

    @Override
    public void stop() {
        shown.clear();
        told.clear();
        logged.clear();
    }

    private boolean mayKnow(UUID player) {
        return server.platform().hasPermission(player, TalkboxPermission.NOTIFY_ORPHANS);
    }

    private void hide(UUID player, NpcHandle handle) {
        server.outbound().send(player, new BarkClearMessage(new BarkClear(handle)));
    }

    private void logOnce(NpcHandle handle) {
        if (logged.add(handle.npc())) {
            server.platform().log().warn("Talkbox: " + place(handle) + " is bound to " + handle.npc()
                    + ", but no NPC with that id is loaded" + suggestion(handle) + "; it does nothing until the NPC file is back or it is unbound");
        }
    }

    private List<ChatLine> lines(NpcHandle handle) {
        List<ChatLine> lines = new ArrayList<>();
        String id = handle.npc().toString();
        lines.add(new ChatLine(PREFIX + "This " + (handle.kind() == NpcHandle.Kind.BLOCK ? "block" : "entity") + " is bound to " + id
                + ", but no NPC with that id is loaded" + suggestion(handle) + ". Players get no conversation from it.", ChatLine.Tone.ERROR, id, COPY_HOVER + id));
        String file = "data/" + handle.npc().namespace() + "/talkbox/npc/" + handle.npc().path() + ".json";
        lines.add(new ChatLine("  Restore " + file + " (or fix its errors, see /talkbox lint) and run /reload,", ChatLine.Tone.WARNING, file, COPY_HOVER + file));
        if (handle.kind() == NpcHandle.Kind.BLOCK) {
            String command = "/talkbox wand " + id;
            lines.add(new ChatLine("  or unbind it: run " + command + " and right-click the block with that wand.", ChatLine.Tone.WARNING, command, COPY_HOVER + command));
        } else {
            String command = "/talkbox unbind " + handle.handle();
            lines.add(new ChatLine("  or unbind it: " + command, ChatLine.Tone.WARNING, command, COPY_HOVER + command));
        }
        return lines;
    }

    private String suggestion(NpcHandle handle) {
        return Suggestions.didYouMean(handle.npc().toString(), server.commands().npcSuggestions());
    }

    private static String place(NpcHandle handle) {
        return handle.kind() == NpcHandle.Kind.BLOCK ? "the block at " + handle.handle() : "the entity " + handle.handle();
    }
}
