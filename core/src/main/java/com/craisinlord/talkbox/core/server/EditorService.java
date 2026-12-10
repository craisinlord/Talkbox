package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.addon.AddonTypes;
import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.AssetFiles;
import com.craisinlord.talkbox.core.authoring.watch.DatapackPatch;
import com.craisinlord.talkbox.core.bootstrap.TalkboxBootstrap;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.editor.server.EditorAudit;
import com.craisinlord.talkbox.core.editor.server.EditorCopies;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorHistory;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.editor.server.EditorValidator;
import com.craisinlord.talkbox.core.editor.web.EditorWorkspace;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.load.LoadMemo;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.registry.Registry;
import com.craisinlord.talkbox.core.registry.TalkboxRegistries;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

final class EditorService implements ServerService {
    static final String FOLDER = "editor";

    private final TalkboxServer server;
    private EditorFiles files;
    private EditorAudit audit;
    private EditorCopies copies;
    private boolean applying;
    private BooleanSupplier inline = EditorService::hasAddons;

    EditorService(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "editor files";
    }

    void runInlineWhen(BooleanSupplier condition) {
        inline = condition;
    }

    boolean loadsInline() {
        return inline.getAsBoolean();
    }

    boolean isOwnWrite(Path path) {
        return files != null && files.isOwnWrite(path);
    }

    EditorFiles files() {
        if (files == null) {
            PackConfig.EditorRules rules = server.config().editor();
            files = new EditorFiles(new EditorHistory(folder(), rules.historyPerFile()), rules.maxFileBytes(), server.options().clockMillis());
        }
        return files;
    }

    EditorCopies copies() {
        if (copies == null) {
            copies = new EditorCopies(folder(), message -> server.platform().log().warn(message));
        }
        return copies;
    }

    EditorSources sources() {
        return new EditorSources(server.platform().gameDirectory(), server.platform().worldDatapacksFolder(),
                server.config().features().isEnabled(ContentReloader.GLOBAL_PACKS), files(),
                key -> server.platform().datapackOf(key.category(), key.id()));
    }

    Supplier<ContentSnapshot> snapshot() {
        Map<String, Map<TbId, String>> json = server.datapackJson();
        PackConfig config = server.config();
        Path game = server.platform().gameDirectory();
        return () -> ContentSnapshot.load(ContentReloader.sources(json, config, game, new ContentProblems()), TalkboxBootstrap.contentLoader(config),
                AssetFiles.Found.NONE, memo());
    }

    private static LoadMemo memo() {
        LoadMemo shared = TalkboxBootstrap.contentMemo();
        return shared == LoadMemo.NONE ? new LoadMemo() : shared;
    }

    EditorValidator validator() {
        PackConfig config = server.config();
        return new EditorValidator(() -> TalkboxBootstrap.contentLoader(config));
    }

    ReloadReport pageSaved(UUID player, String name, List<EditorWorkspace.Written> written) {
        Map<ContentKey, String> datapackFiles = new LinkedHashMap<>();
        for (EditorWorkspace.Written file : written) {
            ContentKey key = file.target().key();
            if (file.datapack() && file.after() != null) {
                datapackFiles.put(key, file.after());
            }
            if (file.copiedFrom() != null) {
                copies().copied(key, file.copiedFrom(), file.original());
            }
            changed(player, name, "page saved", file.target(), file.revisionBefore(), file.revision());
        }
        return reload(DatapackPatch.with(server.datapackJson(), datapackFiles));
    }

    void assetsSaved(UUID player, String name, List<EditorWorkspace.Written> written) {
        for (EditorWorkspace.Written file : written) {
            if (file.copiedFrom() != null) {
                copies().copied(file.target().key(), file.copiedFrom(), file.original());
            }
            changed(player, name, "page saved", file.target(), file.revisionBefore(), file.revision());
        }
    }

    ReloadReport reload(Map<String, Map<TbId, String>> json) {
        ReloadReport report;
        applying = true;
        try {
            report = server.onContentReload(json);
        } finally {
            applying = false;
        }
        if (!report.success()) {
            files().forgetOwnWrites();
        }
        return report;
    }

    void changed(UUID player, String name, String what, EditorFiles.Target target, String before, String after) {
        log(player, name, what, target, before, after);
        tell(player, name, target.key());
    }

    private void log(UUID player, String name, String what, EditorFiles.Target target, String before, String after) {
        String line = EditorAudit.line(System.currentTimeMillis(), player, name, what, target.key(), target.source(), before, after, "");
        server.platform().log().info("Talkbox editor: " + line);
        try {
            audit().append(line);
        } catch (IOException e) {
            server.platform().log().warn("Talkbox editor could not write its audit log: " + e.getMessage());
        }
    }

    private void tell(UUID author, String name, ContentKey key) {
        List<ChatLine> lines = List.of(ChatLine.of("[Talkbox] " + name + " changed " + key, ChatLine.Tone.INFO));
        for (UUID player : server.platform().onlinePlayers()) {
            if (!player.equals(author) && server.platform().hasPermission(player, TalkboxPermission.NOTIFY_DEV)) {
                server.platform().sendChat(player, lines);
            }
        }
    }

    private EditorAudit audit() {
        if (audit == null) {
            audit = new EditorAudit(folder());
        }
        return audit;
    }

    private Path folder() {
        return server.platform().gameDirectory().resolve("talkbox").resolve(FOLDER);
    }

    private static boolean hasAddons() {
        List<Registry<?>> registries = new ArrayList<>(AddonTypes.all());
        registries.add(TalkboxRegistries.ACTIONS);
        registries.add(TalkboxRegistries.CONDITIONS);
        for (Registry<?> registry : registries) {
            Set<TbId> ids = registry.ids();
            if (ids.stream().anyMatch(id -> !id.namespace().equals(TbId.DEFAULT_NAMESPACE))) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void contentReloaded(ContentSet content) {
        if (!applying && files != null) {
            files.forgetOwnWrites();
        }
    }

    @Override
    public void stop() {
        files = null;
        audit = null;
        copies = null;
    }
}
