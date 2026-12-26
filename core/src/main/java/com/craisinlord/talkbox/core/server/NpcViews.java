package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.logic.Condition;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.NpcLookMessage;
import com.craisinlord.talkbox.core.npc.NpcLook;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Predicate;

final class NpcViews implements ServerService {
    static final int EQUIPMENT_RESEND_TICKS = 5;
    private static final long SEED = 0x71e3L;

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final Map<UUID, Viewer> viewers = new HashMap<>();
    private final Map<String, Integer> resends = new HashMap<>();
    private boolean hidesAny;

    static final double MAX_HIDDEN_DISTANCE = 1_024.0;

    private record Shown(NpcPresentation presentation, NpcLookMessage message) {
        boolean matches(NpcHandle handle, NpcPresentation next) {
            return message.npc().equals(handle) && presentation.npc() == next.npc() && presentation.variant() == next.variant()
                    && presentation.nameKnown() == next.nameKnown();
        }
    }

    private record Verdict(NpcHandle handle, boolean visible, long tick) {}

    private static final class Viewer {
        private final Map<String, NpcHandle> tracked = new LinkedHashMap<>();
        private final Map<String, NpcHandle> hidden = new LinkedHashMap<>();
        private final Map<String, Shown> sent = new HashMap<>();
        private final Map<String, Verdict> verdicts = new HashMap<>();
        private final Map<String, Map<String, ItemStackSpec>> equipment = new HashMap<>();
        private boolean dirty = true;
        private final UpdatePacer pacer = new UpdatePacer();
    }

