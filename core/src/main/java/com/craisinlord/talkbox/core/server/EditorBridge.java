package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.ContentProblems;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.authoring.watch.DatapackPatch;
import com.craisinlord.talkbox.core.config.PackConfig;
import com.craisinlord.talkbox.core.config.SyncedServerSettings;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.editor.locate.ContentLocator;
import com.craisinlord.talkbox.core.editor.locate.ContentSnapshot;
import com.craisinlord.talkbox.core.editor.locate.NodeSlots;
import com.craisinlord.talkbox.core.editor.locate.TextSlot;
import com.craisinlord.talkbox.core.editor.server.EditorFileException;
import com.craisinlord.talkbox.core.editor.server.EditorFiles;
import com.craisinlord.talkbox.core.editor.server.EditorLeases;
import com.craisinlord.talkbox.core.editor.server.EditorSources;
import com.craisinlord.talkbox.core.editor.server.EditorValidator;
import com.craisinlord.talkbox.core.editor.server.EditorWork;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.net.message.EditorCommand;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.net.message.EditorResult;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.core.net.message.SyncSettings;
import com.craisinlord.talkbox.core.permission.TalkboxPermission;
import com.craisinlord.talkbox.core.platform.ChatLine;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.SessionCursor;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

final class EditorBridge implements ServerService, EditorWorker.Host<EditorBridge.Editing> {
    static final int CHECK_TICKS = 100;
    static final long SAVE_INTERVAL_MILLIS = 1_000L;
    static final long INLINE_INTERVAL_MILLIS = 2_000L;
    static final long OPEN_INTERVAL_MILLIS = 500L;

    static final class Editing {
        final int id;
        final UUID player;
        final TbId dialogue;
        final String node;
        final String line;
        final EditorUndo undo = new EditorUndo();
        List<EditorOpenedBuilder.Entry> entries = List.of();
        ContentLocator locator;
        final Set<EditorWork.Spot> hidden = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean open;
        boolean busy;
        long lastSave = Long.MIN_VALUE / 2;

        Editing(int id, UUID player, TbId dialogue, String node, String line) {
            this.id = id;
            this.player = player;
            this.dialogue = dialogue;
            this.node = node;
            this.line = line;
        }
    }

    private final TalkboxServer server;
    private final EditorService service;
    private final EditorWorker<Editing> worker;
    private final EditorOpenedBuilder builder;
    private final Map<UUID, Editing> editing = new HashMap<>();
    private final Map<UUID, SessionCursor> lastShown = new HashMap<>();
    private final Map<UUID, Boolean> told = new HashMap<>();
    private final Map<UUID, Long> lastOpen = new HashMap<>();
    private final Map<UUID, Long> lastLoad = new HashMap<>();
    private final EditorLeases leases = new EditorLeases();
    private int nextId;
    private int generation;
    private EditorResult.Status refusal;

    EditorBridge(TalkboxServer server, EditorService service) {
        this.server = server;
        this.service = service;
        this.worker = new EditorWorker<>(server, service::loadsInline, this);
        this.builder = new EditorOpenedBuilder(server, service, leases);
    }

    void beforeWork(Runnable step) {
        worker.beforeWork(step);
    }

    @Override
    public String serviceName() {
        return "editor";
    }

    boolean allowed(UUID player) {
        PackConfig.EditorRules.Access access = server.config().editor().enabled();
        if (access == PackConfig.EditorRules.Access.OFF || server.platform().gameDirectory() == null) {
            return false;
        }
        if (server.platform().isSingleplayerHost(player)) {
            return true;
        }
        return access == PackConfig.EditorRules.Access.ON && server.platform().hasPermission(player, TalkboxPermission.EDITOR);
    }

    private boolean mayPowerful(UUID player) {
        return server.platform().isSingleplayerHost(player)
                || server.config().editor().allowPowerful() && server.platform().hasPermission(player, TalkboxPermission.EDITOR_POWERFUL);
    }

    private boolean mayTakeOver(UUID player) {
        return server.platform().isSingleplayerHost(player) || server.platform().hasPermission(player, TalkboxPermission.EDITOR_TAKEOVER);
    }

    SyncedServerSettings settings(UUID player) {
        boolean allowed = allowed(player);
        told.put(player, allowed);
        return server.config().syncedSettings().withEditor(allowed);
    }

