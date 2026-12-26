package com.craisinlord.talkbox.core.client.editor;

import com.craisinlord.talkbox.core.markup.MarkupDiagnostic;
import com.craisinlord.talkbox.core.markup.MarkupParser;
import com.craisinlord.talkbox.core.net.message.EditorCommand;
import com.craisinlord.talkbox.core.net.message.EditorOpened;
import com.craisinlord.talkbox.core.net.message.EditorResult;
import com.craisinlord.talkbox.core.net.message.EditorSave;
import com.craisinlord.talkbox.core.net.message.ServerboundMessage;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

public final class QuickFixModel {
    public static final long CHECK_DELAY_MS = 400L;
    public static final long REPLY_TIMEOUT_MS = 15_000L;
    public static final long RETRY_MS = 2_000L;
    public static final int MAX_RETRIES = 3;
    private static final String KEY = "talkbox.editor.";

    public enum Action { NONE, SAVE, SAVE_ANYWAY, TAKE_OVER }

    public record Message(String key, String fallback, boolean error, List<String> arguments) {
        public Message {
            arguments = List.copyOf(arguments);
        }

        static Message info(String key, String fallback, Object... arguments) {
            return of(false, key, fallback, arguments);
        }

        static Message error(String key, String fallback, Object... arguments) {
            return of(true, key, fallback, arguments);
        }

        private static Message of(boolean error, String key, String fallback, Object... arguments) {
            return new Message(KEY + key, fallback, error, Arrays.stream(arguments).map(String::valueOf).toList());
        }
    }

    private record Spot(int field, int place) {}

    private final Consumer<ServerboundMessage> sender;
    private final Map<Spot, TextDraft> drafts = new HashMap<>();
    private final Map<Integer, Integer> places = new HashMap<>();
    private EditorOpened opened;
    private int field;
    private int requests;
    private int pending;
    private Spot pendingSpot;
    private String pendingText;
    private boolean pendingWrite;
    private long pendingSince;
    private long checkAt = Long.MAX_VALUE;
    private long retryAt = Long.MAX_VALUE;
    private long now;
    private int retries;
    private EditorSave.Mode queued;
    private ServerboundMessage written;
    private Message message;
    private List<EditorResult.Problem> problems = List.of();
    private boolean canForce;
    private boolean ended;
    private int revision;
    private String checkedText;
    private List<MarkupDiagnostic> markupProblems = List.of();

    public QuickFixModel(EditorOpened opened, Consumer<ServerboundMessage> sender) {
        this.opened = Objects.requireNonNull(opened, "opened");
        this.sender = Objects.requireNonNull(sender, "sender");
        load();
        showStart();
    }

    private void load() {
        for (int f = 0; f < opened.fields().size(); f++) {
            List<EditorOpened.PlaceInfo> infos = opened.fields().get(f).places();
            for (int p = 0; p < infos.size(); p++) {
                String text = infos.get(p).text();
                drafts.computeIfAbsent(new Spot(f, p), spot -> new TextDraft(text)).baseline(text);
            }
        }
        field = Math.max(0, Math.min(field, opened.fields().size() - 1));
        revision++;
    }

    public int editor() {
        return opened.editor();
    }

    public EditorOpened opened() {
        return opened;
    }

    public int revision() {
        return revision;
    }

    public int fieldIndex() {
        return field;
    }

    public int fieldCount() {
        return opened.fields().size();
    }

    public Optional<EditorOpened.Field> field() {
        return opened.fields().isEmpty() ? Optional.empty() : Optional.of(opened.fields().get(field));
    }

    public int placeIndex() {
        return field().map(found -> Math.min(places.getOrDefault(field, 0), Math.max(0, found.places().size() - 1))).orElse(0);
    }

    public Optional<EditorOpened.PlaceInfo> place() {
        return field().filter(found -> !found.places().isEmpty()).map(found -> found.places().get(placeIndex()));
    }

    private Optional<TextDraft> draft() {
        return place().map(found -> drafts.get(new Spot(field, placeIndex())));
    }

    public String text() {
        return draft().map(TextDraft::text).orElse("");
    }

