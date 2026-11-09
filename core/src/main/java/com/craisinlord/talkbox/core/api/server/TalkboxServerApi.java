package com.craisinlord.talkbox.core.api.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.QuestState;
import com.craisinlord.talkbox.core.integration.RunningServer;
import com.craisinlord.talkbox.core.runtime.Participant;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.server.TalkboxServer;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class TalkboxServerApi {
    private TalkboxServerApi() {}

    public static boolean isRunning() {
        return RunningServer.get().isPresent();
    }

    private static Optional<TalkboxServer> server() {
        Optional<TalkboxServer> running = RunningServer.get();
        if (running.isPresent() && !running.get().onServerThread()) {
            throw new IllegalStateException("TalkboxServerApi was called on the thread " + Thread.currentThread().getName()
                    + "; call it on the server thread");
        }
        return running;
    }

    public static boolean whenLoaded(UUID player, Runnable task) {
        Objects.requireNonNull(task, "task");
        return server().map(s -> s.whenLoaded(player, task)).orElse(false);
    }

    public static Optional<Value> variable(UUID player, String variable) {
        return server().flatMap(s -> s.variable(player, null, variable));
    }

    public static Optional<Value> npcVariable(UUID player, TbId npc, String variable) {
        return server().flatMap(s -> s.variable(player, npc, variable));
    }

    public static boolean setVariable(UUID player, String variable, Value value) {
        return server().map(s -> s.setVariable(player, null, variable, value)).orElse(false);
    }

    public static boolean setNpcVariable(UUID player, TbId npc, String variable, Value value) {
        return server().map(s -> s.setVariable(player, npc, variable, value)).orElse(false);
    }

    public static boolean setFlag(UUID player, String flag, boolean on) {
        return setVariable(player, flag, on ? Value.TRUE : Value.FALSE);
    }

    public static boolean flag(UUID player, String flag) {
        return variable(player, flag).map(Value::asBoolean).orElse(false);
    }

    public static boolean addToVariable(UUID player, String variable, double delta) {
        Optional<Value> current = variable(player, variable);
        return server().isPresent() && setVariable(player, variable, Value.of(current.map(Value::asNumber).orElse(0.0) + delta));
    }

    public static boolean startDialogue(UUID player, TbId dialogue, String node) {
        return server().map(s -> s.startDialogue(player, dialogue, node)).orElse(false);
    }

    public static boolean postQuestEvent(UUID player, TbId quest, TbId key, int amount) {
        return server().map(s -> s.postCustomQuestEvent(player, quest, key, amount)).orElse(false);
    }

    public static boolean postEvent(UUID player, TbId event) {
        return server().map(s -> s.postEvent(player, event)).orElse(false);
    }

    public static boolean answerNode(UUID player, String link) {
        return server().map(s -> s.answerNode(player, link)).orElse(false);
    }

    public static boolean fireTrigger(UUID player, TbId type, Object payload) {
        return server().map(s -> s.postAddonTrigger(player, type, payload)).orElse(false);
    }

    public static boolean fireBark(UUID player, TbId type, Object payload) {
        return server().map(s -> s.postAddonBark(player, null, type, payload)).orElse(false);
    }

    public static boolean fireNpcBark(UUID player, TbId npc, TbId type, Object payload) {
        Objects.requireNonNull(npc, "npc");
        return server().map(s -> s.postAddonBark(player, npc, type, payload)).orElse(false);
    }

    public static boolean postBarkEvent(UUID player, TbId event) {
        return server().map(s -> s.postBarkEvent(player, null, event)).orElse(false);
    }

    public static boolean startSequence(UUID player, TbId sequence) {
        return server().map(s -> s.playSequence(player, sequence)).orElse(false);
    }

    public static boolean finishSequence(UUID player) {
        return server().map(s -> s.finishSequence(player)).orElse(false);
    }

    public static Optional<TbId> currentSequence(UUID player) {
        return server().flatMap(s -> s.currentSequence(player));
    }

    public static boolean postSequenceEvent(UUID player, TbId event) {
        return server().map(s -> s.postSequenceEvent(player, event)).orElse(false);
    }

    public static boolean showWaypoint(UUID player, TbId id, String label, TbId dimension, double x, double y, double z) {
        return server().map(s -> s.showWaypoint(player, id, label, dimension, x, y, z)).orElse(false);
    }

    public static boolean showNpcWaypoint(UUID player, TbId id, String label, TbId npc) {
        return server().map(s -> s.showNpcWaypoint(player, id, label, npc)).orElse(false);
    }

    public static boolean hideWaypoint(UUID player, TbId id) {
        return server().map(s -> s.hideWaypoint(player, id)).orElse(false);
    }

    public static boolean runTrigger(UUID player, TbId set, String id, boolean force) {
        return server().map(s -> s.fireTrigger(player, set, id, force)).orElse(false);
    }

    public static Optional<QuestState> questState(UUID player, TbId quest) {
        return server().flatMap(s -> s.questState(player, quest));
    }

    public static int questCompletions(UUID player, TbId quest) {
        return server().map(s -> s.questCompletions(player, quest)).orElse(0);
    }

    public static Optional<Double> affinity(UUID player, TbId npc) {
        return server().flatMap(s -> s.affinity(player, npc));
    }

    public static boolean addAffinity(UUID player, TbId npc, double amount) {
        return server().map(s -> s.addAffinity(player, npc, amount)).orElse(false);
    }

    public static Optional<Double> reputation(UUID player, TbId faction) {
        return server().flatMap(s -> s.reputation(player, faction));
    }

    public static boolean addReputation(UUID player, TbId faction, double amount) {
        return server().map(s -> s.addReputation(player, faction, amount)).orElse(false);
    }

    public static void refreshMarkers(UUID player) {
        server().ifPresent(s -> s.refreshMarkers(player));
    }

    public static void refreshAllMarkers() {
        server().ifPresent(s -> s.refreshMarkers(null));
    }

    public static Optional<TbId> talkingTo(UUID player) {
        return server().flatMap(s -> s.sessionOf(player)).flatMap(session -> session.participants().all().stream()
                .map(Participant::npc)
                .filter(Objects::nonNull)
                .findFirst());
    }
}
