package com.craisinlord.talkbox.core.server.hooks;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.server.DispatchResult;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.npc.NpcDamageRule;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.server.ReloadReport;
import com.craisinlord.talkbox.core.server.ServerOptions;
import com.craisinlord.talkbox.core.server.TalkboxServer;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

public final class CoreServerHooks implements ServerHooks {
    private static final String NOT_RUNNING = "The Talkbox server is not running";
    private static final String NO_RELOAD = "Talkbox has not loaded any content yet";
    private static final String PLAYERS_ONLY = "Only players can toggle their own debug trace";
    private static final String NO_PRESET = "This wand has no NPC preset";
    private static final String STARTED_MARKER = ": started ";

    private final String modVersion;
    private final BiConsumer<UUID, String> disconnector;
    private TalkboxServer server;
    private ReloadReport lastReport;

    public CoreServerHooks(String modVersion, BiConsumer<UUID, String> disconnector) {
        this.modVersion = modVersion;
        this.disconnector = disconnector;
    }

    public Optional<TalkboxServer> server() {
        return Optional.ofNullable(server);
    }

    @Override
    public void onServerStarting(ServerPlatform platform) {
        TalkboxServer created = new TalkboxServer(platform, ServerOptions.defaults(modVersion));
        created.start();
        server = created;
    }

    @Override
    public void onServerStopping() {
        TalkboxServer current = server;
        server = null;
        if (current != null) {
            current.stop();
        }
    }

    @Override
    public void onWorldSave() {
        if (server != null) {
            server.onWorldSave();
        }
    }

    @Override
    public void onTick() {
        if (server != null) {
            server.tick();
        }
    }

    @Override
    public void onPlayerJoin(UUID player) {
        if (server != null) {
            server.onPlayerJoin(player);
        }
    }

    @Override
    public void onPlayerLeave(UUID player) {
        if (server != null) {
            server.onPlayerLeave(player);
        }
    }

    @Override
    public void onPayload(UUID player, byte[] frame) {
        if (server == null) {
            return;
        }
        DispatchResult result = server.onPayload(player, frame);
        if (result.status().shouldDisconnect()) {
            disconnector.accept(player, result.detail());
        }
    }

    @Override
    public boolean onInteract(UUID player, NpcHandle npc) {
        return server != null && server.onInteract(player, npc);
    }

    @Override
    public void onNearbyNpcs(UUID player, Collection<NpcHandle> npcs) {
        if (server != null) {
            server.onNearbyNpcs(player, npcs);
        }
    }

    @Override
    public void onQuestEvent(UUID player, QuestEvent event) {
        if (server != null) {
            server.postQuestEvent(player, event);
        }
    }

    @Override
    public void onContentReload(Map<String, Map<TbId, String>> jsonByCategory) {
        if (server != null) {
            lastReport = server.onContentReload(jsonByCategory);
        }
    }

    @Override
    public void onEntityBindingChanged(String entityHandle, TbId npcOrNull) {
        if (server != null) {
            server.onEntityBindingChanged(entityHandle, npcOrNull);
        }
    }

    @Override
    public Optional<TbId> blockBinding(String blockHandle) {
        return server == null ? Optional.empty() : server.blockBinding(blockHandle);
    }

    @Override
    public Map<BlockLocation, TbId> blockBindingsNear(TbId dimension, double x, double y, double z, double radius) {
        return server == null ? Map.of() : server.blockBindingsNear(dimension, x, y, z, radius);
    }

    @Override
    public Collection<TbId> knownIds(String category) {
        return server == null ? List.of() : server.knownIds(category);
    }

    @Override
    public List<String> questActions() {
        return server == null ? List.of() : server.commands().questActions();
    }

    @Override
    public CommandFeedback reload(CommandActor actor) {
        ReloadReport report = lastReport;
        if (server == null) {
            return CommandFeedback.error(NOT_RUNNING);
        }
        if (report == null) {
            return CommandFeedback.error(NO_RELOAD);
        }
        return new CommandFeedback(report.success() && report.errors() == 0, report.lines(false));
    }

    @Override
    public CommandFeedback lint(CommandActor actor) {
        return run(() -> server.commands().lint());
    }