    void shown(UUID player, SessionCursor cursor, ConversationEffect effect) {
        boolean text = effect instanceof ConversationEffect.ShowLine || effect instanceof ConversationEffect.ShowChoices
                || effect instanceof ConversationEffect.RequestHandIn || effect instanceof ConversationEffect.RequestInput;
        if (text && cursor.dialogue() != null && cursor.node() != null) {
            lastShown.put(player, cursor);
        }
    }

    void openRequested(UUID player) {
        refusal = null;
        openCurrent(player);
        if (refusal != null) {
            server.outbound().send(player, EditorResult.of(0, 0, refusal, ""));
        }
    }

    List<String> openCurrent(UUID player) {
        Optional<ConversationSession> session = server.sessions().manager().session(player).filter(ConversationSession::isActive);
        SessionCursor cursor = session.isPresent() ? session.get().cursor() : lastShown.getOrDefault(player, SessionCursor.NONE);
        return open(player, cursor.dialogue(), cursor.node(), cursor.line());
    }

    List<String> openNode(UUID player, TbId dialogue, String node) {
        return open(player, dialogue, node, null);
    }

    private List<String> open(UUID player, TbId dialogue, String node, String line) {
        if (!server.isReady(player)) {
            return List.of();
        }
        if (!allowed(player)) {
            boolean off = server.config().editor().enabled() == PackConfig.EditorRules.Access.OFF;
            return refuse(off ? EditorResult.Status.OFF : EditorResult.Status.NO_PERMISSION, "The editor is not available to you here");
        }
        if (dialogue == null || node == null || slots(dialogue, node, line).isEmpty()) {
            return refuse(EditorResult.Status.NOTHING_TO_EDIT, "There is no text to edit here");
        }
        if (opensTooFast(player)) {
            return refuse(EditorResult.Status.TOO_FAST, "Too fast, try again");
        }
        Editing before = editing.get(player);
        if (before != null && before.busy) {
            return refuse(EditorResult.Status.BUSY, "The editor is still working");
        }
        close(player);
        Editing made = new Editing(nextId = nextId == Integer.MAX_VALUE ? 1 : nextId + 1, player, dialogue, node, line);
        editing.put(player, made);
        rebuild(made, slots(dialogue, node, line), 0, null, true);
        return List.of();
    }

    private boolean opensTooFast(UUID player) {
        Long last = lastOpen.get(player);
        if (last != null && now() - last < OPEN_INTERVAL_MILLIS || loadsTooFast(player)) {
            return true;
        }
        lastOpen.put(player, now());
        return false;
    }

    private boolean loadsTooFast(UUID player) {
        if (!service.loadsInline()) {
            return false;
        }
        Long last = lastLoad.get(player);
        if (last != null && now() - last < INLINE_INTERVAL_MILLIS) {
            return true;
        }
        lastLoad.put(player, now());
        return false;
    }

    private List<String> refuse(EditorResult.Status status, String text) {
        refusal = status;
        return List.of(text);
    }

    private List<TextSlot> slots(TbId dialogue, String node, String line) {
        Optional<DialogueDefinition> definition = server.content().content().dialogue(dialogue);
        Optional<Node> found = definition.flatMap(d -> d.node(node));
        if (found.isEmpty()) {
            return List.of();
        }
        List<TextSlot> slots = NodeSlots.of(definition.get(), found.get());
        if (found.get() instanceof Node.Lines && line != null) {
            slots = slots.stream().filter(slot -> slot.key().equals(line)).toList();
        }
        return slots.size() <= EditorOpened.MAX_FIELDS ? slots : slots.subList(0, EditorOpened.MAX_FIELDS);
    }

    private void rebuild(Editing made, List<TextSlot> slots, int request, EditorResult after) {
        rebuild(made, slots, request, after, true);
    }

    private void rebuild(Editing made, List<TextSlot> slots, int request, EditorResult after, boolean mayReload) {
        EditorSources sources = service.sources();
        Supplier<ContentSnapshot> load = service.snapshot();
        made.busy = true;
        worker.work(made, () -> EditorWork.open(new ContentLocator(load.get()), sources, slots),
                located -> opened(made, located, request, after, mayReload), request);
    }

