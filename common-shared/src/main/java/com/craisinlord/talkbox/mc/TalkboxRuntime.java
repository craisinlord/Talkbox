package com.craisinlord.talkbox.mc;

import com.craisinlord.talkbox.Talkbox;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.npc.AutoBinds;
import com.craisinlord.talkbox.core.npc.NpcDamageRule;
import com.craisinlord.talkbox.core.quest.objective.QuestEvent;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.npc.InteractGuard;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.craisinlord.talkbox.core.respawn.NpcDeath;
import com.craisinlord.talkbox.core.trigger.server.ItemUse;
import com.craisinlord.talkbox.core.trigger.server.ItemUseResult;
import com.craisinlord.talkbox.mc.binding.AutoBinder;
import com.craisinlord.talkbox.mc.binding.NpcBindings;
import com.craisinlord.talkbox.mc.entity.NpcDeaths;
import com.craisinlord.talkbox.mc.entity.PlayerDeaths;
import com.craisinlord.talkbox.core.server.hooks.LoggingServerHooks;
import com.craisinlord.talkbox.core.server.hooks.ServerHooks;
import com.craisinlord.talkbox.mc.server.McServerPlatform;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import java.util.LinkedHashSet;
import java.util.List;

public final class TalkboxRuntime {
    private final LoaderPlatform loader;
    private final TbLog log;
    private final PackConfig config;
    private final NpcBindings bindings;
    private final AutoBinder autoBinder = new AutoBinder(this);
    private final NpcDeaths deaths = new NpcDeaths(this);
    private final PlayerDeaths playerDeaths = new PlayerDeaths();
    private final Set<String> removed = new LinkedHashSet<>();
    private final InteractGuard interactGuard = new InteractGuard();
    private volatile ServerHooks hooks;
    private volatile McServerPlatform platform;
    private Map<String, Map<TbId, String>> latestContent;
    private boolean contentDelivered;

    public TalkboxRuntime(LoaderPlatform loader, TbLog log, PackConfig config) {
        this.loader = Objects.requireNonNull(loader, "loader");
        this.log = Objects.requireNonNull(log, "log");
        this.config = Objects.requireNonNull(config, "config");
        this.bindings = new NpcBindings(loader.bindingStore());
        this.hooks = new LoggingServerHooks(log);
    }

    public LoaderPlatform loader() {
        return loader;
    }

    public TbLog log() {
        return log;
    }

    public PackConfig config() {
        return config;
    }

    public NpcBindings bindings() {
        return bindings;
    }

    public InteractGuard interactGuard() {
        return interactGuard;
    }

    public ServerHooks hooks() {
        return hooks;
    }

    public void installHooks(ServerHooks replacement) {
        Objects.requireNonNull(replacement, "replacement");
        if (platform != null) {
            log.warn("Server hooks replaced while a server is running; " + replacement.getClass().getName() + " will not see onServerStarting");
        }
        hooks = replacement;
    }

    public Optional<McServerPlatform> platform() {
        return Optional.ofNullable(platform);
    }

    public Optional<MinecraftServer> server() {
        McServerPlatform current = platform;
        return current == null ? Optional.empty() : Optional.of(current.server());
    }

    public void serverStarting(MinecraftServer server) {
        Talkbox.freeze();
        McServerPlatform created = new McServerPlatform(server, this);
        platform = created;
        safely("onServerStarting", hooks -> hooks.onServerStarting(created));
        deliverContent();
    }

    public void serverStopping(MinecraftServer server) {
        if (platform == null) {
            return;
        }
        playerDeaths.tick();
        safely("onServerStopping", ServerHooks::onServerStopping);
    }

    public void serverStopped(MinecraftServer server) {
        McServerPlatform current = platform;
        if (current != null) {
            current.talkTracker().clear();
            current.mobControl().clear();
            current.watcher().clear();
            current.stage().clear();
        }
        deaths.clear();
        playerDeaths.clear();
        removed.clear();
        interactGuard.clear();
        platform = null;
        contentDelivered = false;
    }

