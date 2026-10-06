package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.watch.ChangeBatch;
import com.craisinlord.talkbox.core.authoring.watch.ChangeClassifier;
import com.craisinlord.talkbox.core.authoring.watch.ContentChange;
import com.craisinlord.talkbox.core.authoring.watch.DatapackPatch;
import com.craisinlord.talkbox.core.authoring.watch.FileChange;
import com.craisinlord.talkbox.core.authoring.watch.FileEventSource;
import com.craisinlord.talkbox.core.authoring.watch.NioFileEventSource;
import com.craisinlord.talkbox.core.authoring.watch.ProblemLocator;
import com.craisinlord.talkbox.core.authoring.watch.ReloadDebouncer;
import com.craisinlord.talkbox.core.authoring.watch.WatchedRoot;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

final class DevWatchBridge {
    static final String TOGGLE = "devFileWatcher";
    static final int MAX_PROBLEM_LINES = 8;
    private static final String PREFIX = "[Talkbox dev] ";

    private final TalkboxServer server;
    private final ReloadDebouncer debouncer = ReloadDebouncer.standard();
    private FileEventSource.Factory factory;
    private Function<Path, Optional<String>> reader = ProblemLocator::readFile;
    private FileEventSource source;
    private List<WatchedRoot> roots = List.of();
    private Boolean override;
    private int reloads;
    private String lastSummary = "";

    DevWatchBridge(TalkboxServer server) {
        this.server = server;
    }

    void useSources(FileEventSource.Factory replacement, Function<Path, Optional<String>> fileReader) {
        this.factory = replacement;
        this.reader = fileReader == null ? ProblemLocator::readFile : fileReader;
    }

    boolean configured() {
        PackConfig config = server.config();
        return config.devMode() && config.features().isEnabled(TOGGLE);
    }

    boolean running() {
        return source != null && source.isOpen();
    }

    List<WatchedRoot> roots() {
        return roots;
    }

    void start() {
        if (override != null ? override : configured()) {
            open();
        }
    }

    void stop() {
        close();
        override = null;
        reloads = 0;
        lastSummary = "";
    }

    void tick(long now) {
        FileEventSource current = source;
        if (current == null) {
            return;
        }
        if (!current.isOpen()) {
            source = null;
            debouncer.clear();
            return;
        }
        for (FileChange change : current.drain()) {
            ChangeClassifier.classify(change, roots).filter(classified -> classified.file() == null || !server.editorService().isOwnWrite(classified.file()))
                    .ifPresent(classified -> debouncer.offer(classified, now));
        }
        debouncer.poll(now).ifPresent(this::reload);
    }

    List<String> command(Boolean enable) {
        List<String> lines = new ArrayList<>();
        if (enable != null) {
            override = enable;
            if (enable) {
                open();
            } else {
                close();
            }
        }
        lines.add("Talkbox dev file watcher: " + (running() ? "on" : "off") + (override == null ? " (from config)" : " (set by command until the server stops)"));
        if (!configured() && override == null) {
            lines.add("Enable it with \"devMode\": true in config/talkbox/talkbox.json (feature \"" + TOGGLE + "\"), or /talkbox dev watch on");
        }
        for (WatchedRoot root : roots) {
            lines.add("  " + root.kind().label() + ": " + root.folder());
        }
        if (running()) {
            lines.add("  " + reloads + " reload(s) so far" + (lastSummary.isEmpty() ? "" : "; last: " + lastSummary));
        }
        return lines;
    }

    private void open() {
        if (running()) {
            return;
        }
        roots = computeRoots();
        if (roots.isEmpty()) {
            server.platform().log().warn("Talkbox dev watcher has nothing to watch (no game or world folder)");
            return;
        }
        try {
            source = factory != null ? factory.open(roots)
                    : NioFileEventSource.open(roots, server.options().clockMillis(), message -> server.platform().log().warn(message));
            server.platform().log().info("Talkbox dev watcher is watching " + roots.size() + " folder(s) for content changes");
        } catch (IOException | RuntimeException e) {
            source = null;
            server.platform().log().warn("Talkbox dev watcher could not start: " + e.getMessage());
        }
    }

    private void close() {
        FileEventSource current = source;
        source = null;
        debouncer.clear();
        if (current != null) {
            try {
                current.close();
            } catch (RuntimeException e) {
                server.platform().log().warn("Talkbox dev watcher did not close cleanly: " + e.getMessage());
            }
        }
    }

