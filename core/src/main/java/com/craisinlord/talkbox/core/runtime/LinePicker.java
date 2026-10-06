package com.craisinlord.talkbox.core.runtime;

import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.Line;
import com.craisinlord.talkbox.core.content.Node;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;
import java.util.stream.IntStream;

final class LinePicker {
    private static final int RESHUFFLE_ATTEMPTS = 16;

    private final MemoryWriter memory;
    private final RandomGenerator random;

    LinePicker(MemoryWriter memory, RandomGenerator random) {
        this.memory = memory;
        this.random = random;
    }

    static String stateKey(DialogueDefinition dialogue, Node.Lines node, String suffix) {
        return dialogue.contentRef(node.id(), "@" + suffix);
    }

    Optional<Line> pick(DialogueDefinition dialogue, Node.Lines node, Predicate<Line> eligible) {
        if (node.lines().isEmpty()) {
            return Optional.empty();
        }
        switch (node.mode()) {
            case CYCLE:
                return cycle(dialogue, node, eligible);
            case SHUFFLE:
                return shuffle(dialogue, node, eligible);
            case RANDOM:
                return random(node, eligible);
            case ONCE_THEN_LAST:
                return onceThenLast(dialogue, node, eligible);
            default:
                return node.lines().stream().filter(eligible).findFirst();
        }
    }

    private Optional<Line> cycle(DialogueDefinition dialogue, Node.Lines node, Predicate<Line> eligible) {
        List<Line> lines = node.lines();
        String key = stateKey(dialogue, node, "cycle");
        String lastKey = stateKey(dialogue, node, "cycle.last");
        int size = lines.size();
        int last = indexOf(lines, memory.counter(lastKey));
        int start = Math.floorMod(last >= 0 ? last + 1 : memory.counter(key), size);
        for (int i = 0; i < size; i++) {
            int index = (start + i) % size;
            Line line = lines.get(index);
            if (eligible.test(line)) {
                memory.setCounter(key, (index + 1) % size);
                memory.setCounter(lastKey, hash(line));
                return Optional.of(line);
            }
        }
        return Optional.empty();
    }

    private Optional<Line> shuffle(DialogueDefinition dialogue, Node.Lines node, Predicate<Line> eligible) {
        List<Line> lines = node.lines();
        String seedKey = stateKey(dialogue, node, "shuffle.seed");
        String positionKey = stateKey(dialogue, node, "shuffle.pos");
        String lastKey = stateKey(dialogue, node, "shuffle.last");
        int size = lines.size();
        int seed = memory.counter(seedKey);
        int position = memory.counter(positionKey);
        int last = indexOf(lines, memory.counter(lastKey));
        if (seed != 0 && last >= 0) {
            position = placeOf(last, order(seed, lines)) + 1;
        }
        for (int round = 0; round < 2; round++) {
            if (seed == 0 || position < 0 || position >= size) {
                int previous = last >= 0 ? last : seed != 0 && position > 0 ? order(seed, lines)[Math.min(position, size) - 1] : -1;
                seed = freshSeed(lines, previous);
                position = 0;
            }
            int[] order = order(seed, lines);
            for (int p = position; p < size; p++) {
                Line line = lines.get(order[p]);
                if (eligible.test(line)) {
                    memory.setCounter(seedKey, seed);
                    memory.setCounter(positionKey, p + 1);
                    memory.setCounter(lastKey, hash(line));
                    return Optional.of(line);
                }
            }
            position = size;
        }
        return Optional.empty();
    }

    private Optional<Line> random(Node.Lines node, Predicate<Line> eligible) {
        List<Line> pool = new ArrayList<>();
        for (Line line : node.lines()) {
            if (eligible.test(line)) {
                pool.add(line);
            }
        }
        if (pool.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(Weighted.pick(pool, Line::weight, random).item());
    }

    private Optional<Line> onceThenLast(DialogueDefinition dialogue, Node.Lines node, Predicate<Line> eligible) {
        List<Line> lines = node.lines();
        int last = lines.size() - 1;
        for (int i = 0; i < last; i++) {
            Line line = lines.get(i);
            if (memory.lastSeen(dialogue.contentRef(node.id(), line.key())).isEmpty() && eligible.test(line)) {
                return Optional.of(line);
            }
        }
        Line fallback = lines.get(last);
        return eligible.test(fallback) ? Optional.of(fallback) : Optional.empty();
    }

    private int freshSeed(List<Line> lines, int previous) {
        int seed = 1;
        for (int attempt = 0; attempt < RESHUFFLE_ATTEMPTS; attempt++) {
            seed = random.nextInt();
            if (seed == 0) {
                seed = 1;
            }
            if (lines.size() < 2 || previous < 0 || order(seed, lines)[0] != previous) {
                return seed;
            }
        }
        return seed;
    }

    private static int[] order(int seed, List<Line> lines) {
        return IntStream.range(0, lines.size()).boxed()
                .sorted(Comparator.<Integer>comparingLong(index -> mix(seed, hash(lines.get(index)))).thenComparingInt(index -> index))
                .mapToInt(Integer::intValue).toArray();
    }

    private static int placeOf(int line, int[] order) {
        for (int place = 0; place < order.length; place++) {
            if (order[place] == line) {
                return place;
            }
        }
        return -1;
    }

    private static int indexOf(List<Line> lines, int hash) {
        for (int i = 0; hash != 0 && i < lines.size(); i++) {
            if (hash(lines.get(i)) == hash) {
                return i;
            }
        }
        return -1;
    }

    private static int hash(Line line) {
        int hash = line.key().hashCode();
        return hash == 0 ? 1 : hash;
    }

    private static long mix(int seed, int hash) {
        return new SplittableRandom((long) seed << Integer.SIZE | hash & 0xFFFFFFFFL).nextLong();
    }
}
