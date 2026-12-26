package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.battle.load.BattleCategoryLoader;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.markup.MarkupResult;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.integration.Integrations;
import com.craisinlord.talkbox.core.load.ContentCategories;
import com.craisinlord.talkbox.core.net.message.DebugTrace;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.quest.engine.PlayerQuests;
import com.craisinlord.talkbox.core.runtime.StartResult;
import com.craisinlord.talkbox.core.runtime.TriggerKind;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import com.craisinlord.talkbox.core.state.store.NpcMemory;
import com.craisinlord.talkbox.core.state.store.PlayerState;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

public final class ServerCommands {
    private static final long ASSET_CACHE_NANOS = 5_000_000_000L;
    static final List<String> QUEST_ACTIONS = List.of(
            "status", "start", "advance", "complete", "turn_in", "fail", "abandon", "reset", "track", "untrack");

    private final TalkboxServer server;
    private final ServerSessions sessions;
    private AssetFiles.Found assets;
    private long assetsRead;

    ServerCommands(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    public List<String> lint() {
        List<String> lines = new ArrayList<>();
        ContentProblems problems = server.content().content().problems();
        lines.add("Talkbox content: " + server.content().content().size() + " file(s), "
                + problems.count(ContentProblems.Severity.ERROR) + " error(s), "
                + problems.count(ContentProblems.Severity.WARNING) + " warning(s)");
        for (ContentProblems.Problem problem : problems.all()) {
            if (problem.severity() != ContentProblems.Severity.INFO) {
                lines.add(problem.toString());
            }
        }
        lines.addAll(server.triggers().unknownStructures());
        lines.addAll(server.builds().problems());
        return lines;
    }

    public List<String> gestureSuggestions() {
        List<String> names = new ArrayList<>(GestureCatalog.suggestions());
        suggestedAssets().gestures().forEach(id -> names.add(id.toString()));
        return names;
    }

    public List<String> emoteSuggestions() {
        List<String> names = new ArrayList<>(EmoteCatalog.suggestions());
        suggestedAssets().emotes().forEach(id -> names.add(id.toString()));
        return names;
    }

    private AssetFiles.Found suggestedAssets() {
        long now = System.nanoTime();
        if (assets == null || now - assetsRead > ASSET_CACHE_NANOS) {
            assets = server.authoring().visibleAssets();
            assetsRead = now;
        }
        return assets;
    }

    public List<String> playGesture(NpcHandle npc, String text) {
        Timed timed = Timed.parse(text);
        List<String> lines = new ArrayList<>();
        GestureCatalog.problem(timed.name()).ifPresent(lines::add);
        lines.add(shown("gesture", timed.name(), npc, server.showGesture(npc, timed.name(), GestureCatalog.ticks(timed.seconds()))));
        return lines;
    }

    public List<String> playEmote(NpcHandle npc, String text) {
        Timed timed = Timed.parse(text);
        List<String> lines = new ArrayList<>();
        EmoteCatalog.problem(timed.name()).ifPresent(lines::add);
        lines.add(shown("emote", timed.name(), npc, server.showEmote(npc, timed.name(), EmoteCatalog.ticks(timed.seconds()))));
        return lines;
    }

    private static String shown(String kind, String name, NpcHandle npc, int players) {
        return players == 0 ? "No player in range can see " + npc.npc() : "Sent the " + kind + " '" + name + "' of " + npc.npc() + " to " + players + " player(s)";
    }

    private record Timed(String name, double seconds) {
        static Timed parse(String text) {
            String trimmed = text.strip();
            int space = trimmed.lastIndexOf(' ');
            if (space > 0) {
                try {
                    return new Timed(trimmed.substring(0, space).strip(), Double.parseDouble(trimmed.substring(space + 1)));
                } catch (NumberFormatException e) {
                    return new Timed(trimmed, 0);
                }
            }
            return new Timed(trimmed, 0);
        }
    }

    boolean startOne(UUID player, TbId dialogue, String node) {
        Optional<DialogueDefinition> definition = server.content().content().dialogue(dialogue);
        if (definition.isEmpty() || node != null && definition.get().node(node).isEmpty()
                || server.online(player).isEmpty() || !server.isReady(player)) {
            return false;
        }
        return sessions.start(player, null, null, dialogue, node, TriggerKind.COMMAND).isStarted();
    }

    public List<String> start(Collection<UUID> targets, TbId dialogue, String node) {
        Objects.requireNonNull(dialogue, "dialogue");
        List<String> lines = new ArrayList<>();
        Optional<DialogueDefinition> definition = server.content().content().dialogue(dialogue);
        if (definition.isEmpty()) {
            lines.add("Unknown dialogue " + dialogue);
            return lines;
        }
        if (node != null && definition.get().node(node).isEmpty()) {
            lines.add("Dialogue " + dialogue + " has no node '" + node + "'");
            return lines;
        }
        for (UUID target : targets == null ? List.<UUID>of() : targets) {
            String name = server.playerName(target);
            if (server.online(target).isEmpty() || !server.isReady(target)) {
                lines.add(name + ": not ready for Talkbox conversations");
                continue;
            }
            StartResult result = sessions.start(target, null, null, dialogue, node, TriggerKind.COMMAND);
            if (result instanceof StartResult.Failed failed) {
                lines.add(name + ": " + failed.failure() + " " + failed.detail());
            } else {
                lines.add(name + ": started " + dialogue + (node == null ? "" : "#" + node));
            }
        }
        return lines;
    }

    public List<String> test(UUID player, TbId npcId, String node) {
        return test(player, npcId, node, null);
    }

    List<String> test(UUID player, TbId npcId, String node, NpcHandle inWorld) {
        Objects.requireNonNull(npcId, "npc");
        Optional<NpcDefinition> found = server.content().content().npc(npcId);
        if (found.isEmpty()) {
            return List.of("Unknown NPC " + npcId);
        }
        if (server.online(player).isEmpty() || !server.isReady(player)) {
            return List.of(server.playerName(player) + ": not ready for Talkbox conversations");
        }
        NpcDefinition npc = found.get();
        NpcHandle handle = inWorld == null ? NpcHandle.virtual(npcId) : inWorld;
        NpcPresentation shown = server.presentation(player, handle).orElseThrow();
        TbId dialogue = shown.dialogue();
        String variant = shown.variantKey().map(key -> " (variant '" + key + "')").orElse("");
        if (dialogue == null) {
            return List.of(npcId + " has no dialogue" + variant);
        }
        Optional<DialogueDefinition> definition = server.content().content().dialogue(dialogue);
        if (definition.isEmpty()) {
            return List.of(npcId + " uses the unknown dialogue " + dialogue + variant);
        }
        if (node != null && definition.get().node(node).isEmpty()) {
            return List.of("Dialogue " + dialogue + " has no node '" + node + "'");
        }
        StartResult result = sessions.start(player, handle, npc, dialogue, node, TriggerKind.INTERACT);
        if (result instanceof StartResult.Failed failed) {
            return List.of(npcId + ": " + failed.failure() + " " + failed.detail());
        }
        List<String> lines = new ArrayList<>();
        lines.add(npcId + ": started " + dialogue + (node == null ? "" : "#" + node) + variant);
        if (!shown.visible()) {
            lines.add("You cannot see this NPC in the world right now (visible_to)");
        }
        lines.add("This counts as a real conversation. To start over: /talkbox memory " + server.playerName(player) + " " + npcId + " reset");
        return lines;
    }

    public List<String> memory(UUID player, TbId npc, boolean reset) {
        server.requireStarted();
        List<String> lines = new ArrayList<>();
        String name = server.playerName(player);
        if (!server.storage().hasPlayer(player)) {
            lines.add("No Talkbox memory is stored for " + name);
            return lines;
        }
        if (reset) {
            if (npc == null) {
                List<TbId> previous = server.online(player).map(online -> online.progress().questIds()).orElse(List.of());
                server.storage().resetPlayer(player);
                server.rebuildOnline(player, previous);
                lines.add("Reset all Talkbox memory of " + name);
            } else {
                server.storage().resetNpc(player, npc);
                server.relationships().resetNpc(player, npc);
                server.resumes().clearNpc(player, npc);
                lines.add("Reset memory and affinity of " + npc + " for " + name);
            }
            server.online(player).ifPresent(OnlinePlayer::markMarkersDirty);
            return lines;
        }
        server.storage().editPlayer(player, state -> describe(state, npc, name, lines));
        return lines;
    }

    private static void describe(PlayerState state, TbId npc, String name, List<String> lines) {
        if (npc != null) {
            Optional<NpcMemory> memory = state.findNpc(npc);
            if (memory.isEmpty()) {
                lines.add(name + " has never talked to " + npc);
                return;
            }
            lines.add(name + " / " + npc + ": talked " + memory.get().timesTalked() + " time(s)"
                    + (memory.get().lastTalk().isPresent() ? ", last at " + memory.get().lastTalk().getAsLong() : ""));
            memory.get().variables().view().forEach((key, value) -> lines.add("  npc." + key + " = " + value.asString()));
            return;
        }
        lines.add(name + ": " + state.npcs().size() + " NPC(s) met, " + state.variables().size() + " variable(s), "
                + state.seenRefs().size() + " seen line(s)");
        state.variables().view().forEach((key, value) -> lines.add("  player." + key + " = " + value.asString()));
        state.npcs().forEach((key, memory) -> lines.add("  " + key + ": talked " + memory.timesTalked() + " time(s)"));
    }

    public List<String> quest(UUID player, TbId quest, String action) {
        List<String> lines = new ArrayList<>();
        Optional<OnlinePlayer> online = server.online(player);
        String name = server.playerName(player);
        if (online.isEmpty()) {
            lines.add(name + " must be online to change quests");
            return lines;
        }
        if (server.content().quests().quest(quest).isEmpty()) {
            lines.add("Unknown quest " + quest);
            return lines;
        }
        PlayerQuests quests = online.get().quests();
        String verb = action == null ? "status" : action.toLowerCase(Locale.ROOT);
        boolean ok;
        switch (verb) {
            case "status":
                lines.add(name + " / " + quest + ": " + status(quests, quest));
                return lines;
            case "start":
                ok = quests.start(quest);
                break;
            case "advance":
                ok = quests.advanceStage(quest);
                break;
            case "complete":
                ok = quests.complete(quest);
                break;
            case "turn_in":
                ok = quests.turnIn(quest);
                break;
            case "fail":
                ok = quests.fail(quest);
                break;
            case "abandon":
                ok = quests.abandon(quest);
                break;
            case "reset":
                ok = quests.reset(quest);
                break;
            case "track":
                ok = quests.track(quest);
                break;
            case "untrack":
                ok = quests.untrack(quest);
                break;
            default:
                lines.add("Unknown quest action '" + action + "' (use " + String.join(", ", QUEST_ACTIONS) + ")");
                return lines;
        }
        lines.add((ok ? "Done: " : "No change: ") + verb + " " + quest + " for " + name + " (" + status(quests, quest) + ")");
        return lines;
    }

    private static String status(PlayerQuests quests, TbId quest) {
        QuestState state = quests.state(quest);
        String stage = quests.currentStage(quest).map(s -> " at stage " + s).orElse("");
        return state.serializedName() + stage + ", " + quests.availability(quest).name().toLowerCase(Locale.ROOT);
    }

    public List<String> preview(String markup) {
        List<String> lines = new ArrayList<>();
        MarkupResult result = MarkupParser.strict().parse(markup == null ? "" : markup);
        lines.add("Text: " + result.text().text());
        lines.add(result.text().spans().size() + " style span(s), " + result.text().events().size() + " event(s)");
        if (result.isClean()) {
            lines.add("No markup problems");
        }
        for (MarkupDiagnostic diagnostic : result.diagnostics()) {
            lines.add(diagnostic.toString());
        }
        return lines;
    }

    public List<String> respawns(String action, TbId npcOrNull) {
        server.requireStarted();
        return server.respawns().command(action, npcOrNull);
    }

    public List<TbId> respawnSuggestions() {
        return server.isStarted() ? server.respawns().waitingNpcs() : List.of();
    }

    public List<String> behavior(NpcHandle handle, String action, UUID actor) {
        server.requireStarted();
        return server.behaviors().command(handle, action, actor);
    }

    public List<String> behaviorActions() {
        return BehaviorBridge.ACTIONS;
    }

    public List<String> eventCommand(UUID player, TbId event) {
        server.requireStarted();
        boolean quest = server.postCustomQuestEvent(player, null, event, 1);
        boolean sequence = server.postSequenceEvent(player, event);
        boolean bark = server.postBarkEvent(player, null, event);
        boolean trigger = server.postTriggerEvent(player, event);
        return List.of("Event " + event + ": sequence " + (sequence ? "resumed" : "not waiting") + ", bark "
                + (bark ? "played" : "not played") + ", trigger " + (trigger ? "fired" : "not fired") + ", quest "
                + (quest ? "progressed" : "not changed"));
    }

    public List<String> triggers(String action, UUID player, TbId set, String id, boolean force) {
        server.requireStarted();
        return server.triggers().command(action, player, set, id, force);
    }

    public List<String> regions(UUID playerOrNull) {
        server.requireStarted();
        return server.triggers().regions(playerOrNull);
    }

    public List<String> relationship(UUID player, TbId npc, String action, Double amount) {
        server.requireStarted();
        return server.relationships().relationshipCommand(player, npc, action, amount);
    }

    public List<String> reputation(UUID player, TbId faction, String action, Double amount) {
        server.requireStarted();
        return server.relationships().reputationCommand(player, faction, action, amount);
    }

    public List<String> resumePoints(UUID player, String action, TbId id) {
        server.requireStarted();
        return server.resumes().command(player, action, id);
    }

    public List<String> battle(String action, UUID player, TbId battle) {
        server.requireStarted();
        return server.battles().command(action, player, battle);
    }

    public List<String> battleSuggestions() {
        return ids(server.content().content().ids(BattleCategoryLoader.CATEGORY));
    }

    public List<String> factionSuggestions() {
        return server.relationships().factionSuggestions();
    }

    public List<String> triggerSetSuggestions() {
        return ids(server.content().content().ids(ContentCategories.TRIGGER));
    }

    public List<String> integrations() {
        return Integrations.GLOBAL.describe();
    }

    public List<String> reload() {
        return server.onContentReload(server.datapackJson()).lines(false);
    }

    public List<String> resetTrades(UUID player, boolean global) {
        server.requireStarted();
        return server.trades().reset(player, global);
    }

    public List<String> sequence(UUID player, TbId sequence) {
        return server.sequences().command(player, sequence, server.startSequence(player, sequence).isPresent());
    }

    public List<String> bark(UUID player, NpcHandle npcOrNull, TbId event) {
        return server.barks().command(player, event, server.postBarkEvent(player, npcOrNull, event));
    }

    public List<String> sequenceSuggestions() {
        return ids(server.content().content().ids(ContentCategories.SEQUENCE));
    }

    public List<String> devWatch(Boolean enable) {
        server.config();
        return server.devWatchBridge().command(enable);
    }

    public List<String> exportScript(String scope, String format) {
        return server.authoring().tools().exportScript(scope, format).lines();
    }

    public List<String> exportGraph(String scope, String format) {
        return server.authoring().tools().exportGraph(scope, format).lines();
    }

    public List<String> stats(String scope) {
        return server.authoring().tools().stats(scope).lines();
    }

    public List<String> exportLang(String scope, String format) {
        return server.authoring().tools().exportLang(scope, format).lines();
    }

    public List<String> exportStats(String scope) {
        return server.authoring().tools().exportStats(scope).lines();
    }

    public List<String> exportScopeSuggestions() {
        Set<String> suggestions = new TreeSet<>();
        for (DialogueDefinition dialogue : server.content().content().dialogues()) {
            suggestions.add(dialogue.id().namespace());
            suggestions.add(dialogue.id().toString());
        }
        return List.copyOf(suggestions);
    }

    public List<String> npcSuggestions() {
        return ids(server.content().content().npcs().stream().map(NpcDefinition::id).collect(Collectors.toList()));
    }

    public List<String> questActions() {
        return QUEST_ACTIONS;
    }

    public List<String> bindBlock(NpcHandle handle, TbId npc) {
        server.requireStarted();
        Optional<BlockLocation> location = handle == null ? Optional.empty() : BlockHandles.parse(handle.handle());
        if (location.isEmpty()) {
            return List.of("Not a block position: " + (handle == null ? "null" : handle.handle()) + " (expected dimension@x,y,z)");
        }
        if (server.content().content().npc(npc).isEmpty()) {
            return List.of("Unknown NPC " + npc);
        }
        server.storage().world().bind(location.get(), npc);
        server.npcChanged(NpcChange.bound(NpcHandle.block(npc, handle.handle())));
        return List.of("Bound " + location.get() + " to " + npc);
    }

    public List<String> unbindBlock(NpcHandle handle) {
        server.requireStarted();
        Optional<BlockLocation> location = handle == null ? Optional.empty() : BlockHandles.parse(handle.handle());
        if (location.isEmpty()) {
            return List.of("Not a block position: " + (handle == null ? "null" : handle.handle()));
        }
        boolean removed = server.storage().world().unbind(location.get());
        server.npcChanged(NpcChange.unbound(handle.handle()));
        return List.of(removed ? "Unbound " + location.get() : "No binding at " + location.get());
    }

    public List<String> debug(UUID player, boolean on) {
        if (on) {
            server.debugging(player, true);
        } else {
            server.debugging(player, false);
        }
        if (player != null && server.isReady(player)) {
            server.outbound().send(player, DebugTrace.control(on));
        }
        return List.of("Talkbox debug trace " + (on ? "enabled" : "disabled") + " for " + server.playerName(player));
    }

    private static List<String> ids(Collection<TbId> ids) {
        return ids.stream().sorted().map(TbId::toString).collect(Collectors.toList());
    }
}