    public void worldSave() {
        if (platform != null) {
            safely("onWorldSave", ServerHooks::onWorldSave);
        }
    }

    public void tick(MinecraftServer server) {
        McServerPlatform current = platform;
        if (current == null) {
            return;
        }
        deaths.tick();
        playerDeaths.tick();
        dropRemoved(current);
        safely("onTick", ServerHooks::onTick);
        try {
            autoBinder.tick(server);
        } catch (RuntimeException e) {
            log.error("Talkbox auto_bind failed", e);
        }
        current.talkTracker().tick(server);
        try {
            current.mobControl().tick(server);
        } catch (RuntimeException e) {
            log.error("Talkbox mob control failed", e);
        }
        try {
            current.stage().tick();
        } catch (RuntimeException e) {
            log.error("Talkbox sequence stage failed", e);
        }
        try {
            current.watcher().tick(current.players());
        } catch (RuntimeException e) {
            log.error("Talkbox player watcher failed", e);
        }
    }

    private void dropRemoved(McServerPlatform current) {
        if (removed.isEmpty()) {
            return;
        }
        List<String> gone = List.copyOf(removed);
        removed.clear();
        for (String entity : gone) {
            if (current.findEntity(entity).isEmpty()) {
                npcRemoved(entity);
            }
        }
    }

    public void entityRemoved(LivingEntity entity) {
        McServerPlatform current = platform;
        if (current != null && !(entity instanceof Player) && !entity.level().isClientSide() && current.server().isSameThread()
                && bindings.get(entity).isPresent()) {
            removed.add(entity.getStringUUID());
        }
    }

    public void tickPaused(MinecraftServer server) {
        McServerPlatform current = platform;
        if (current == null || current.server() != server) {
            return;
        }
        safely("onTickPaused", ServerHooks::onTickPaused);
        try {
            current.watcher().tickPaused(current.players());
        } catch (RuntimeException e) {
            log.error("Talkbox player watcher failed", e);
        }
    }

    public boolean hidesNpc(ServerPlayer player, LivingEntity entity) {
        McServerPlatform current = platform;
        if (current == null || !hooks.hidesNpcs() || entity instanceof Player || !current.server().isSameThread()
                || entity.hasIndirectPassenger(player)
                || player.hasIndirectPassenger(entity) || player.getCamera() == entity) {
            return false;
        }
        Optional<NpcHandle> handle = bindings.handle(entity);
        if (handle.isEmpty()) {
            return false;
        }
        UUID id = player.getUUID();
        boolean[] hidden = {false};
        safely("hidesNpc", hooks -> hidden[0] = hooks.hidesNpc(id, handle.get()));
        return hidden[0];
    }

    public NpcDamageRule damageRule(LivingEntity entity) {
        McServerPlatform current = platform;
        if (current == null || !current.server().isSameThread()) {
            return NpcDamageRule.NONE;
        }
        Optional<TbId> npc = bindings.get(entity);
        if (npc.isEmpty()) {
            return NpcDamageRule.NONE;
        }
        NpcDamageRule[] rule = {NpcDamageRule.NONE};
        safely("damageRule", hooks -> rule[0] = hooks.damageRule(npc.get()));
        return rule[0];
    }

    public void entityTracked(ServerPlayer player, Entity entity) {
        McServerPlatform current = platform;
        if (current == null || entity instanceof Player || !current.server().isSameThread()) {
            return;
        }
        UUID id = player.getUUID();
        bindings.handle(entity).ifPresent(handle -> safely("onNpcTracked", hooks -> hooks.onNpcTracked(id, handle)));
    }

    public void entityUntracked(ServerPlayer player, Entity entity) {
        McServerPlatform current = platform;
        if (current == null || entity instanceof Player || !(entity instanceof LivingEntity) || !current.server().isSameThread()) {
            return;
        }
        UUID id = player.getUUID();
        safely("onNpcUntracked", hooks -> hooks.onNpcUntracked(id, entity.getStringUUID()));
    }