    private void opened(Editing made, EditorWork.Opened located, int request, EditorResult after, boolean mayReload) {
        ContentKey key = ContentKey.dialogue(made.dialogue);
        boolean same = server.content().content().fingerprint(key).equals(located.snapshot().content().fingerprint(key));
        if (!same) {
            changedOnDisk(made, located.snapshot(), request, after, mayReload);
            return;
        }
        DialogueDefinition dialogue = server.content().content().dialogue(made.dialogue).orElse(null);
        Node node = dialogue == null ? null : dialogue.node(made.node).orElse(null);
        made.entries = builder.entries(made.player, dialogue, node, located.found());
        made.locator = located.locator();
        made.hidden.clear();
        boolean refresh = made.open;
        made.open = true;
        List<EditorOpened.Field> fields = builder.fields(made.player, made.dialogue, made.entries, made.hidden, now());
        if (!server.outbound().send(made.player,
                new EditorOpened(made.id, refresh, made.dialogue, made.node, fields, made.undo.canUndo(), made.undo.canRedo()))) {
            close(made.player);
            server.outbound().send(made.player, EditorResult.of(refresh ? made.id : 0, 0, EditorResult.Status.IO_ERROR, "The texts could not be sent"));
            return;
        }
        if (after != null) {
            server.outbound().send(made.player, after);
        }
    }

    private void changedOnDisk(Editing made, ContentSnapshot disk, int request, EditorResult after, boolean mayReload) {
        boolean loads = disk.content().dialogue(made.dialogue).isPresent();
        if (!loads || !mayReload || !mayReload(made.player)) {
            fail(made, EditorResult.Status.IO_ERROR, "The files of " + made.dialogue + (loads
                    ? " changed since Talkbox loaded them; run /talkbox reload first" : " changed and would not load; see /talkbox lint after a reload"),
                    after);
            return;
        }
        List<TextSlot> before = currentSlots(made);
        ReloadReport report = server.onContentReload(server.datapackJson());
        if (!report.success()) {
            fail(made, EditorResult.Status.IO_ERROR, report.failure(), after);
            return;
        }
        if (editing.get(made.player) != made) {
            return;
        }
        List<TextSlot> slots = made.open ? reslot(made, before) : slotsToOpen(made);
        if (slots.isEmpty()) {
            fail(made, EditorResult.Status.NOTHING_TO_EDIT, "", after);
            return;
        }
        rebuild(made, slots, request, after, false);
    }

    private boolean mayReload(UUID player) {
        return server.platform().isSingleplayerHost(player) || server.platform().hasPermission(player, TalkboxPermission.COMMAND_RELOAD);
    }

    private List<TextSlot> slotsToOpen(Editing made) {
        List<TextSlot> slots = slots(made.dialogue, made.node, made.line);
        if (!slots.isEmpty()) {
            return slots;
        }
        SessionCursor cursor = server.sessions().manager().session(made.player).filter(ConversationSession::isActive)
                .map(ConversationSession::cursor).orElse(SessionCursor.NONE);
        return made.dialogue.equals(cursor.dialogue()) && made.node.equals(cursor.node()) ? slots(made.dialogue, made.node, cursor.line()) : List.of();
    }

    private void fail(Editing made, EditorResult.Status status, String detail, EditorResult after) {
        if (after != null) {
            server.outbound().send(made.player, after);
        }
        server.outbound().send(made.player, EditorResult.of(made.open ? made.id : 0, 0, status, detail));
        if (!made.open) {
            close(made.player);
        }
    }

