package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;

public final class PlayerState implements TrackedState {
    private final UUID playerId;
    private final StateLimits limits;
    private final DirtyTracker dirty = new DirtyTracker();
    private final Runnable changed = dirty::markDirty;
    private final VariableStore variables = new VariableStore(changed);
    private final Map<String, NpcMemory> npcs = new LinkedHashMap<>();
    private final Map<String, NpcMemory> npcView = Collections.unmodifiableMap(npcs);
    private final RecencyMap<VisitRecord> nodeVisits;
    private final RecencyMap<Long> seen;
    private final RecencyMap<Long> choices;
    private final Map<String, Integer> counters = new LinkedHashMap<>();
    private final Map<String, Integer> counterView = Collections.unmodifiableMap(counters);
    private final SectionStore sections = new SectionStore(changed);

    public PlayerState(UUID playerId, StateLimits limits) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.limits = Objects.requireNonNull(limits, "limits");
        this.nodeVisits = new RecencyMap<>(limits.maxNodeVisits());
        this.seen = new RecencyMap<>(limits.maxSeenRefs());
        this.choices = new RecencyMap<>(limits.maxTakenChoices());
    }

    public static String nodeKey(TbId dialogue, String node) {
        return dialogue + "#" + node;
    }

    public UUID playerId() {
        return playerId;
    }

    public StateLimits limits() {
        return limits;
    }

    @Override
    public DirtyTracker dirty() {
        return dirty;
    }

    @Override
    public SectionStore sections() {
        return sections;
    }

    public VariableStore variables() {
        return variables;
    }

    public Optional<NpcMemory> findNpc(TbId npc) {
        return findNpc(npc.toString());
    }

    public Optional<NpcMemory> findNpc(String npcKey) {
        return Optional.ofNullable(npcs.get(npcKey));
    }

    public NpcMemory npc(TbId npc) {
        return npc(npc.toString());
    }

    public NpcMemory npc(String npcKey) {
        Objects.requireNonNull(npcKey, "npcKey");
        return npcs.computeIfAbsent(npcKey, key -> new NpcMemory(changed));
    }

    public Map<String, NpcMemory> npcs() {
        return npcView;
    }

    public void recordNodeVisit(String nodeKey, long gameTime) {
        VisitRecord previous = nodeVisits.get(nodeKey).orElse(new VisitRecord(0, gameTime));
        nodeVisits.touch(nodeKey, previous.next(gameTime));
        changed.run();
    }

    public void restoreNodeVisit(String nodeKey, VisitRecord record) {
        nodeVisits.touch(nodeKey, record);
        changed.run();
    }

    public Optional<VisitRecord> nodeVisit(String nodeKey) {
        return nodeVisits.get(nodeKey);
    }

    public Map<String, VisitRecord> nodeVisits() {
        return nodeVisits.view();
    }

    public void recordSeen(String contentRef, long gameTime) {
        seen.touch(contentRef, gameTime);
        changed.run();
    }

    public OptionalLong lastSeen(String contentRef) {
        return seen.get(contentRef).map(OptionalLong::of).orElse(OptionalLong.empty());
    }

    public Map<String, Long> seenRefs() {
        return seen.view();
    }

    public void recordChoice(String choiceRef, long gameTime) {
        choices.touch(choiceRef, gameTime);
        changed.run();
    }

    public OptionalLong choiceTime(String choiceRef) {
        return choices.get(choiceRef).map(OptionalLong::of).orElse(OptionalLong.empty());
    }

    public Map<String, Long> takenChoices() {
        return choices.view();
    }

    public int counter(String key) {
        return counters.getOrDefault(key, 0);
    }

    public void setCounter(String key, int value) {
        Objects.requireNonNull(key, "key");
        Integer previous = value == 0 ? counters.remove(key) : counters.put(key, value);
        if (previous == null ? value != 0 : previous != value) {
            changed.run();
        }
    }

    public Map<String, Integer> counters() {
        return counterView;
    }

    public void resetAll() {
        variables.clear();
        npcs.clear();
        nodeVisits.clear();
        seen.clear();
        choices.clear();
        counters.clear();
        sections.clear();
        changed.run();
    }

    public boolean resetNpc(TbId npc) {
        boolean removed = npcs.remove(npc.toString()) != null;
        if (removed) {
            changed.run();
        }
        return removed;
    }

    public boolean resetSection(String key) {
        return sections.reset(key);
    }
}