    @Override
    public CommandFeedback start(CommandActor actor, List<UUID> targets, TbId dialogue, String nodeOrNull) {
        CommandFeedback feedback = run(() -> server.commands().start(targets, dialogue, nodeOrNull));
        boolean started = feedback.success() && !feedback.lines().isEmpty()
                && feedback.lines().stream().allMatch(line -> line.contains(STARTED_MARKER));
        return new CommandFeedback(started, feedback.lines());
    }

    @Override
    public CommandFeedback test(UUID player, TbId npc, String nodeOrNull) {
        CommandFeedback feedback = run(() -> server.commands().test(player, npc, nodeOrNull));
        boolean started = feedback.success() && !feedback.lines().isEmpty() && feedback.lines().get(0).contains(STARTED_MARKER);
        return new CommandFeedback(started, feedback.lines());
    }

    @Override
    public CommandFeedback edit(UUID player, TbId dialogueOrNull, String nodeOrNull) {
        CommandFeedback feedback = run(() -> dialogueOrNull == null ? server.editCurrent(player) : server.editNode(player, dialogueOrNull, nodeOrNull));
        return feedback.success() && !feedback.lines().isEmpty() ? new CommandFeedback(false, feedback.lines()) : feedback;
    }

    @Override
    public CommandFeedback editorPage(UUID player) {
        CommandFeedback feedback = run(() -> server.openEditorPage(player));
        return feedback.success() && !feedback.lines().isEmpty() ? new CommandFeedback(false, feedback.lines()) : feedback;
    }

    @Override
    public CommandFeedback memory(CommandActor actor, UUID player, TbId npcOrNull, boolean reset) {
        return run(() -> server.commands().memory(player, npcOrNull, reset));
    }

    @Override
    public CommandFeedback quest(CommandActor actor, UUID player, TbId quest, String action) {
        return run(() -> server.commands().quest(player, quest, action));
    }

    @Override
    public CommandFeedback debug(CommandActor actor, Boolean enabledOrNull) {
        if (!actor.isPlayer()) {
            return CommandFeedback.error(PLAYERS_ONLY);
        }
        return run(() -> {
            UUID player = actor.playerOrNull();
            boolean enable = enabledOrNull == null ? !server.isDebugging(player) : enabledOrNull;
            return server.commands().debug(player, enable);
        });
    }

    @Override
    public CommandFeedback preview(CommandActor actor, String markup) {
        return run(() -> server.commands().preview(markup));
    }

    @Override
    public boolean openNpcPicker(UUID player, WandTarget target, String label, TbId currentOrNull) {
        return server != null && server.openNpcPicker(player, target, label, currentOrNull);
    }

    @Override
    public CommandFeedback wandBlock(CommandActor actor, String blockHandle, TbId npcOrNull, boolean inspect) {
        return run(() -> {
            Optional<TbId> current = server.blockBinding(blockHandle);
            if (inspect) {
                List<String> lines = new ArrayList<>();
                lines.add("Block: " + blockHandle);
                lines.add("Bound NPC: " + current.map(TbId::toString).orElse("none"));
                lines.add("Wand preset: " + (npcOrNull == null ? "none" : npcOrNull.toString()));
                return lines;
            }
            if (npcOrNull == null) {
                return List.of(NO_PRESET);
            }
            NpcHandle handle = NpcHandle.block(npcOrNull, blockHandle);
            if (current.isPresent() && current.get().equals(npcOrNull)) {
                return server.commands().unbindBlock(handle);
            }
            return server.commands().bindBlock(handle, npcOrNull);
        });
    }

    @Override
    public void onNpcEmote(NpcHandle npc, String emote, int ticks) {
        if (server != null) {
            server.showEmote(npc, emote, ticks);
        }
    }

    @Override
    public void onNpcGesture(NpcHandle npc, String gesture, int ticks) {
        if (server != null) {
            server.showGesture(npc, gesture, ticks);
        }
    }

    @Override
    public List<String> gestureSuggestions() {
        return server == null ? List.of() : server.commands().gestureSuggestions();
    }

    @Override
    public List<String> emoteSuggestions() {
        return server == null ? List.of() : server.commands().emoteSuggestions();
    }