    void save(UUID player, EditorSave message) {
        Editing open = editing.get(player);
        EditorResult.Status refused = refused(open, player, message.editor());
        if (refused == null && message.writes() && now() - open.lastSave < SAVE_INTERVAL_MILLIS) {
            refused = EditorResult.Status.TOO_FAST;
        }
        if (refused == null && !message.writes() && loadsTooFast(player)) {
            refused = EditorResult.Status.TOO_FAST;
        }
        EditorWork.Spot spot = null;
        EditorOpenedBuilder.Entry entry = null;
        if (refused == null) {
            entry = message.field() < open.entries.size() ? open.entries.get(message.field()) : null;
            spot = entry != null && message.place() < entry.found().spots().size() ? entry.found().spots().get(message.place()) : null;
            refused = spot == null ? EditorResult.Status.NOT_FOUND
                    : !spot.access().writable() || open.hidden.contains(spot) ? EditorResult.Status.READ_ONLY
                    : !leases.acquire(spot.place().file(), player, now()) ? EditorResult.Status.LEASED : null;
        }
        if (refused != null) {
            server.outbound().send(player, EditorResult.of(message.editor(), message.request(), refused, ""));
            return;
        }
        if (message.writes()) {
            open.lastSave = now();
        }
        EditorWork.Spot chosen = spot;
        TextSlot slot = entry.slot();
        ContentLocator known = open.locator;
        Supplier<ContentSnapshot> load = service.snapshot();
        Supplier<ContentLocator> locator = message.writes() ? () -> new ContentLocator(load.get()) : () -> known;
        EditorSources sources = service.sources();
        EditorValidator validator = service.validator();
        int started = generation;
        open.busy = true;
        worker.work(open, () -> EditorWork.prepare(locator.get(), sources, validator, slot, chosen, message.text()),
                prepared -> saved(open, message, slot, chosen, prepared, started), message.request());
    }

    private void saved(Editing open, EditorSave message, TextSlot slot, EditorWork.Spot spot, EditorWork.Prepared prepared, int started) {
        if (started != generation) {
            server.outbound().send(open.player, EditorResult.of(open.id, message.request(), EditorResult.Status.BUSY, ""));
            return;
        }
        if (!prepared.ready()) {
            EditorResult result = EditorResult.of(open.id, message.request(),
                    prepared.conflict() ? EditorResult.Status.CONFLICT : EditorResult.Status.IO_ERROR, prepared.problem());
            if (prepared.conflict()) {
                rebuild(open, currentSlots(open), message.request(), result);
            } else {
                server.outbound().send(open.player, result);
            }
            return;
        }
        EditorValidator.Verdict verdict = prepared.verdict();
        EditorResult.Status refused = verdict.powerful() && !mayPowerful(open.player) ? EditorResult.Status.NEEDS_POWERFUL
                : !leases.holds(spot.place().file(), open.player, now()) ? EditorResult.Status.LEASED
                : verdict.hasErrors() && message.mode() == EditorSave.Mode.SAVE ? EditorResult.Status.LOAD_ERRORS
                : message.mode() == EditorSave.Mode.CHECK ? EditorResult.Status.CHECKED : null;
        if (refused != null) {
            server.outbound().send(open.player, new EditorResult(open.id, message.request(), refused, "", problems(verdict), 0, 0, 0));
            return;
        }
        if (prepared.after().equals(prepared.original())) {
            server.outbound().send(open.player, EditorResult.of(open.id, message.request(), EditorResult.Status.SAVED, ""));
            return;
        }
        List<TextSlot> order = currentSlots(open);
        EditorUndo.Step step = new EditorUndo.Step(prepared.target(), prepared.datapack(), prepared.before(), prepared.after(), prepared.revision(), null);
        Optional<EditorUndo.Step> done = write(open, message.request(), step, "saved " + slot);
        if (done.isEmpty()) {
            return;
        }
        open.undo.saved(done.get());
        if (spot.access().copy()) {
            service.copies().copied(prepared.target().key(), spot.place().source(), prepared.original());
        }
        applied(open, order, message.request(), EditorResult.Status.SAVED, done.get(), problems(verdict));
    }

    void command(UUID player, EditorCommand message) {
        Editing open = editing.get(player);
        if (message.kind() == EditorCommand.Kind.CLOSE) {
            if (open != null && open.id == message.editor()) {
                close(player);
            }
            return;
        }
        if (message.kind() == EditorCommand.Kind.PAGE) {
            if (!opensTooFast(player)) {
                page(player);
            }
            return;
        }
        EditorResult.Status refused = refused(open, player, message.editor());
        if (refused == null && message.kind() == EditorCommand.Kind.TAKE_OVER && !mayTakeOver(player)) {
            refused = EditorResult.Status.NO_PERMISSION;
        }
        boolean writes = message.kind() == EditorCommand.Kind.UNDO || message.kind() == EditorCommand.Kind.REDO;
        if (refused == null && (writes ? now() - open.lastSave < SAVE_INTERVAL_MILLIS : loadsTooFast(player))) {
            refused = EditorResult.Status.TOO_FAST;
        }
        if (refused != null) {
            server.outbound().send(player, EditorResult.of(message.editor(), message.request(), refused, ""));
            return;
        }
        if (writes) {
            open.lastSave = now();
        }
        switch (message.kind()) {
            case UNDO -> revert(open, message.request(), true);
            case REDO -> revert(open, message.request(), false);
            case TAKE_OVER -> takeOver(open, message.request());
            default -> rebuild(open, currentSlots(open), message.request(), null);
        }
    }

