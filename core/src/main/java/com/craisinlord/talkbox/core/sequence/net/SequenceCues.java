package com.craisinlord.talkbox.core.sequence.net;

import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.BinaryOperator;

public record SequenceCues(UUID runId, List<Cue> cues) implements SequencePayload {
    public SequenceCues {
        Objects.requireNonNull(runId, "runId");
        cues = List.copyOf(cues);
        if (cues.size() > SequenceNetLimits.MAX_CUES_PER_BATCH) {
            throw new IllegalArgumentException("At most " + SequenceNetLimits.MAX_CUES_PER_BATCH + " cues per batch");
        }
    }

    public SequenceCues localized(BinaryOperator<String> translator) {
        return new SequenceCues(runId, cues.stream().map(cue -> cue.localized(translator)).toList());
    }

    public static List<SequenceCues> batches(UUID runId, List<Cue> cues) {
        List<SequenceCues> result = new ArrayList<>();
        List<Cue> current = new ArrayList<>();
        int bytes = 0;
        for (Cue cue : cues) {
            ByteWriter probe = new ByteWriter();
            cue.write(probe);
            int size = probe.size();
            if (!current.isEmpty() && (current.size() >= SequenceNetLimits.MAX_CUES_PER_BATCH
                    || bytes + size > SequenceNetLimits.MAX_BATCH_BYTES)) {
                result.add(new SequenceCues(runId, current));
                current = new ArrayList<>();
                bytes = 0;
            }
            current.add(cue);
            bytes += size;
        }
        if (!current.isEmpty()) {
            result.add(new SequenceCues(runId, current));
        }
        return result;
    }

    public static SequenceCues read(ByteReader in) throws MalformedMessageException {
        return new SequenceCues(in.readUuid(), in.readList(SequenceNetLimits.MAX_CUES_PER_BATCH, Cue::read));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(runId);
        out.writeList(cues, SequenceNetLimits.MAX_CUES_PER_BATCH, (o, cue) -> cue.write(o));
    }
}