    public void type(String text, long now) {
        String clipped = Localized.clip(plain(text), EditorSave.MAX_TEXT_CHARS);
        draft().filter(found -> editable() && found.type(clipped, now)).ifPresent(found -> {
            checkAt = now + CHECK_DELAY_MS;
            problems = List.of();
            canForce = false;
            message = null;
        });
    }

    private static String plain(String text) {
        StringBuilder out = new StringBuilder(text.length());
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (!Character.isISOControl(c) || c == '\n' || c == '\t') {
                out.append(c);
            }
        }
        return out.toString();
    }

    public void focusChoice(String key) {
        for (int i = 0; i < opened.fields().size(); i++) {
            EditorOpened.Field each = opened.fields().get(i);
            if (each.kind() == EditorOpened.FieldKind.CHOICE && each.key().equals(key)) {
                selectField(i);
                return;
            }
        }
    }

    public void selectField(int index) {
        if (index >= 0 && index < opened.fields().size() && index != field) {
            field = index;
            switched();
        }
    }

    public void moveField(int delta) {
        if (!opened.fields().isEmpty()) {
            selectField(Math.floorMod(field + delta, opened.fields().size()));
        }
    }

    public void nextPlace() {
        field().filter(found -> found.places().size() > 1).ifPresent(found -> {
            places.put(field, (placeIndex() + 1) % found.places().size());
            switched();
        });
    }

    private void switched() {
        problems = List.of();
        canForce = false;
        checkAt = Long.MAX_VALUE;
        revision++;
        showStart();
    }

    private void showStart() {
        message = null;
        Optional<EditorOpened.Field> found = field();
        if (found.isEmpty()) {
            message = Message.error("status.nothing_to_edit", "There is no text to edit here");
        } else if (!found.get().problem().isEmpty()) {
            message = Message.error("problem", "%s", found.get().problem());
        } else if (place().isPresent()) {
            message = placeMessage(place().get());
        }
    }

    private static Message placeMessage(EditorOpened.PlaceInfo place) {
        return switch (place.access()) {
            case LEASED -> Message.error("leased", "%s is editing this file", place.note().isEmpty() ? "?" : place.note());
            case READ_ONLY -> Message.error("read_only", "This file cannot be written: %s", place.note().isEmpty() ? place.source() : place.note());
            case COPY -> Message.info("copy", "This comes from a file that cannot be changed. Saving makes a copy in talkbox/packs/editor");
            case WRITE -> place.note().isEmpty() ? memoryMessage(place.memory()) : Message.info("problem", "%s", place.note());
        };
    }

    private static Message memoryMessage(EditorOpened.Memory memory) {
        return switch (memory) {
            case ID_WRITTEN -> Message.info("memory.id_written", "Saving adds an \"id\", so players who saw the old text are remembered");
            case KEPT_HERE -> Message.info("memory.kept_here", "Other dialogues of this template may treat the text as new");
            case LOST -> Message.info("memory.lost", "Players may see this text as new");
            case KEPT -> null;
        };
    }

    public boolean editable() {
        return !ended && place().map(found -> found.access() == EditorOpened.Access.WRITE || found.access() == EditorOpened.Access.COPY).orElse(false);
    }

    public boolean dirty() {
        return drafts.values().stream().anyMatch(TextDraft::dirty);
    }

    public boolean currentDirty() {
        return draft().map(TextDraft::dirty).orElse(false);
    }

    public boolean waiting() {
        return pending != 0;
    }

    public List<MarkupDiagnostic> markupProblems() {
        String text = text();
        if (!text.equals(checkedText)) {
            markupProblems = MarkupParser.lenient().parse(text).diagnostics();
            checkedText = text;
        }
        return markupProblems;
    }

    public List<EditorResult.Problem> problems() {
        return problems;
    }

    public Optional<Message> message() {
        return Optional.ofNullable(message);
    }

    public Action primary() {
        if (ended || queued != null || retrying() || waiting() && pendingWrite) {
            return Action.NONE;
        }
        if (place().map(found -> found.access() == EditorOpened.Access.LEASED).orElse(false)) {
            return Action.TAKE_OVER;
        }
        return !editable() || !currentDirty() ? Action.NONE : canForce ? Action.SAVE_ANYWAY : Action.SAVE;
    }

    public void runPrimary(long now) {
        switch (primary()) {
            case SAVE -> save(EditorSave.Mode.SAVE, now);
            case SAVE_ANYWAY -> save(EditorSave.Mode.SAVE_ANYWAY, now);
            case TAKE_OVER -> request(EditorCommand.Kind.TAKE_OVER, now);
            case NONE -> {
            }
        }
    }

    private boolean retrying() {
        return retryAt != Long.MAX_VALUE;
    }

    private void save(EditorSave.Mode mode, long now) {
        this.now = now;
        checkAt = Long.MAX_VALUE;
        if (mode != EditorSave.Mode.CHECK && waiting()) {
            queued = mode;
            message = Message.info("saving", "Saving...");
            return;
        }
        if (mode != EditorSave.Mode.CHECK) {
            retries = 0;
        }
        pending = ++requests;
        pendingSpot = new Spot(field, placeIndex());
        pendingText = plain(text());
        pendingWrite = mode != EditorSave.Mode.CHECK;
        pendingSince = now;
        if (pendingWrite) {
            message = Message.info("saving", "Saving...");
        }
        EditorSave save = new EditorSave(opened.editor(), pending, field, placeIndex(), mode, pendingText);
        written = pendingWrite ? save : written;
        sender.accept(save);
    }

    private void retry() {
        retryAt = Long.MAX_VALUE;
        if (ended || waiting()) {
            return;
        }
        pending = ++requests;
        pendingWrite = true;
        pendingSince = now;
        if (written instanceof EditorSave save) {
            pendingSpot = new Spot(save.field(), save.place());
            pendingText = save.text();
            written = new EditorSave(save.editor(), pending, save.field(), save.place(), save.mode(), save.text());
        } else if (written instanceof EditorCommand command) {
            pendingSpot = null;
            written = new EditorCommand(command.editor(), pending, command.kind());
        }
        sender.accept(written);
    }

    public void openPage() {
        sender.accept(new EditorCommand(opened.editor(), ++requests, EditorCommand.Kind.PAGE));
    }

    private void request(EditorCommand.Kind kind, long now) {
        this.now = now;
        pending = ++requests;
        pendingSpot = null;
        pendingWrite = true;
        pendingSince = now;
        retries = 0;
        EditorCommand command = new EditorCommand(opened.editor(), pending, kind);
        written = command;
        sender.accept(command);
    }

    public boolean canUndo() {
        return !ended && (draft().map(TextDraft::canUndo).orElse(false) || opened.canUndo() && !waiting() && !retrying() && !currentDirty());
    }

    public boolean canRedo() {
        return !ended && (draft().map(TextDraft::canRedo).orElse(false) || opened.canRedo() && !waiting() && !retrying() && !currentDirty());
    }

    public void undo(long now) {
        if (draft().map(TextDraft::undo).orElse(false)) {
            retyped(now);
        } else if (canUndo()) {
            request(EditorCommand.Kind.UNDO, now);
        }
    }

    public void redo(long now) {
        if (draft().map(TextDraft::redo).orElse(false)) {
            retyped(now);
        } else if (canRedo()) {
            request(EditorCommand.Kind.REDO, now);
        }
    }

    private void retyped(long now) {
        checkAt = currentDirty() ? now + CHECK_DELAY_MS : Long.MAX_VALUE;
        problems = List.of();
        canForce = false;
        revision++;
    }

    public void tick(long now) {
        this.now = now;
        if (now >= retryAt) {
            retry();
        }
        if (waiting() && now - pendingSince > REPLY_TIMEOUT_MS) {
            pending = 0;
            queued = null;
            message = Message.error("no_answer", "The server did not answer");
        }
        if (now >= checkAt && !waiting() && editable()) {
            if (currentDirty()) {
                save(EditorSave.Mode.CHECK, now);
            }
            checkAt = Long.MAX_VALUE;
        }
    }

    public void refresh(EditorOpened next) {
        if (next.editor() == opened.editor()) {
            opened = next;
            if (pendingWrite && pendingSpot != null && drafts.containsKey(pendingSpot) && saves(next)) {
                drafts.get(pendingSpot).saved(pendingText);
            }
            load();
            if (!ended && message == null) {
                showStart();
            }
        }
    }

    private boolean saves(EditorOpened next) {
        return pendingSpot.field() < next.fields().size() && pendingSpot.place() < next.fields().get(pendingSpot.field()).places().size()
                && next.fields().get(pendingSpot.field()).places().get(pendingSpot.place()).text().equals(pendingText);
    }

    public void accept(EditorResult result) {
        if (result.editor() != opened.editor()) {
            return;
        }
        boolean answer = result.request() != 0 && result.request() == pending;
        if (result.request() != 0 && !answer) {
            return;
        }
        boolean check = answer && !pendingWrite;
        if (answer) {
            pending = 0;
        }
        boolean later = result.status() == EditorResult.Status.TOO_FAST || result.status() == EditorResult.Status.BUSY;
        EditorSave.Mode next = answer ? queued : null;
        if (answer) {
            queued = null;
        }
        if (check && next != null) {
            save(next, now);
            return;
        }
        if (check && later) {
            checkAt = now + RETRY_MS;
            return;
        }
        if (answer && later && written != null && retries < MAX_RETRIES) {
            retries++;
            retryAt = now + RETRY_MS;
            message = Message.info("saving", "Saving...");
            return;
        }
        if (check && result.status() != EditorResult.Status.CHECKED) {
            check = false;
        }
        boolean current = !answer || pendingSpot == null || pendingSpot.equals(new Spot(field, placeIndex())) && text().equals(pendingText);
        if (check) {
            problems = current ? result.problems() : problems;
            return;
        }
        problems = result.status() == EditorResult.Status.SAVED || result.status() == EditorResult.Status.LOAD_ERRORS ? result.problems() : List.of();
        canForce = result.status() == EditorResult.Status.LOAD_ERRORS && current;
        message = describe(result);
        revision++;
        if (result.status() == EditorResult.Status.CLOSED || result.status() == EditorResult.Status.NO_PERMISSION && result.request() == 0
                || result.status() == EditorResult.Status.OFF) {
            ended = true;
        }
    }

    private static Message describe(EditorResult result) {
        String detail = result.detail();
        return switch (result.status()) {
            case SAVED -> result.ended() > 0
                    ? Message.info("saved_ended", "Saved. Conversations: %s updated, %s ended", result.kept() + result.refreshed(), result.ended())
                    : detail.isEmpty() ? Message.info("saved", "Saved") : Message.error("saved_not_loaded", "Saved, but not loaded: %s", detail);
            case UNDONE -> Message.info("undone", "The saved change was undone");
            case REDONE -> Message.info("redone", "The change was made again");
            case LOAD_ERRORS -> Message.error("load_errors", "With this text the file has errors and would not load");
            case CONFLICT -> Message.error("conflict", "%s. The current text is loaded; save again to replace it", detail);
            case READ_ONLY -> Message.error("status.read_only", "This file cannot be written");
            case LEASED -> Message.error("status.leased", "Someone else is editing this file");
            case LEASE_LOST -> Message.error("lease_lost", "%s took over this file. Your text is still here", detail.isEmpty() ? "?" : detail);
            case NO_PERMISSION -> Message.error("status.no_permission", "You may not edit here");
            case NEEDS_POWERFUL -> Message.error("status.needs_powerful", "This changes commands, items or other strong actions, which you may not do");
            case NOT_FOUND -> Message.error("status.not_found", "The text was not found in its file");
            case NOTHING_TO_EDIT -> Message.error("status.nothing_to_edit", "There is no text to edit here");
            case OFF -> Message.error("status.off", "The editor is turned off");
            case TOO_FAST -> Message.error("status.too_fast", "Too fast, try again");
            case BUSY -> Message.error("status.busy", "The server is still working, try again");
            case NOTHING_TO_UNDO -> Message.error("status.nothing_to_undo", "Nothing to undo");
            case CLOSED -> Message.error("status.closed", "The server closed this editor. Copy your text and open it again");
            case IO_ERROR -> Message.error("io_error", "Not saved: %s", detail);
            case CHECKED -> null;
        };
    }

    public static Message refusal(EditorResult result) {
        return describe(result);
    }

    public void close() {
        if (!ended) {
            sender.accept(new EditorCommand(opened.editor(), ++requests, EditorCommand.Kind.CLOSE));
            ended = true;
        }
    }
}
