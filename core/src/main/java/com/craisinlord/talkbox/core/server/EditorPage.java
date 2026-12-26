package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.emote.EmoteCatalog;
import com.craisinlord.talkbox.core.gesture.GestureCatalog;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorPaths;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.editor.server.PackSource;
import com.craisinlord.talkbox.core.editor.web.EditorWorkspace;
import com.craisinlord.talkbox.core.editor.web.EditorClientBridge;
import com.craisinlord.talkbox.core.editor.web.FilesWorkspace;
import com.craisinlord.talkbox.core.editor.web.FolderPrint;
import com.craisinlord.talkbox.core.editor.web.WebException;
import com.craisinlord.talkbox.core.editor.web.WebServer;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.source.ContentSource;
import com.craisinlord.talkbox.core.load.source.FileTexts;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

final class EditorPage implements ServerService, EditorWorkspace {
    static final double BESIDE = 8.0;
    static final String STARTED = ": started ";
    private static final String MODE = "game";
    private static final long WAIT_MILLIS = 8_000;
    private static final long INLINE_GAP_MILLIS = 1_000;
    private static final long PRINT_MILLIS = 500;

    private final TalkboxServer server;
    private final FileTexts texts = new FileTexts();
    private final EditorService service;
    private WebServer page;
    private volatile int generation;
    private volatile Path game;
    private volatile Path datapacks;
    private volatile String title = "";
    private volatile String author = "host";
    private String print = "";
    private long printAt = Long.MIN_VALUE / 2;
    private int printGeneration = -1;
    private long waitMillis = WAIT_MILLIS;
    private final Object inline = new Object();
    private long lastInline = Long.MIN_VALUE / 2;

    EditorPage(TalkboxServer server, EditorService service) {
        this.server = server;
        this.service = service;
    }

    void waitAtMost(long millis) {
        waitMillis = millis;
    }

    @Override
    public String serviceName() {
        return "editor page";
    }

    boolean allowed(UUID player) {
        return server.isStarted() && server.config().editor().enabled() != PackConfig.EditorRules.Access.OFF
                && server.platform().gameDirectory() != null && server.platform().isSingleplayerHost(player);
    }

    List<String> open(UUID player) {
        if (!allowed(player)) {
            boolean off = server.config().editor().enabled() == PackConfig.EditorRules.Access.OFF;
            return List.of(off ? "The Talkbox editor is turned off in the config" : "The editor page only opens for the owner of a single-player world");
        }
        ServerPlatform platform = server.platform();
        game = platform.gameDirectory();
        datapacks = platform.worldDatapacksFolder();
        Path world = platform.worldDataRoot() == null ? null : platform.worldDataRoot().getParent();
        title = world == null || world.getFileName() == null ? "World" : world.getFileName().toString();
        author = platform.playerName(player).orElse("host");
        if (page == null || !page.isOpen()) {
            try {
                page = WebServer.start(0, this, platform.log());
                platform.log().info("Talkbox editor page is open for this computer at " + page.origin());
            } catch (IOException e) {
                page = null;
                return List.of("The editor page could not start: " + e.getMessage());
            }
        }
        if (!platform.askToOpen(page.address(true))) {
            platform.sendChat(player, List.of(new ChatLine("[Talkbox] Click to copy the address of the editor, then paste it into your browser",
                    ChatLine.Tone.INFO, page.address(true), "Copy the address. It works once and for ten minutes")));
        }
        return List.of();
    }

    Optional<String> address() {
        return page == null || !page.isOpen() ? Optional.empty() : Optional.of(page.address(true));
    }

    @Override
    public void contentReloaded(ContentSet content) {
        generation++;
    }

    @Override
    public void stop() {
        if (page != null) {
            page.close();
            page = null;
        }
    }

