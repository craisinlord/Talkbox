package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.bark.net.BarkClear;
import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.bark.server.BarkDispatch;
import com.craisinlord.talkbox.core.bark.server.BarkEnvironment;
import com.craisinlord.talkbox.core.bark.server.BarkLibrary;
import com.craisinlord.talkbox.core.bark.server.BarkMemory;
import com.craisinlord.talkbox.core.bark.server.BarkOptions;
import com.craisinlord.talkbox.core.bark.server.BarkService;
import com.craisinlord.talkbox.core.bark.server.HeldItem;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.integration.TalkboxEvents;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.message.BarkClearMessage;
import com.craisinlord.talkbox.core.net.message.BarkShowMessage;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.quest.engine.QuestChange;
import com.craisinlord.talkbox.core.runtime.effect.EndReason;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

final class BarkBridge implements BarkEnvironment, ServerService {
    private static final long SEED_SALT = 0x5DEECE66DL;

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private final SplittableRandom random;
    private final BarkService service;

    BarkBridge(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
        this.random = new SplittableRandom(server.options().clockMillis().getAsLong() ^ SEED_SALT);
        this.service = new BarkService(this, BarkOptions.DEFAULT, random);
    }

    @Override
    public String serviceName() {
        return "barks";
    }

    @Override
    public void npcChanged(NpcChange change) {
        Optional<BarkDispatch> cleared = service.forget(change.handle());
        if (change.rebinds()) {
            cleared.ifPresent(this::deliver);
        }
    }

    BarkService service() {
        return service;
    }

    @Override
    public void contentReloaded(ContentSet content) {
        service.reload(BarkLibrary.of(content));
    }

    @Override
    public void stop() {
        service.clear();
    }

    void nearby(UUID player, Collection<NpcHandle> handles) {
        Map<NpcHandle, Double> distances = new LinkedHashMap<>();
        for (NpcHandle handle : handles) {
            distances.put(handle, server.platform().distanceTo(player, handle));
        }
        HeldItem held;
        try {
            held = server.platform().heldItem(player).orElse(null);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not read the held item of " + player, e);
            held = null;
        }
        deliver(service.onNearby(player, distances, held));
    }

    boolean fire(BarkTrigger trigger) {
        try {
            Optional<BarkDispatch> dispatch = service.fire(trigger);
            dispatch.ifPresent(this::deliver);
            return dispatch.isPresent();
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox bark trigger " + trigger.type() + " failed for " + trigger.player(), e);
            return false;
        }
    }

    void questChanged(UUID player, QuestChange change) {
        Set<TbId> involved = new HashSet<>();
        server.content().quests().quest(change.quest()).ifPresent(quest -> {
            if (quest.giver() != null) {
                involved.add(quest.giver());
            }
            if (quest.turnIn() != null) {
                involved.add(quest.turnIn());
            }
        });
        BarkTrigger.QuestChanged.of(player, change, involved).ifPresent(this::fire);
    }

    void conversationStarted(UUID player, NpcHandle handle) {
        if (handle != null) {
            service.onConversationStarted(player, handle).ifPresent(this::deliver);
        }
    }

    void hidden(UUID player, NpcHandle handle) {
        service.dismiss(player, handle).ifPresent(this::deliver);
    }

    void conversationEnded(UUID player, NpcHandle handle, TbId dialogue, EndReason reason) {
        if (handle != null) {
            fire(BarkTrigger.DialogueEnded.of(handle, player, dialogue, reason));
        }
    }

    List<String> command(UUID player, TbId event, boolean shown) {
        String name = player == null ? "nobody" : server.playerName(player);
        return List.of(shown ? "Bark event " + event + " played for " + name : "No bark matched event " + event + " for " + name);
    }

    @Override
    public void playerLeft(UUID player) {
        service.onPlayerLeave(player);
    }

    private void deliver(List<BarkDispatch> dispatches) {
        dispatches.forEach(this::deliver);
    }

    private void deliver(BarkDispatch dispatch) {
        for (UUID recipient : dispatch.recipients()) {
            if (dispatch.payload() instanceof BarkShow show) {
                server.outbound().send(recipient, new BarkShowMessage(show));
            } else if (dispatch.payload() instanceof BarkClear clear) {
                server.outbound().send(recipient, new BarkClearMessage(clear));
            }
        }
        dispatch.shown().filter(shown -> !dispatch.recipients().isEmpty()).ifPresent(shown -> server.react("bark listener",
                () -> TalkboxEvents.GLOBAL.barkShown(shown.player(), shown.npc(), shown.set(), shown.bark(), dispatch.recipients())));
    }

    @Override
    public void turn(Runnable body) {
        server.reactions().looseTurn(body);
    }

    @Override
    public long gameTime() {
        return server.platform().gameTime();
    }

    @Override
    public ActionContext context(UUID player, NpcHandle npc) {
        return server.context(player, npc == null ? null : npc.npc(), npc, new HashMap<>(), new SplittableRandom(random.nextLong()));
    }

    @Override
    public BarkMemory memory(UUID player) {
        return server.requireOnline(player).state().sections().get(BarkMemory.SECTION);
    }

    @Override
    public void memoryChanged(UUID player) {
        server.online(player).ifPresent(online -> online.state().markDirty());
    }

    @Override
    public boolean inConversation(UUID player, NpcHandle npc) {
        if (npc == null) {
            return false;
        }
        return sessions.manager().session(player)
                .flatMap(session -> sessions.link(session.id()))
                .map(SessionLink::handle)
                .filter(handle -> OnlinePlayer.key(handle).equals(OnlinePlayer.key(npc)))
                .isPresent();
    }

    @Override
    public boolean canSee(UUID player, NpcHandle npc) {
        return npc == null || server.npcViews().canSee(player, npc);
    }

    @Override
    public boolean canReceive(UUID player) {
        return server.isReady(player) && server.online(player).isPresent();
    }

    @Override
    public Localized npcName(UUID player, NpcHandle npc) {
        Optional<NpcDefinition> definition = npc == null ? Optional.empty() : server.content().content().npc(npc.npc());
        if (definition.isEmpty() || server.online(player).isEmpty()) {
            return null;
        }
        return NpcPresentation.of(definition.get(), context(player, npc)).localizedName();
    }

    @Override
    public void log(String message, Throwable error) {
        server.platform().log().error(message, error);
    }
}