    private void page(UUID player) {
        List<ChatLine> problems = server.openEditorPage(player).stream().map(line -> ChatLine.of("[Talkbox] " + line, ChatLine.Tone.ERROR)).toList();
        if (!problems.isEmpty()) {
            server.platform().sendChat(player, problems);
        }
    }

    private void takeOver(Editing open, int request) {
        for (EditorOpenedBuilder.Entry entry : open.entries) {
            for (EditorWork.Spot spot : entry.found().spots()) {
                leases.takeOver(spot.place().file(), open.player, now()).ifPresent(other -> {
                    Editing theirs = editing.get(other);
                    server.outbound().send(other, EditorResult.of(theirs == null ? 0 : theirs.id, 0, EditorResult.Status.LEASE_LOST,
                            server.platform().playerName(open.player).orElse("")));
                });
            }
        }
        rebuild(open, currentSlots(open), request, null);
    }

    private void revert(Editing open, int request, boolean undo) {
        Optional<EditorUndo.Step> next = undo ? open.undo.undo() : open.undo.redo();
        if (next.isEmpty()) {
            server.outbound().send(open.player, EditorResult.of(open.id, request, EditorResult.Status.NOTHING_TO_UNDO, ""));
            return;
        }
        EditorUndo.Step step = next.get();
        if (!leases.acquire(step.target().key(), open.player, now())) {
            server.outbound().send(open.player, EditorResult.of(open.id, request, EditorResult.Status.LEASED, ""));
            return;
        }
        Supplier<ContentSnapshot> load = service.snapshot();
        EditorValidator validator = service.validator();
        int started = generation;
        open.busy = true;
        worker.work(open, () -> validator.check(load.get(), step.target().source(), step.target().key(), step.after()), verdict -> {
            if (started != generation) {
                server.outbound().send(open.player, EditorResult.of(open.id, request, EditorResult.Status.BUSY, ""));
                return;
            }
            if (verdict.powerful() && !mayPowerful(open.player)) {
                server.outbound().send(open.player, EditorResult.of(open.id, request, EditorResult.Status.NEEDS_POWERFUL, ""));
                return;
            }
            List<TextSlot> order = currentSlots(open);
            write(open, request, step, undo ? "undid a change" : "redid a change").ifPresent(done -> {
                if (undo) {
                    open.undo.undone(done);
                } else {
                    open.undo.redone(done);
                }
                applied(open, order, request, undo ? EditorResult.Status.UNDONE : EditorResult.Status.REDONE, done, problems(verdict));
            });
        }, request);
    }

    private Optional<EditorUndo.Step> write(Editing open, int request, EditorUndo.Step step, String what) {
        String name = server.platform().playerName(open.player).orElse("unknown");
        EditorFiles.Target target = step.target();
        String revision;
        try {
            if (step.after() == null) {
                service.files().delete(target, step.revisionBefore(), name, System.currentTimeMillis());
                revision = EditorFiles.ABSENT;
            } else {
                revision = service.files().write(target, step.after(), step.revisionBefore(), name, System.currentTimeMillis());
            }
        } catch (EditorFileException e) {
            EditorResult result = EditorResult.of(open.id, request, e.isConflict() ? EditorResult.Status.CONFLICT : EditorResult.Status.IO_ERROR,
                    e.getMessage());
            if (e.isConflict()) {
                open.undo.clear();
                rebuild(open, currentSlots(open), request, result);
            } else {
                server.outbound().send(open.player, result);
            }
            return Optional.empty();
        }
        EditorUndo.Step done = new EditorUndo.Step(target, step.datapack(), step.before(), step.after(), step.revisionBefore(), revision);
        service.changed(open.player, name, what, target, step.revisionBefore(), revision);
        return Optional.of(done);
    }

