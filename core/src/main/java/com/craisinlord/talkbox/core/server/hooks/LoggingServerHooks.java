package com.craisinlord.talkbox.core.server.hooks;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

public class LoggingServerHooks implements ServerHooks {
    public static final String NOT_INSTALLED ="The Talkbox server runtime is not installed yet";

    private final TbLog log;

    public LoggingServerHooks(TbLog log) {
        this.log = log;
    }

    protected TbLog log() {
        return log;
    }

    @Override
    public void onServerStarting(ServerPlatform platform) {
        log.info("Server starting; world data root " + platform.worldDataRoot());
    }

    @Override
    public void onServerStopping() {
        log.info("Server stopping");
    }

    @Override
    public void onWorldSave() {
        log.debug("World save");
    }

    @Override
    public void onTick() {
    }

    @Override
    public void onPlayerJoin(UUID player) {
        log.debug("Player joined " + player);
    }

    @Override
    public void onPlayerLeave(UUID player) {
        log.debug("Player left " + player);
    }

    @Override
    public void onPayload(UUID player, byte[] frame) {
        log.debug("Dropped " + frame.length + " byte frame from " + player);
    }

    @Override
    public boolean onInteract(UUID player, NpcHandle npc) {
        log.info("Interaction from " + player + " with " + npc.kind() + " " + npc.npc() + " (" + npc.handle() + ")");
        return false;
    }

    @Override
    public void onNearbyNpcs(UUID player, Collection<NpcHandle> npcs) {
    }

    @Override
    public void onQuestEvent(UUID player, QuestEvent event) {
    }

    @Override
    public void onContentReload(Map<String, Map<TbId, String>> jsonByCategory) {
        StringBuilder summary = new StringBuilder("Content reload:");
        jsonByCategory.forEach((category, files) -> summary.append(' ').append(category).append('=').append(files.size()));
        log.info(summary.toString());
    }

    @Override
    public void onEntityBindingChanged(String entityHandle, TbId npcOrNull) {
        log.debug("Entity " + entityHandle + " bound to " + npcOrNull);
    }

    @Override
    public Optional<TbId> blockBinding(String blockHandle) {
        return Optional.empty();
    }

    @Override
    public Map<BlockLocation, TbId> blockBindingsNear(TbId dimension, double x, double y, double z, double radius) {
        return Map.of();
    }

    @Override
    public Collection<TbId> knownIds(String category) {
        return Set.of();
    }

    @Override
    public List<String> questActions() {
        return List.of();
    }

    @Override
    public CommandFeedback reload(CommandActor actor) {
        return CommandFeedback.ok("Talkbox content collected from the current datapacks");
    }

    @Override
    public CommandFeedback lint(CommandActor actor) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback start(CommandActor actor, List<UUID> targets, TbId dialogue, String nodeOrNull) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback test(UUID player, TbId npc, String nodeOrNull) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback memory(CommandActor actor, UUID player, TbId npcOrNull, boolean reset) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback quest(CommandActor actor, UUID player, TbId quest, String action) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback debug(CommandActor actor, Boolean enabledOrNull) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback preview(CommandActor actor, String markup) {
        return CommandFeedback.error(NOT_INSTALLED);
    }

    @Override
    public CommandFeedback wandBlock(CommandActor actor, String blockHandle, TbId npcOrNull, boolean inspect) {
        return CommandFeedback.error(NOT_INSTALLED, "Block " + blockHandle + " cannot be bound yet");
    }
}