    NpcViews(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    @Override
    public String serviceName() {
        return "NPC views";
    }

    @Override
    public void npcChanged(NpcChange change) {
        rebind(change.handle(), change.now());
    }

    @Override
    public void contentReloaded(ContentSet content) {
        hidesAny = server.content().content().npcs().stream().anyMatch(npc -> npc.visibleTo() != Condition.ALWAYS);
        markAllDirty();
    }

    boolean hidesAny() {
        return hidesAny;
    }

    boolean hides(UUID player, NpcHandle handle) {
        if (!hidesAny || handle.kind() != NpcHandle.Kind.ENTITY || server.online(player).isEmpty()) {
            return false;
        }
        Viewer viewer = viewer(player);
        boolean hidden = hidden(player, viewer, handle, true);
        if (hidden) {
            viewer.hidden.put(handle.handle(), handle);
        } else {
            viewer.hidden.remove(handle.handle());
        }
        return hidden;
    }

    boolean canSee(UUID player, NpcHandle handle) {
        return visible(player, handle) || sessions.takesPart(player, handle);
    }

    void startTracking(UUID player, NpcHandle handle) {
        if (handle.kind() != NpcHandle.Kind.ENTITY) {
            return;
        }
        Viewer viewer = viewer(player);
        String key = handle.handle();
        viewer.hidden.remove(key);
        viewer.sent.remove(key);
        viewer.equipment.remove(key);
        viewer.tracked.put(key, handle);
        refresh(player, viewer, handle);
    }

    void stopTracking(UUID player, String entityUuid) {
        Viewer viewer = viewers.get(player);
        if (viewer == null) {
            return;
        }
        NpcHandle handle = viewer.tracked.remove(entityUuid);
        viewer.equipment.remove(entityUuid);
        clear(player, viewer, entityUuid);
        if (handle != null && viewer.hidden.containsKey(entityUuid)) {
            server.barks().hidden(player, handle);
        }
    }

    void nearby(UUID player, Collection<NpcHandle> handles) {
        Viewer viewer = viewer(player);
        for (NpcHandle handle : handles) {
            if (handle.kind() != NpcHandle.Kind.ENTITY || viewer.hidden.containsKey(handle.handle())
                    || handle.equals(viewer.tracked.get(handle.handle()))) {
                continue;
            }
            viewer.tracked.put(handle.handle(), handle);
            viewer.equipment.remove(handle.handle());
            if (!viewer.dirty && server.online(player).isPresent() && updateTracked(player, viewer, handle)) {
                server.platform().refreshNpcTracking(player);
            }
        }
    }

    Optional<NpcLook> look(UUID player, NpcHandle handle) {
        Viewer viewer = viewers.get(player);
        Shown sent = viewer == null ? null : viewer.sent.get(handle.handle());
        return sent == null ? Optional.empty() : Optional.of(sent.message().look());
    }

    void rebind(String entityUuid, NpcHandle handleOrNull) {
        resends.remove(entityUuid);
        viewers.forEach((player, viewer) -> {
            boolean wasTracked = viewer.tracked.remove(entityUuid) != null;
            boolean wasHidden = viewer.hidden.remove(entityUuid) != null;
            viewer.verdicts.remove(entityUuid);
            viewer.equipment.remove(entityUuid);
            if (wasTracked && handleOrNull != null) {
                viewer.tracked.put(entityUuid, handleOrNull);
                viewer.dirty = true;
            } else {
                clear(player, viewer, entityUuid);
            }
            if (wasHidden) {
                server.platform().refreshNpcTracking(player);
            }
        });
    }

    void sharedEquipmentChanged(NpcHandle handle) {
        resends.put(handle.handle(), EQUIPMENT_RESEND_TICKS);
    }

    void markDirty(UUID player) {
        Viewer viewer = viewers.get(player);
        if (viewer != null) {
            viewer.dirty = true;
        }
    }

    void markAllDirty() {
        viewers.values().forEach(viewer -> viewer.dirty = true);
    }

    void clientReady(UUID player) {
        Viewer viewer = viewer(player);
        viewer.sent.clear();
        viewer.equipment.clear();
        viewer.dirty = true;
    }

    @Override
    public void playerLeft(UUID player) {
        viewers.remove(player);
    }

    @Override
    public void stop() {
        viewers.clear();
        resends.clear();
    }

    void flush(Predicate<UUID> poll) {
        countDownResends();
        long now = server.ticks();
        for (UUID player : new ArrayList<>(viewers.keySet())) {
            Viewer viewer = viewers.get(player);
            if (viewer == null || server.online(player).isEmpty()) {
                continue;
            }
            if (poll.test(player) || viewer.dirty && viewer.pacer.take(now)) {
                viewer.dirty = false;
                update(player, viewer);
            }
        }
    }

    private void countDownResends() {
        for (Map.Entry<String, Integer> entry : new ArrayList<>(resends.entrySet())) {
            if (entry.getValue() > 1) {
                resends.put(entry.getKey(), entry.getValue() - 1);
                continue;
            }
            resends.remove(entry.getKey());
            for (Viewer viewer : viewers.values()) {
                viewer.dirty |= viewer.equipment.remove(entry.getKey()) != null;
            }
        }
    }

    private void update(UUID player, Viewer viewer) {
        viewer.verdicts.clear();
        boolean retrack = false;
        for (NpcHandle handle : new ArrayList<>(viewer.hidden.values())) {
            if (!(server.platform().distanceTo(player, handle) <= MAX_HIDDEN_DISTANCE)) {
                viewer.hidden.remove(handle.handle());
                viewer.verdicts.remove(handle.handle());
            } else if (!hidden(player, viewer, handle, false)) {
                viewer.hidden.remove(handle.handle());
                retrack = true;
            }
        }
        for (NpcHandle handle : new ArrayList<>(viewer.tracked.values())) {
            retrack |= updateTracked(player, viewer, handle);
        }
        if (retrack) {
            server.platform().refreshNpcTracking(player);
        }
    }

    private boolean updateTracked(UUID player, Viewer viewer, NpcHandle handle) {
        if (hidden(player, viewer, handle, false)) {
            viewer.hidden.put(handle.handle(), handle);
            return true;
        }
        refresh(player, viewer, handle);
        return false;
    }

    private boolean hidden(UUID player, Viewer viewer, NpcHandle handle, boolean reuse) {
        if (!hidesAny || visible(player, viewer, handle, reuse) || sessions.takesPart(player, handle)) {
            return false;
        }
        boolean showing = viewer.tracked.containsKey(handle.handle()) && !viewer.hidden.containsKey(handle.handle());
        return !(showing && server.sequences().service().isPlaying(player));
    }

    private boolean visible(UUID player, Viewer viewer, NpcHandle handle, boolean reuse) {
        long now = server.ticks();
        Verdict last = viewer.verdicts.get(handle.handle());
        if (reuse && !viewer.dirty && last != null && last.handle().equals(handle) && now - last.tick() < TalkboxServer.POLL_INTERVAL_TICKS) {
            return last.visible();
        }
        boolean visible = visible(player, handle);
        viewer.verdicts.put(handle.handle(), new Verdict(handle, visible, now));
        return visible;
    }

    private boolean visible(UUID player, NpcHandle handle) {
        Optional<NpcDefinition> npc = server.content().content().npc(handle.npc());
        if (npc.isEmpty() || npc.get().visibleTo() == Condition.ALWAYS || server.online(player).isEmpty()) {
            return true;
        }
        try {
            return npc.get().visibleTo().test(server.context(player, handle.npc(), handle, new HashMap<>(), new SplittableRandom(SEED)));
        } catch (RuntimeException e) {
            server.platform().log().debug("Talkbox could not check who sees " + handle.npc() + ": " + e);
            return true;
        }
    }

    private void refresh(UUID player, Viewer viewer, NpcHandle handle) {
        if (!server.isReady(player) || server.online(player).isEmpty()) {
            return;
        }
        Optional<NpcDefinition> npc = server.content().content().npc(handle.npc());
        if (npc.isEmpty()) {
            clear(player, viewer, handle.handle());
            return;
        }
        if (!perViewer(npc.get()) && !viewer.sent.containsKey(handle.handle()) && !viewer.equipment.containsKey(handle.handle())) {
            return;
        }
        NpcPresentation presentation;
        try {
            presentation = NpcPresentation.of(npc.get(),
                    server.context(player, handle.npc(), handle, new HashMap<>(), new SplittableRandom(SEED)));
        } catch (RuntimeException e) {
            server.platform().log().debug("Talkbox could not resolve how " + player + " sees " + handle.npc() + ": " + e);
            return;
        }
        refreshEquipment(player, viewer, handle, npc.get(), presentation);
        if (!perViewer(npc.get())) {
            clear(player, viewer, handle.handle());
            return;
        }
        Shown sent = viewer.sent.get(handle.handle());
        if (sent != null && sent.matches(handle, presentation)) {
            return;
        }
        NpcLookMessage message = new NpcLookMessage(handle, look(presentation));
        if (sent != null && message.equals(sent.message()) || server.outbound().send(player, message)) {
            viewer.sent.put(handle.handle(), new Shown(presentation, message));
        }
    }

    private void refreshEquipment(UUID player, Viewer viewer, NpcHandle handle, NpcDefinition npc, NpcPresentation presentation) {
        Map<String, ItemStackSpec> wanted = presentation.appearance().equipment();
        Map<String, ItemStackSpec> shown = viewer.equipment.get(handle.handle());
        if (wanted.equals(shown)) {
            return;
        }
        boolean varies = npc.variants().stream()
                .anyMatch(variant -> variant.appearance() != null && !variant.appearance().equipment().equals(npc.appearance().equipment()));
        if (!varies && shown == null) {
            return;
        }
        server.platform().showNpcEquipment(player, handle, wanted);
        if (varies) {
            viewer.equipment.put(handle.handle(), wanted);
        } else {
            viewer.equipment.remove(handle.handle());
        }
    }

    private void clear(UUID player, Viewer viewer, String entityUuid) {
        Shown sent = viewer.sent.remove(entityUuid);
        if (sent != null) {
            server.outbound().send(player, NpcLookMessage.clear(sent.message().npc()));
        }
    }

    private Viewer viewer(UUID player) {
        return viewers.computeIfAbsent(player, key -> new Viewer());
    }

    private static boolean perViewer(NpcDefinition npc) {
        return !npc.variants().isEmpty() || npc.unknownName() != null && npc.nameKnown() != Condition.ALWAYS;
    }

    private static NpcLook look(NpcPresentation presentation) {
        NpcDefinition.Appearance appearance = presentation.appearance();
        return new NpcLook(
                NpcPresenter.json(presentation.name(), NpcLook.MAX_TEXT_JSON_CHARS),
                presentation.title() == null ? "" : NpcPresenter.json(presentation.title(), NpcLook.MAX_TEXT_JSON_CHARS),
                Texts.clip(appearance.skin(), NetLimits.MAX_ID_CHARS),
                appearance.slimArms(),
                Texts.clip(appearance.pose(), NetLimits.MAX_ID_CHARS),
                appearance.entityType(),
                appearance.nameplateVisible(),
                appearance.showArmor(),
                appearance.model(),
                appearance.villager());
    }
}