    private void applied(Editing open, List<TextSlot> order, int request, EditorResult.Status status, EditorUndo.Step step,
            List<EditorResult.Problem> problems) {
        Map<String, Map<TbId, String>> json = server.datapackJson();
        if (step.datapack()) {
            json = DatapackPatch.with(json, Collections.singletonMap(step.target().key(), step.after()));
        }
        ReloadReport report = service.reload(json);
        RunningContent.Counts counts = report.running().conversations();
        EditorResult result = new EditorResult(open.id, request, status, report.success() ? "" : report.failure(), problems,
                counts.kept(), counts.refreshed(), counts.ended());
        if (editing.get(open.player) != open) {
            return;
        }
        rebuild(open, reslot(open, order), request, result);
    }

    private List<TextSlot> currentSlots(Editing open) {
        return open.entries.stream().map(EditorOpenedBuilder.Entry::slot).toList();
    }

    private List<TextSlot> reslot(Editing open, List<TextSlot> before) {
        Optional<DialogueDefinition> dialogue = server.content().content().dialogue(open.dialogue);
        Optional<Node> node = dialogue.flatMap(found -> found.node(open.node));
        Optional<DialogueDefinition> old = open.locator == null ? Optional.empty() : open.locator.snapshot().content().dialogue(open.dialogue);
        Optional<Node> oldNode = old.flatMap(found -> found.node(open.node));
        if (node.isEmpty() || oldNode.isEmpty()) {
            return before;
        }
        List<TextSlot> was = NodeSlots.of(old.get(), oldNode.get());
        List<TextSlot> now = NodeSlots.of(dialogue.get(), node.get());
        List<TextSlot> result = new ArrayList<>();
        for (TextSlot slot : before) {
            int index = was.indexOf(slot);
            result.add(now.contains(slot) || index < 0 || was.size() != now.size() ? slot : now.get(index));
        }
        return result;
    }

    private EditorResult.Status refused(Editing open, UUID player, int id) {
        if (!allowed(player)) {
            if (open != null) {
                close(player);
            }
            return EditorResult.Status.NO_PERMISSION;
        }
        return open == null || open.id != id || !open.open ? EditorResult.Status.CLOSED : open.busy ? EditorResult.Status.BUSY : null;
    }

    private static List<EditorResult.Problem> problems(EditorValidator.Verdict verdict) {
        return verdict.added().stream().sorted((a, b) -> a.severity().compareTo(b.severity())).limit(EditorResult.MAX_PROBLEMS)
                .map(problem -> new EditorResult.Problem(problem.severity() == ContentProblems.Severity.ERROR, problem.toString())).toList();
    }

    @Override
    public void released(Editing open) {
        open.busy = false;
    }

    @Override
    public boolean continues(Editing open, int request) {
        if (editing.get(open.player) != open || !server.isStarted()) {
            return false;
        }
        if (!allowed(open.player)) {
            close(open.player);
            server.outbound().send(open.player, EditorResult.of(open.id, request, EditorResult.Status.NO_PERMISSION, ""));
            return false;
        }
        return true;
    }

    @Override
    public void broken(Editing open, int request) {
        server.outbound().send(open.player, EditorResult.of(open.open ? open.id : 0, request, EditorResult.Status.IO_ERROR,
                "Something went wrong; see the server log"));
        if (!open.open) {
            close(open.player);
        }
    }

    private long now() {
        return server.options().clockMillis().getAsLong();
    }

    private void close(UUID player) {
        editing.remove(player);
        leases.release(player);
    }

    void tick() {
        for (UUID player : new ArrayList<>(told.keySet())) {
            boolean allowed = allowed(player);
            Boolean before = told.get(player);
            if (before != null && before != allowed) {
                server.outbound().send(player, new SyncSettings(settings(player).toJson().toString()));
            }
            Editing open = editing.get(player);
            if (open != null && !allowed) {
                close(player);
                server.outbound().send(player, EditorResult.of(open.id, 0, EditorResult.Status.NO_PERMISSION, ""));
            }
        }
    }

    @Override
    public void contentReloaded(ContentSet content) {
        generation++;
    }

    @Override
    public void playerLeft(UUID player) {
        close(player);
        lastShown.remove(player);
        told.remove(player);
        lastOpen.remove(player);
        lastLoad.remove(player);
    }

    @Override
    public void stop() {
        editing.clear();
        leases.clear();
        lastShown.clear();
        told.clear();
        lastOpen.clear();
        lastLoad.clear();
        worker.stop();
    }
}