    private List<WatchedRoot> computeRoots() {
        List<WatchedRoot> result = new ArrayList<>();
        PackConfig config = server.config();
        Path game = server.platform().gameDirectory();
        if (game != null && config.features().isEnabled(ContentReloader.GLOBAL_PACKS)) {
            result.add(new WatchedRoot(WatchedRoot.Kind.GLOBAL_PACKS, ContentReloader.globalPacksFolder(game)));
        }
        if (game != null && config.devMode()) {
            result.add(new WatchedRoot(WatchedRoot.Kind.DEV_PACKS, ContentReloader.devPacksFolder(game)));
        }
        Path datapacks = server.platform().worldDatapacksFolder();
        if (datapacks != null) {
            result.add(new WatchedRoot(WatchedRoot.Kind.WORLD_DATAPACKS, datapacks));
        }
        return List.copyOf(result);
    }

    private void reload(ChangeBatch batch) {
        DatapackPatch.Result patch = DatapackPatch.apply(server.datapackJson(), batch, reader);
        ReloadReport report = server.onContentReload(patch.json());
        reloads++;
        lastSummary = batch.describe();
        List<ChatLine> lines = notice(batch, report, patch.notes());
        for (UUID player : server.platform().onlinePlayers()) {
            if (server.platform().hasPermission(player, TalkboxPermission.NOTIFY_DEV) || server.platform().isSingleplayerHost(player)) {
                server.platform().sendChat(player, lines);
            }
        }
    }

    List<ChatLine> notice(ChangeBatch batch, ReloadReport report, List<String> notes) {
        List<ChatLine> lines = new ArrayList<>();
        if (!report.success()) {
            lines.add(ChatLine.of(PREFIX + "Reload after " + batch.describe() + " failed; keeping the previous content: " + report.failure(),
                    ChatLine.Tone.ERROR));
        } else {
            ChatLine.Tone tone = report.errors() > 0 ? ChatLine.Tone.ERROR : report.warnings() > 0 ? ChatLine.Tone.WARNING : ChatLine.Tone.SUCCESS;
            lines.add(ChatLine.of(PREFIX + "Reloaded after " + batch.describe() + ": " + report.loaded() + " file(s), " + report.errors()
                    + " error(s), " + report.warnings() + " warning(s)", tone));
        }
        report.running().lines().forEach(line -> lines.add(ChatLine.of("  " + line, ChatLine.Tone.INFO)));
        List<ContentProblems.Problem> problems = ordered(batch, report.problems());
        if (!problems.isEmpty()) {
            ProblemLocator locator = ProblemLocator.scan(roots, reader);
            int shown = 0;
            for (ContentProblems.Problem problem : problems) {
                if (shown++ >= MAX_PROBLEM_LINES) {
                    break;
                }
                Optional<ProblemLocator.Located> located = locator.locate(problem);
                ChatLine.Tone tone = problem.severity() == ContentProblems.Severity.ERROR ? ChatLine.Tone.ERROR : ChatLine.Tone.WARNING;
                String text = "  " + problem + located.map(where -> " (" + where.display() + ")").orElse("");
                lines.add(new ChatLine(text, tone, located.map(ProblemLocator.Located::clipboard).orElse(null),
                        located.map(where -> "Click to copy " + where.clipboard()).orElse(null)));
            }
            if (problems.size() > MAX_PROBLEM_LINES) {
                lines.add(ChatLine.of("  ... " + (problems.size() - MAX_PROBLEM_LINES) + " more; run /talkbox lint", ChatLine.Tone.INFO));
            }
        }
        for (String note : notes) {
            lines.add(ChatLine.of("  " + note, ChatLine.Tone.WARNING));
        }
        return lines;
    }

    private static List<ContentProblems.Problem> ordered(ChangeBatch batch, List<ContentProblems.Problem> problems) {
        Set<TbId> changed = new HashSet<>();
        for (ContentChange change : batch.files()) {
            changed.add(change.id());
        }
        List<ContentProblems.Problem> first = new ArrayList<>();
        List<ContentProblems.Problem> rest = new ArrayList<>();
        for (ContentProblems.Problem problem : problems) {
            if (problem.severity() == ContentProblems.Severity.INFO) {
                continue;
            }
            (problem.file() != null && changed.contains(problem.file()) ? first : rest).add(problem);
        }
        first.addAll(rest);
        return first;
    }
}
