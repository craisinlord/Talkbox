package com.craisinlord.talkbox.core.server.hooks;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.npc.NpcDamageRule;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.core.wand.WandTarget;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public interface ServerHooks {
    void onServerStarting(ServerPlatform platform);

    void onServerStopping();

    void onWorldSave();

    void onTick();

    void onPlayerJoin(UUID player);

    void onPlayerLeave(UUID player);

    void onPayload(UUID player, byte[] frame);

    boolean onInteract(UUID player, NpcHandle npc);

    void onNearbyNpcs(UUID player, Collection<NpcHandle> npcs);

    void onQuestEvent(UUID player, QuestEvent event);

    void onContentReload(Map<String, Map<TbId, String>> jsonByCategory);

    void onEntityBindingChanged(String entityHandle, TbId npcOrNull);

    Optional<TbId> blockBinding(String blockHandle);

    Map<BlockLocation, TbId> blockBindingsNear(TbId dimension, double x, double y, double z, double radius);

    Collection<TbId> knownIds(String category);

    List<String> questActions();

    CommandFeedback reload(CommandActor actor);

    CommandFeedback lint(CommandActor actor);

    CommandFeedback start(CommandActor actor, List<UUID> targets, TbId dialogue, String nodeOrNull);

    CommandFeedback test(UUID player, TbId npc, String nodeOrNull);

    default CommandFeedback edit(UUID player, TbId dialogueOrNull, String nodeOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback editorPage(UUID player) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    CommandFeedback memory(CommandActor actor, UUID player, TbId npcOrNull, boolean reset);

    CommandFeedback quest(CommandActor actor, UUID player, TbId quest, String action);

    CommandFeedback debug(CommandActor actor, Boolean enabledOrNull);

    CommandFeedback preview(CommandActor actor, String markup);

    default boolean openNpcPicker(UUID player, WandTarget target, String label, TbId currentOrNull) {
        return false;
    }

    CommandFeedback wandBlock(CommandActor actor, String blockHandle, TbId npcOrNull, boolean inspect);

    default void onNpcHurt(UUID player, NpcHandle npc) {}

    default void onNpcEscaped(NpcHandle npc, UUID playerOrNull) {}

    default NpcDamageRule damageRule(TbId npc) {
        return NpcDamageRule.NONE;
    }

    default void onNpcEmote(NpcHandle npc, String emote, int ticks) {}

    default void onNpcGesture(NpcHandle npc, String gesture, int ticks) {}

    default List<String> gestureSuggestions() {
        return List.of();
    }

    default List<String> emoteSuggestions() {
        return List.of();
    }

    default CommandFeedback playGesture(NpcHandle npc, String text) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback playEmote(NpcHandle npc, String text) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default AutoBinds autoBinds() {
        return AutoBinds.EMPTY;
    }

    default void onToast(UUID player, String titleKeyOrText, String subtitleKeyOrText, TbId icon) {}

    default void onNpcRemoved(String entityUuid) {}

    default void onNpcDied(NpcDeath death) {
        onNpcRemoved(death.npc().handle());
    }

    default boolean keepsEquipment(TbId npc, String entityUuid, boolean deliberate) {
        return false;
    }

    default Collection<TbId> respawnSuggestions() {
        return List.of();
    }

    default CommandFeedback respawn(CommandActor actor, String action, TbId npcOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default void onTickPaused() {}

    default boolean hidesNpcs() {
        return false;
    }

    default boolean watchesInventory(UUID player) {
        return true;
    }

    default boolean hidesNpc(UUID player, NpcHandle npc) {
        return false;
    }

    default void onNpcTracked(UUID player, NpcHandle npc) {}

    default void onNpcUntracked(UUID player, String entityUuid) {}

    default List<String> behaviorActions() {
        return List.of("status", "stop", "home", "sethome");
    }

    default CommandFeedback behavior(CommandActor actor, NpcHandle entity, String action, String argsOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default void onItemDropped(UUID player, TbId item, Set<TbId> tags) {}

    default boolean onStoryEvent(UUID player, NpcHandle npcOrNull, TbId event) {
        return false;
    }

    default List<String> sequenceSuggestions() {
        return List.of();
    }

    default CommandFeedback sequence(CommandActor actor, UUID player, TbId sequence) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback bark(CommandActor actor, UUID player, NpcHandle npcOrNull, TbId event) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback event(CommandActor actor, UUID player, TbId event) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback resume(CommandActor actor, UUID player, String action, TbId idOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback resetTrades(CommandActor actor, UUID player, boolean global) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default ItemUseResult onItemUse(UUID player, ItemUse use) {
        return ItemUseResult.PASS;
    }

    default void onPlayerDied(UUID player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {}

    default void onPlayerDamaged(UUID player) {}

    default void onPlayerRespawned(UUID player) {}

    default void onPlayerSleep(UUID player, boolean started, boolean morning) {}

    default List<String> triggerSetSuggestions() {
        return List.of();
    }

    default CommandFeedback triggers(CommandActor actor, UUID playerOrNull, String action, TbId setOrNull, String idOrNull, boolean force) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback regions(CommandActor actor, UUID playerOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default List<String> battleSuggestions() {
        return List.of();
    }

    default CommandFeedback battle(CommandActor actor, String action, UUID playerOrNull, TbId battleOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default List<String> factionSuggestions() {
        return List.of();
    }

    default CommandFeedback relationship(CommandActor actor, UUID player, TbId npcOrNull, String actionOrNull, Double amountOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback reputation(CommandActor actor, UUID player, TbId factionOrNull, String actionOrNull, Double amountOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default List<String> exportScopeSuggestions() {
        return List.of();
    }

    default CommandFeedback devWatch(CommandActor actor, Boolean enabledOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback exportScript(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback exportGraph(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback exportLang(CommandActor actor, String scopeOrNull, String formatOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback exportStats(CommandActor actor, String scopeOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }

    default CommandFeedback stats(CommandActor actor, String scopeOrNull) {
        return CommandFeedback.error(LoggingServerHooks.NOT_INSTALLED);
    }
}
