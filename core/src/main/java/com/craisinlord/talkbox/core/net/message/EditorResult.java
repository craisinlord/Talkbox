package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.List;
import java.util.Objects;

public record EditorResult(int editor, int request, Status status, String detail, List<Problem> problems, int kept, int refreshed, int ended)
        implements ClientboundMessage {
    public static final int MAX_PROBLEMS = 8;
    public static final int MAX_PROBLEM_CHARS = 512;
    private static final int MAX_COUNT = 1_000_000;

    public enum Status {
        CHECKED, SAVED, UNDONE, REDONE, LOAD_ERRORS, CONFLICT, READ_ONLY, LEASED, NO_PERMISSION, NEEDS_POWERFUL, NOT_FOUND, NOTHING_TO_EDIT, OFF,
        TOO_FAST, BUSY, IO_ERROR, NOTHING_TO_UNDO, CLOSED, LEASE_LOST
    }

    public record Problem(boolean error, String text) {
        public Problem {
            text = EditorOpened.clip(text, MAX_PROBLEM_CHARS);
        }
    }

    public EditorResult {
        Objects.requireNonNull(status, "status");
        detail = EditorOpened.clip(detail, EditorOpened.MAX_NOTE_CHARS);
        problems = problems.size() <= MAX_PROBLEMS ? List.copyOf(problems) : List.copyOf(problems.subList(0, MAX_PROBLEMS));
        kept = Math.max(0, Math.min(MAX_COUNT, kept));
        refreshed = Math.max(0, Math.min(MAX_COUNT, refreshed));
        ended = Math.max(0, Math.min(MAX_COUNT, ended));
        if (editor < 0 || request < 0) {
            throw new IllegalArgumentException("editor " + editor + ", request " + request);
        }
    }

    public static EditorResult of(int editor, int request, Status status, String detail) {
        return new EditorResult(editor, request, status, detail, List.of(), 0, 0, 0);
    }

    public static EditorResult read(ByteReader in) throws MalformedMessageException {
        return new EditorResult(in.readUnsignedVarInt(Integer.MAX_VALUE), in.readUnsignedVarInt(Integer.MAX_VALUE), in.readEnum(Status.class),
                in.readString(EditorOpened.MAX_NOTE_CHARS),
                in.readList(MAX_PROBLEMS, i -> new Problem(i.readBoolean(), i.readString(MAX_PROBLEM_CHARS))),
                in.readUnsignedVarInt(MAX_COUNT), in.readUnsignedVarInt(MAX_COUNT), in.readUnsignedVarInt(MAX_COUNT));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUnsignedVarInt(editor, Integer.MAX_VALUE);
        out.writeUnsignedVarInt(request, Integer.MAX_VALUE);
        out.writeEnum(status);
        out.writeString(detail, EditorOpened.MAX_NOTE_CHARS);
        out.writeList(problems, MAX_PROBLEMS, (o, problem) -> o.writeBoolean(problem.error()).writeString(problem.text(), MAX_PROBLEM_CHARS));
        out.writeUnsignedVarInt(kept, MAX_COUNT);
        out.writeUnsignedVarInt(refreshed, MAX_COUNT);
        out.writeUnsignedVarInt(ended, MAX_COUNT);
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onEditorResult(this);
    }
}