    private boolean elsewhere(Runnable call) {
        McServerPlatform current = platform;
        if (current == null) {
            return true;
        }
        if (current.server().isSameThread()) {
            return false;
        }
        current.runOnServerThread(call);
        return true;
    }

    public void questEvent(ServerPlayer player, QuestEvent event) {
        if (!elsewhere(() -> questEvent(player, event))) {
            UUID id = player.getUUID();
            safely("onQuestEvent", hooks -> hooks.onQuestEvent(id, event));
        }
    }

    public void npcRemoved(String entityUuid) {
        if (entityUuid != null && !elsewhere(() -> npcRemoved(entityUuid))) {
            McServerPlatform current = platform;
            try {
                current.mobControl().forget(UUID.fromString(entityUuid));
            } catch (IllegalArgumentException e) {
                log.debug("Talkbox ignored a removed entity with handle " + entityUuid);
            }
            safely("onNpcRemoved", hooks -> hooks.onNpcRemoved(entityUuid));
        }
    }

    public void npcDying(LivingEntity entity, DamageSource source) {
        if (!elsewhere(() -> npcDying(entity, source))) {
            bindings.handle(entity).ifPresent(handle -> deaths.add(entity, handle, source));
        }
    }

    public void npcDied(NpcDeath death) {
        if (!elsewhere(() -> npcDied(death))) {
            McServerPlatform current = platform;
            current.mobControl().forget(UUID.fromString(death.npc().handle()));
            safely("onNpcDied", hooks -> hooks.onNpcDied(death));
        }
    }

    public boolean keepsEquipment(LivingEntity entity, boolean deliberate) {
        McServerPlatform current = platform;
        if (current == null || !current.server().isSameThread()) {
            return false;
        }
        Optional<TbId> npc = bindings.get(entity);
        if (npc.isEmpty()) {
            return false;
        }
        boolean[] keeps = {false};
        safely("keepsEquipment", hooks -> keeps[0] = hooks.keepsEquipment(npc.get(), entity.getStringUUID(), deliberate));
        return keeps[0];
    }

    public void npcEmote(NpcHandle npc, String emote, int ticks) {
        if (!elsewhere(() -> npcEmote(npc, emote, ticks)) && npc != null) {
            safely("onNpcEmote", hooks -> hooks.onNpcEmote(npc, emote, ticks));
        }
    }

    public void npcGesture(NpcHandle npc, String gesture, int ticks) {
        if (!elsewhere(() -> npcGesture(npc, gesture, ticks)) && npc != null) {
            safely("onNpcGesture", hooks -> hooks.onNpcGesture(npc, gesture, ticks));
        }
    }

    public AutoBinds autoBinds() {
        AutoBinds[] found = {AutoBinds.EMPTY};
        safely("autoBinds", hooks -> found[0] = hooks.autoBinds());
        return found[0];
    }

    public void toast(UUID player, String titleKeyOrText, String subtitleKeyOrText, TbId icon) {
        if (!elsewhere(() -> toast(player, titleKeyOrText, subtitleKeyOrText, icon)) && player != null) {
            safely("onToast", hooks -> hooks.onToast(player, titleKeyOrText, subtitleKeyOrText, icon));
        }
    }

    public void npcHurt(ServerPlayer player, NpcHandle npc) {
        if (!elsewhere(() -> npcHurt(player, npc))) {
            UUID id = player.getUUID();
            safely("onNpcHurt", hooks -> hooks.onNpcHurt(id, npc));
        }
    }

    public void itemDropped(ServerPlayer player, TbId item, Set<TbId> tags) {
        if (!elsewhere(() -> itemDropped(player, item, tags))) {
            UUID id = player.getUUID();
            safely("onItemDropped", hooks -> hooks.onItemDropped(id, item, tags));
        }
    }

    public ItemUseResult itemUse(ServerPlayer player, ItemUse use) {
        McServerPlatform current = platform;
        if (current == null || !current.server().isSameThread()) {
            return ItemUseResult.PASS;
        }
        UUID id = player.getUUID();
        ItemUseResult[] result = {ItemUseResult.PASS};
        safely("onItemUse", hooks -> result[0] = hooks.onItemUse(id, use));
        return result[0] == null ? ItemUseResult.PASS : result[0];
    }