    @Override
    public String mode() {
        return MODE;
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public String id() {
        return MODE + ' ' + server.platform().worldDataRoot();
    }

    @Override
    public Optional<String> history() {
        return Optional.of("talkbox/editor/history");
    }

    @Override
    public String author() {
        return author;
    }

    private UUID host() throws WebException {
        for (UUID player : server.platform().onlinePlayers()) {
            if (allowed(player)) {
                return player;
            }
        }
        throw new WebException(409, "The world is not open anymore");
    }

    private <T> T game(Callable<T> work) throws WebException {
        return game(work, false, "The game did not answer. Is it still running?");
    }

    private <T> T game(Callable<T> work, boolean evenLate, String slow) throws WebException {
        CompletableFuture<T> done = new CompletableFuture<>();
        Runnable run = () -> {
            if (!evenLate && done.isDone()) {
                return;
            }
            try {
                if (!server.isStarted()) {
                    throw new WebException(409, "The world is not open anymore");
                }
                done.complete(work.call());
            } catch (Throwable e) {
                if (!done.completeExceptionally(e)) {
                    server.platform().log().error("Talkbox editor page failed", e);
                }
            }
        };
        if (server.platform().onServerThread()) {
            run.run();
        } else {
            server.platform().runOnServerThread(run);
        }
        try {
            return done.get(waitMillis, TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            done.cancel(false);
            throw new WebException(503, slow);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new WebException(503, "The game is closing");
        } catch (ExecutionException e) {
            if (e.getCause() instanceof WebException known) {
                throw known;
            }
            server.platform().log().error("Talkbox editor page failed", e.getCause());
            throw new WebException(500, "Something went wrong in the game; see the log");
        }
    }

    private record Setup(Map<String, Map<TbId, String>> json, PackConfig config, Path game, EditorSources sources, EditorFiles files) {}

    @Override
    public Frame frame() throws WebException {
        Setup setup = game(() -> {
            host();
            return new Setup(server.datapackJson(), server.config(), server.platform().gameDirectory(), service.sources(), service.files());
        });
        ContentProblems listing = new ContentProblems();
        List<ContentSource> sources = ContentReloader.sources(setup.json(), setup.config(), setup.game(), listing, texts);
        List<Pack> packs = new ArrayList<>();
        for (ContentSource source : sources) {
            PackSource pack = PackSource.parse(source.name());
            packs.add(pack.kind() == PackSource.Kind.OTHER ? datapacks(source.name(), setup) : folderPack(pack));
        }
        if (setup.game() != null) {
            for (Path folder : AssetFiles.packsIn(ContentReloader.resourcePacksFolder(setup.game()))) {
                String name = folder.getFileName().toString();
                if (EditorPaths.isPackName(name)) {
                    packs.add(new Pack(new PackSource(PackSource.Kind.RESOURCES, name).name(), name, "resourcepacks/" + name, Kind.RESOURCES, true, true,
                            "A resource pack: speakers, themes, cameras and translations. Turn it on under Options, Resource Packs"));
                }
            }
        }
        return new Frame(sources, TalkboxBootstrap.contentLoader(setup.config()), packs, ContentReloader.assetPacks(setup.game()), setup.files(),
                setup.sources()::access, listed(setup), (source, key) -> target(setup, source, key), listing);
    }

    private static Access listed(Setup setup) {
        Map<Path, String> folders = new HashMap<>();
        return (source, key, text) -> {
            PackSource pack = PackSource.parse(source);
            if (!pack.refusal(key).isEmpty()) {
                return new EditorSources.Access(null, false, false, pack.refusal(key));
            }
            Optional<Path> packs = pack.folder(setup.game());
            if (packs.isEmpty()) {
                return setup.sources().access(source, key, text);
            }
            try {
                return new EditorSources.Access(EditorFiles.quickTarget(packs.get(), pack.pack(), source, key, folders), false, false, "");
            } catch (EditorFileException e) {
                return new EditorSources.Access(null, false, false, e.getMessage());
            }
        };
    }

    private static Pack folderPack(PackSource pack) {
        boolean global = pack.kind() == PackSource.Kind.GLOBAL;
        return new Pack(pack.name(), pack.pack(), (global ? "talkbox/packs/" : "talkbox/dev/") + pack.pack(), global ? Kind.GLOBAL : Kind.DEV,
                true, true, "");
    }

    private static Pack datapacks(String source, Setup setup) {
        boolean any = setup.json().values().stream().anyMatch(files -> !files.isEmpty());
        return new Pack(source, "Datapacks and mods", any ? "datapacks" : "", Kind.DATAPACK, any, false,
                "Folder datapacks of this world can be changed. Changes to zipped datapacks and mods are saved as copies in talkbox/packs/editor");
    }

    private static EditorFiles.Target target(Setup setup, String source, ContentKey key) throws EditorFileException {
        PackSource pack = PackSource.parse(source);
        if (!pack.refusal(key).isEmpty()) {
            throw new EditorFileException(pack.refusal(key));
        }
        Optional<Path> packs = pack.folder(setup.game());
        if (packs.isEmpty()) {
            throw new EditorFileException(PackSource.isAsset(key) ? "Resource files can only be added to folders in resourcepacks"
                    : "Files can only be added to packs in talkbox/packs or talkbox/dev");
        }
        return EditorFiles.target(packs.get(), pack.pack(), source, key);
    }

    @Override
    public <T> T load(Supplier<T> work) throws WebException {
        if (!service.loadsInline()) {
            return work.get();
        }
        synchronized (inline) {
            long wait = lastInline + INLINE_GAP_MILLIS - System.currentTimeMillis();
            try {
                if (wait > 0) {
                    Thread.sleep(Math.min(wait, INLINE_GAP_MILLIS));
                }
                return game(work::get);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new WebException(503, "The game is closing");
            } finally {
                lastInline = System.currentTimeMillis();
            }
        }
    }

    @Override
    public synchronized String revision() {
        long now = System.currentTimeMillis();
        int current = generation;
        if (printGeneration != current || Math.abs(now - printAt) > PRINT_MILLIS) {
            List<Path> folders = new ArrayList<>();
            if (game != null) {
                folders.add(ContentReloader.globalPacksFolder(game));
                folders.add(ContentReloader.devPacksFolder(game));
                folders.add(ContentReloader.resourcePacksFolder(game));
            }
            if (datapacks != null) {
                folders.add(datapacks);
            }
            print = current + "-" + FolderPrint.ofFolders(folders);
            printAt = now;
            printGeneration = current;
        }
        return print;
    }

    @Override
    public Optional<Live> live() throws WebException {
        return Optional.of(game(() -> new Live(true, server.platform().playerName(host()).orElse(""))));
    }

    @Override
    public Optional<Reload> written(List<Written> files) throws WebException {
        return Optional.of(game(() -> {
            boolean assets = files.stream().anyMatch(file -> PackSource.isAsset(file.target().key()));
            List<Written> data = files.stream().filter(file -> !PackSource.isAsset(file.target().key())).toList();
            service.assetsSaved(host(), author, files.stream().filter(file -> PackSource.isAsset(file.target().key())).toList());
            ReloadReport report = data.isEmpty() ? null : service.pageSaved(host(), author, data);
            boolean resources = !assets || EditorClientBridge.reloadResources();
            if (assets && report == null) return new Reload(resources, resources ? "Reloading resources…" : "Saved. Reload resources from the client.", 0, 0, 0);
            RunningContent.Counts counts = report.running().conversations();
            return new Reload(report.success() && resources, !report.success() ? report.failure() : !assets ? "" : resources ? "Reloading resources…" : "Saved. Reload resources from the client.",
                    counts.kept(), counts.refreshed(), counts.ended());
        }, true, "The game is busy and applies the change as soon as it can."));
    }

    @Override
    public Pack createPack(String name) throws WebException {
        Path packs = game(() -> {
            host();
            if (!server.config().features().isEnabled(ContentReloader.GLOBAL_PACKS)) {
                throw new WebException(409, "Global packs are turned off in the config");
            }
            return ContentReloader.globalPacksFolder(server.platform().gameDirectory());
        });
        PackSource pack = PackSource.global(name);
        FilesWorkspace.makePack(packs, name, pack.name(), Kind.GLOBAL);
        return folderPack(pack);
    }

    @Override
    public Reply play(TbId dialogue, String node) throws WebException {
        return game(() -> {
            UUID player = host();
            Optional<DialogueDefinition> found = server.content().content().dialogue(dialogue);
            if (found.isEmpty()) {
                return new Reply(false, "The game has no dialogue " + dialogue);
            }
            if (node != null && found.get().node(node).isEmpty()) {
                return new Reply(false, "The game has no node " + node + " in " + dialogue);
            }
            Optional<NpcDefinition> speaker = server.content().content().npcs().stream().filter(npc -> shows(player, npc, dialogue)).findFirst();
            String what = "Playing " + dialogue + (node == null ? "" : "#" + node) + speaker.map(npc -> " as " + npc.id()).orElse("");
            return started(what, speaker.isPresent() ? talkTo(player, speaker.get().id(), node)
                    : server.commands().start(Set.of(player), dialogue, node));
        });
    }

    private List<String> talkTo(UUID player, TbId npc, String node) {
        NpcHandle beside = server.online(player).flatMap(online -> online.nearby().values().stream()
                .filter(handle -> handle.npc().equals(npc) && server.npcViews().canSee(player, handle))
                .filter(handle -> server.platform().resolveNpc(handle.handle()).isPresent())
                .filter(handle -> server.platform().distanceTo(player, handle) <= BESIDE)
                .min(Comparator.comparingDouble(handle -> server.platform().distanceTo(player, handle)))).orElse(null);
        return server.commands().test(player, npc, node, beside);
    }

    private boolean shows(UUID player, NpcDefinition npc, TbId dialogue) {
        return server.presentation(player, NpcHandle.virtual(npc.id())).map(shown -> Objects.equals(shown.dialogue(), dialogue)).orElse(false);
    }

    private static Reply started(String what, List<String> lines) {
        if (lines.isEmpty() || !lines.get(0).contains(STARTED)) {
            return new Reply(false, String.join(". ", lines));
        }
        return new Reply(true, lines.size() > 2 ? what + ". " + lines.get(1) : what);
    }

    @Override
    public Reply summon(TbId npc) throws WebException {
        return game(() -> {
            UUID player = host();
            if (server.content().content().npc(npc).isEmpty()) {
                return new Reply(false, "The game has no NPC " + npc);
            }
            ServerPlatform.Summoned made = server.platform().summonNpc(player, npc);
            return new Reply(made.ok(), made.message());
        });
    }

    @Override
    public Spot here() throws WebException {
        return game(() -> {
            ServerPlatform.Spot spot = server.platform().spotOf(host()).orElseThrow(() -> new WebException(409, "The player is not in a world"));
            return new Spot(spot.x(), spot.y(), spot.z(), spot.dimension(), spot.hasBlock() ? new int[] {spot.blockX(), spot.blockY(), spot.blockZ()} : null);
        });
    }

    @Override
    public Reply animate(boolean gesture, String name) throws WebException {
        return game(() -> {
            UUID player = host();
            String what = (gesture ? "Gesture " : "Emote ") + name;
            NpcHandle npc = server.online(player).flatMap(online -> online.nearby().values().stream()
                    .filter(handle -> handle.kind() == NpcHandle.Kind.ENTITY && server.npcViews().canSee(player, handle))
                    .filter(handle -> server.platform().resolveNpc(handle.handle()).isPresent())
                    .filter(handle -> server.platform().distanceTo(player, handle) <= BESIDE * 2)
                    .min(Comparator.comparingDouble(handle -> server.platform().distanceTo(player, handle)))).orElse(null);
            if (npc == null) return new Reply(false, "No NPC is near the player. Summon one first");
            int sent = gesture ? server.showGesture(npc, name, GestureCatalog.DEFAULT_TICKS) : server.showEmote(npc, name, EmoteCatalog.OWN_TICKS);
            return sent > 0 ? new Reply(true, what + " on " + npc.npc()) : new Reply(false, what + " could not be shown");
        });
    }

    @Override
    public Reply talk(TbId npc) throws WebException {
        return game(() -> started("Talking to " + npc, talkTo(host(), npc, null)));
    }

    @Override
    public Reply sequence(TbId sequence, String track, int step) throws WebException {
        return game(() -> {
            UUID player = host();
            if (server.sequences().service().timeline(sequence).isEmpty()) return new Reply(false, "The game has no cutscene " + sequence);
            boolean started = track == null ? server.startSequence(player, sequence).isPresent()
                    : server.startSequenceFrom(player, sequence, track, step).isPresent();
            if (!started) return new Reply(false, "The cutscene did not start. Is another cutscene or a conversation running?");
            return new Reply(true, track == null ? "Playing " + sequence : "Playing " + sequence + " from " + track + " step " + (step + 1));
        });
    }
}