    @Override
    public CommandFeedback playGesture(NpcHandle npc, String text) {
        return run(() -> server.commands().playGesture(npc, text));
    }

    @Override
    public CommandFeedback playEmote(NpcHandle npc, String text) {
        return run(() -> server.commands().playEmote(npc, text));
    }

    @Override
    public AutoBinds autoBinds() {
        return server == null ? AutoBinds.EMPTY : server.autoBinds();
    }

    @Override
    public void onToast(UUID player, String titleKeyOrText, String subtitleKeyOrText, TbId icon) {
        if (server != null) {
            server.showToast(player, titleKeyOrText, subtitleKeyOrText, icon);
        }
    }

    @Override
    public NpcDamageRule damageRule(TbId npc) {
        return server == null ? NpcDamageRule.NONE : server.damageRule(npc);
    }

    @Override
    public void onNpcDied(NpcDeath death) {
        if (server != null) {
            server.onNpcDied(death);
        }
    }

    @Override
    public boolean keepsEquipment(TbId npc, String entityUuid, boolean deliberate) {
        return server != null && server.keepsEquipment(npc, entityUuid, deliberate);
    }

    @Override
    public Collection<TbId> respawnSuggestions() {
        return server == null ? List.of() : server.commands().respawnSuggestions();
    }

    @Override
    public CommandFeedback respawn(CommandActor actor, String action, TbId npcOrNull) {
        return run(() -> server.commands().respawns(action, npcOrNull));
    }

    @Override
    public void onNpcHurt(UUID player, NpcHandle npc) {
        if (server != null) {
            server.onNpcHurt(player, npc);
        }
    }

    @Override
    public void onNpcEscaped(NpcHandle npc, UUID playerOrNull) {
        if (server != null && npc != null) {
            server.onNpcEscaped(npc, playerOrNull);
        }
    }

    @Override
    public void onTickPaused() {
        if (server != null) {
            server.tickPaused();
        }
    }

    @Override
    public boolean hidesNpcs() {
        return server != null && server.hidesNpcs();
    }

    @Override
    public boolean watchesInventory(UUID player) {
        return server != null && server.watchesInventory(player);
    }

    @Override
    public boolean hidesNpc(UUID player, NpcHandle npc) {
        return server != null && server.hidesNpc(player, npc);
    }

    @Override
    public void onNpcTracked(UUID player, NpcHandle npc) {
        if (server != null) {
            server.onNpcTracked(player, npc);
        }
    }

    @Override
    public void onNpcUntracked(UUID player, String entityUuid) {
        if (server != null) {
            server.onNpcUntracked(player, entityUuid);
        }
    }

    @Override
    public void onNpcRemoved(String entityUuid) {
        if (server != null) {
            server.onNpcRemoved(entityUuid);
        }
    }

    @Override
    public List<String> behaviorActions() {
        return server == null ? ServerHooks.super.behaviorActions() : server.commands().behaviorActions();
    }

    @Override
    public CommandFeedback behavior(CommandActor actor, NpcHandle entity, String action, String argsOrNull) {
        return run(() -> server.commands().behavior(entity, action, actor.playerOrNull()));
    }

    @Override
    public void onItemDropped(UUID player, TbId item, Set<TbId> tags) {
        if (server != null) {
            server.onItemDropped(player, item, tags);
        }
    }

    @Override
    public boolean onStoryEvent(UUID player, NpcHandle npcOrNull, TbId event) {
        if (server == null) {
            return false;
        }
        boolean sequence = server.postSequenceEvent(player, event);
        boolean bark = server.postBarkEvent(player, npcOrNull, event);
        return sequence || bark;
    }

    @Override
    public List<String> sequenceSuggestions() {
        return server == null ? List.of() : server.commands().sequenceSuggestions();
    }

    @Override
    public CommandFeedback sequence(CommandActor actor, UUID player, TbId sequence) {
        return run(() -> server.commands().sequence(player, sequence));
    }

    @Override
    public CommandFeedback bark(CommandActor actor, UUID player, NpcHandle npcOrNull, TbId event) {
        return run(() -> server.commands().bark(player, npcOrNull, event));
    }