    public void playerDied(ServerPlayer player, TbId damageType, Set<TbId> damageTags, TbId killerType, Set<TbId> killerTags) {
        if (!elsewhere(() -> playerDied(player, damageType, damageTags, killerType, killerTags))) {
            UUID id = player.getUUID();
            playerDeaths.add(player, () -> safely("onPlayerDied", hooks -> hooks.onPlayerDied(id, damageType, damageTags, killerType, killerTags)));
        }
    }

    public void playerDamaged(ServerPlayer player) {
        if (!elsewhere(() -> playerDamaged(player))) {
            UUID id = player.getUUID();
            safely("onPlayerDamaged", hooks -> hooks.onPlayerDamaged(id));
        }
    }

    public void playerRespawned(ServerPlayer player) {
        if (!elsewhere(() -> playerRespawned(player))) {
            UUID id = player.getUUID();
            playerDeaths.flush(id);
            safely("onPlayerRespawned", hooks -> hooks.onPlayerRespawned(id));
        }
    }

    public void playerSlept(ServerPlayer player, boolean started, boolean morning) {
        if (!elsewhere(() -> playerSlept(player, started, morning))) {
            UUID id = player.getUUID();
            safely("onPlayerSleep", hooks -> hooks.onPlayerSleep(id, started, morning));
        }
    }

    public void storyEvent(ServerPlayer player, TbId event) {
        if (!elsewhere(() -> storyEvent(player, event))) {
            UUID id = player.getUUID();
            safely("onStoryEvent", hooks -> hooks.onStoryEvent(id, null, event));
        }
    }

    public void playerJoin(ServerPlayer player) {
        if (!elsewhere(() -> playerJoin(player))) {
            McServerPlatform current = platform;
            UUID id = player.getUUID();
            // fabric JOIN fires before the player is in PlayerList, hello pkt had nobody to go to
            // so player() checks the joining map until the hooks are done
            current.beginJoin(player);
            try {
                safely("onPlayerJoin", hooks -> hooks.onPlayerJoin(id));
            } finally {
                current.endJoin(player);
            }
        }
    }

    public void playerLeave(ServerPlayer player) {
        if (elsewhere(() -> playerLeave(player))) {
            return;
        }
        McServerPlatform current = platform;
        UUID id = player.getUUID();
        interactGuard.forget(id);
        playerDeaths.flush(id);
        current.talkTracker().forgetPlayer(id);
        current.watcher().forget(id);
        current.stage().forget(id);
        safely("onPlayerLeave", hooks -> hooks.onPlayerLeave(id));
    }

    public void onPayload(ServerPlayer player, byte[] frame) {
        McServerPlatform current = platform;
        if (current == null) {
            return;
        }
        UUID id = player.getUUID();
        current.runOnServerThread(() -> safely("onPayload", hooks -> hooks.onPayload(id, frame)));
    }

    public synchronized void contentReloaded(Map<String, Map<TbId, String>> content) {
        latestContent = content;
        contentDelivered = false;
        if (!elsewhere(this::deliverLatest)) {
            deliverLatest();
        }
    }

    private void deliverLatest() {
        McServerPlatform current = platform;
        if (current != null) {
            current.itemMatching().invalidate();
            deliverContent();
        }
    }

    public synchronized Optional<Map<String, Map<TbId, String>>> latestContent() {
        return Optional.ofNullable(latestContent);
    }

    private synchronized void deliverContent() {
        Map<String, Map<TbId, String>> content = latestContent;
        if (content == null || contentDelivered) {
            return;
        }
        contentDelivered = true;
        safely("onContentReload", hooks -> hooks.onContentReload(content));
    }

    public void safely(String what, Consumer<ServerHooks> call) {
        try {
            call.accept(hooks);
        } catch (RuntimeException e) {
            log.error("Talkbox server hook " + what + " failed", e);
        }
    }
}
