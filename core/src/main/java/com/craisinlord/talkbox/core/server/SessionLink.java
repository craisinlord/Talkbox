package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.facing.Facing;
import com.craisinlord.talkbox.core.net.message.CloseReason;
import com.craisinlord.talkbox.core.net.message.ConversationCast;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

final class SessionLink {
    static final int PRIORITY_INTERACT = 0;
    static final int PRIORITY_COMMAND = 1000;
    static final double MAX_START_DISTANCE = 128.0;

    private final UUID session;
    private final UUID player;
    private final NpcHandle handle;
    private NpcDefinition npc;
    private final int priority;
    private CloseReason closeOverride;
    private boolean damaged;
    private double startDistance;
    private boolean pauses;
    private boolean worldPaused;
    private final Map<TbId, Member> members = new LinkedHashMap<>();
    private final Map<String, Facing> faced = new HashMap<>();
    private List<ConversationCast.Member> sentCast = List.of();
    private TbId speaking;

    record Member(NpcDefinition npc, NpcHandle handle) {
        TbId speaker() {
            return ServerSessions.speakerOf(npc);
        }
    }

    SessionLink(UUID session, UUID player, NpcHandle handle, NpcDefinition npc) {
        this(session, player, handle, npc, PRIORITY_INTERACT);
    }

    SessionLink(UUID session, UUID player, NpcHandle handle, NpcDefinition npc, int priority) {
        this.session = Objects.requireNonNull(session, "session");
        this.player = Objects.requireNonNull(player, "player");
        this.handle = handle;
        this.npc = npc;
        this.priority = priority;
    }

    UUID session() {
        return session;
    }

    UUID player() {
        return player;
    }

    NpcHandle handle() {
        return handle;
    }

    NpcDefinition npc() {
        return npc;
    }

    void npc(NpcDefinition current) {
        npc = current;
    }

    void leave(TbId id) {
        members.remove(id);
    }

    int priority() {
        return priority;
    }

    boolean damaged() {
        return damaged;
    }

    void markDamaged() {
        this.damaged = true;
    }

    double startDistance() {
        return startDistance;
    }

    void startDistance(double distance) {
        startDistance = distance >= 0 && distance <= MAX_START_DISTANCE ? distance : 0;
    }

    void pauses(boolean pausesWorld) {
        pauses = pausesWorld;
        worldPaused = pausesWorld;
    }

    boolean changesPause(boolean paused) {
        if (!pauses || worldPaused == paused) {
            return false;
        }
        worldPaused = paused;
        return true;
    }

    Facing faced(NpcHandle actor) {
        return faced.get(actor.handle());
    }

    void faced(NpcHandle actor, Facing facing) {
        faced.put(actor.handle(), facing);
    }

    void forgetFacings() {
        faced.clear();
    }

    Collection<Member> members() {
        return members.values();
    }

    Optional<Member> member(TbId id) {
        return Optional.ofNullable(members.get(id));
    }

    void join(Member member) {
        members.put(member.npc().id(), member);
    }

    boolean hasNpc(TbId id) {
        return members.containsKey(id) || handle != null && handle.npc().equals(id);
    }

    boolean involves(NpcHandle actor) {
        return handle != null && handle.handle().equals(actor.handle())
                || members.values().stream().anyMatch(member -> member.handle().handle().equals(actor.handle()));
    }

    List<Member> actors() {
        List<Member> actors = new ArrayList<>(members.size() + 1);
        if (npc != null && handle != null) {
            actors.add(new Member(npc, handle));
        }
        actors.addAll(members.values());
        return actors;
    }

    TbId speaking() {
        return speaking;
    }

    void speaking(TbId speaker) {
        speaking = speaker;
    }

    boolean castChanged(List<ConversationCast.Member> cast) {
        if (cast.equals(sentCast)) {
            return false;
        }
        sentCast = List.copyOf(cast);
        return true;
    }

    CloseReason closeOverride() {
        return closeOverride;
    }

    void overrideClose(CloseReason reason) {
        if (closeOverride == null) {
            closeOverride = reason;
        }
    }
}