    @Override
    public CommandFeedback event(CommandActor actor, UUID player, TbId event) {
        return run(() -> server.commands().eventCommand(player, event));
    }

    @Override
    public CommandFeedback resume(CommandActor actor, UUID player, String action, TbId idOrNull) {
        return run(() -> server.commands().resumePoints(player, action, idOrNull));
    }

    @Override
    public CommandFeedback resetTrades(CommandActor actor, UUID player, boolean global) {
        return run(() -> server.commands().resetTrades(player, global));
    }

    @Override
    public ItemUseResult onItemUse(UUID player, ItemUse use) {
        return server == null ? ItemUseResult.PASS : server.onItemUse(player, use);
    }

    @Override
    public void onPlayerDied(UUID player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {
        if (server != null) {
            server.onPlayerDied(player, damageType, damageTags, killerType, killerTags);
        }
    }

    @Override
    public void onPlayerDamaged(UUID player) {
        if (server != null) {
            server.onPlayerDamaged(player);
        }
    }

    @Override
    public void onPlayerRespawned(UUID player) {
        if (server != null) {
            server.onPlayerRespawned(player);
        }
    }

    @Override
    public void onPlayerSleep(UUID player, boolean started, boolean morning) {
        if (server != null) {
            server.onPlayerSleep(player, started, morning);
        }
    }

    @Override
    public List<String> triggerSetSuggestions() {
        return server == null ? List.of() : server.commands().triggerSetSuggestions();
    }

    @Override
    public CommandFeedback triggers(CommandActor actor, UUID playerOrNull, String action, TbId setOrNull, String idOrNull, boolean force) {
        return run(() -> server.commands().triggers(action, playerOrNull, setOrNull, idOrNull, force));
    }

    @Override
    public CommandFeedback regions(CommandActor actor, UUID playerOrNull) {
        return run(() -> server.commands().regions(playerOrNull));
    }

    @Override
    public List<String> battleSuggestions() {
        return server == null ? List.of() : server.commands().battleSuggestions();
    }

    @Override
    public CommandFeedback battle(CommandActor actor, String action, UUID playerOrNull, TbId battleOrNull) {
        return run(() -> server.commands().battle(action, playerOrNull, battleOrNull));
    }

    @Override
    public List<String> factionSuggestions() {
        return server == null ? List.of() : server.commands().factionSuggestions();
    }

    @Override
    public CommandFeedback relationship(CommandActor actor, UUID player, TbId npcOrNull, String actionOrNull, Double amountOrNull) {
        return run(() -> server.commands().relationship(player, npcOrNull, actionOrNull, amountOrNull));
    }

    @Override
    public CommandFeedback reputation(CommandActor actor, UUID player, TbId factionOrNull, String actionOrNull, Double amountOrNull) {
        return run(() -> server.commands().reputation(player, factionOrNull, actionOrNull, amountOrNull));
    }

    @Override
    public List<String> exportScopeSuggestions() {
        return server == null ? List.of() : server.commands().exportScopeSuggestions();
    }

    @Override
    public CommandFeedback devWatch(CommandActor actor, Boolean enabledOrNull) {
        return run(() -> server.commands().devWatch(enabledOrNull));
    }

    @Override
    public CommandFeedback exportScript(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return run(() -> server.commands().exportScript(scopeOrNull, formatOrNull));
    }

    @Override
    public CommandFeedback exportGraph(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return run(() -> server.commands().exportGraph(scopeOrNull, formatOrNull));
    }

    @Override
    public CommandFeedback exportLang(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return run(() -> server.commands().exportLang(scopeOrNull, formatOrNull));
    }

    @Override
    public CommandFeedback exportStats(CommandActor actor, String scopeOrNull) {
        return run(() -> server.commands().exportStats(scopeOrNull));
    }

    @Override
    public CommandFeedback stats(CommandActor actor, String scopeOrNull) {
        return run(() -> server.commands().stats(scopeOrNull));
    }

    private CommandFeedback run(Supplier<List<String>> call) {
        if (server == null) {
            return CommandFeedback.error(NOT_RUNNING);
        }
        try {
            return new CommandFeedback(true, call.get());
        } catch (RuntimeException e) {
            return CommandFeedback.error(e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }
}
