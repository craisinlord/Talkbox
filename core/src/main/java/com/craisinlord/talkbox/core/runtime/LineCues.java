package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.TextCue;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

final class LineCues {
    static final LineCues NONE = new LineCues(-1, null, List.of(), List.of());

    private final List<String> ran;
    private final BitSet done = new BitSet();
    private long seq;
    private TbId speaker;
    private List<TextCue> cues = List.of();

    LineCues(long seq, TbId speaker, List<TextCue> cues, List<String> ran) {
        this.ran = new ArrayList<>(ran);
        replace(seq, speaker, cues);
    }

    static List<String> first(List<TextCue> cues, int count) {
        return cues.stream().limit(count).map(TextCue::identity).toList();
    }

    void replace(long newSeq, TbId newSpeaker, List<TextCue> newCues) {
        List<String> waiting = new ArrayList<>();
        for (int i = done.nextClearBit(0); i < cues.size(); i = done.nextClearBit(i + 1)) {
            waiting.add(cues.get(i).identity());
        }
        seq = newSeq;
        speaker = newSpeaker;
        cues = newCues;
        done.clear();
        List<String> left = new ArrayList<>(ran);
        BitSet kept = new BitSet();
        for (int i = 0; i < cues.size(); i++) {
            done.set(i, left.remove(cues.get(i).identity()));
        }
        for (int i = cues.size() - 1; i >= 0; i--) {
            kept.set(i, !done.get(i) && waiting.remove(cues.get(i).identity()));
        }
        for (String identity : left) {
            changed(identity, kept);
        }
    }

    private void changed(String identity, BitSet kept) {
        String action = TextCue.action(identity);
        for (int i = 0; action != null && i < cues.size(); i++) {
            if (!done.get(i) && !kept.get(i) && action.equals(TextCue.action(cues.get(i).identity()))) {
                done.set(i);
                return;
            }
        }
    }

    boolean matches(long shown) {
        return seq >= 0 && seq == shown;
    }

    TbId speaker() {
        return speaker;
    }

    int size() {
        return cues.size();
    }

    List<String> ran() {
        return List.copyOf(ran);
    }

    boolean hasNext(int limit) {
        return done.nextClearBit(0) < Math.min(limit, cues.size());
    }

    TextCue take() {
        int index = done.nextClearBit(0);
        TextCue cue = cues.get(index);
        done.set(index);
        ran.add(cue.identity());
        return cue;
    }
}
