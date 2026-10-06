package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.MemoryWriter;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.function.UnaryOperator;

public final class PlayerMemory implements MemoryWriter {
    private final PlayerState player;
    private final UnaryOperator<String> choiceRefs;

    public PlayerMemory(PlayerState player) {
        this(player, UnaryOperator.identity());
    }

    public PlayerMemory(PlayerState player, UnaryOperator<String> choiceRefs) {
        this.player = Objects.requireNonNull(player, "player");
        this.choiceRefs = Objects.requireNonNull(choiceRefs, "choiceRefs");
    }

    public PlayerState player() {
        return player;
    }

    @Override
    public int timesTalked(TbId npc) {
        return player.findNpc(npc).map(NpcMemory::timesTalked).orElse(0);
    }

    @Override
    public boolean hasMet(TbId npc) {
        return timesTalked(npc) > 0;
    }

    public OptionalLong lastTalk(TbId npc) {
        return player.findNpc(npc).map(NpcMemory::lastTalk).orElse(OptionalLong.empty());
    }

    @Override
    public boolean seenNode(TbId dialogue, String node) {
        return nodeVisits(dialogue, node) > 0;
    }

    @Override
    public int nodeVisits(TbId dialogue, String node) {
        return player.nodeVisit(PlayerState.nodeKey(dialogue, node)).map(VisitRecord::count).orElse(0);
    }

    public OptionalLong lastNodeVisit(TbId dialogue, String node) {
        return player.nodeVisit(PlayerState.nodeKey(dialogue, node))
                .map(record -> OptionalLong.of(record.lastTime()))
                .orElse(OptionalLong.empty());
    }

    @Override
    public OptionalLong lastSeen(String contentRef) {
        return player.lastSeen(contentRef);
    }

    @Override
    public boolean choiceTaken(String choiceRef) {
        return player.choiceTime(choiceRef).isPresent();
    }

    @Override
    public String choiceRef(String written) {
        return choiceRefs.apply(written);
    }

    @Override
    public void recordTalk(TbId npc, long gameTime) {
        player.npc(npc).recordTalk(gameTime);
    }

    @Override
    public void recordNodeVisit(TbId dialogue, String node, long gameTime) {
        player.recordNodeVisit(PlayerState.nodeKey(dialogue, node), gameTime);
    }

    @Override
    public void recordSeen(String contentRef, long gameTime) {
        player.recordSeen(contentRef, gameTime);
    }

    @Override
    public void recordChoice(String choiceRef, long gameTime) {
        player.recordChoice(choiceRef, gameTime);
    }

    @Override
    public int counter(String key) {
        return player.counter(key);
    }

    @Override
    public void setCounter(String key, int value) {
        player.setCounter(key, value);
    }
}
