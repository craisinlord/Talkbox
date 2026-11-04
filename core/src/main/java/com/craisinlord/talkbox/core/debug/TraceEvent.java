package com.craisinlord.talkbox.core.debug;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemGroup;
import java.util.List;
import java.util.UUID;

public sealed interface TraceEvent {
    UUID session();

    enum ChoiceVisibility { AVAILABLE, LOCKED, HIDDEN, HIDDEN_ONCE }

    record ChoiceTrace(String key, ChoiceVisibility visibility, boolean taken, String condition, String error) {}

    record SessionStarted(UUID session, UUID player, TbId dialogue, String trigger, long seed) implements TraceEvent {}

    record EntrySelected(UUID session, SelectionTrace selection) implements TraceEvent {}

    record NodeEntered(UUID session, TbId dialogue, String node, int depth) implements TraceEvent {}

    record BranchTaken(UUID session, String node, int branch, String condition, String target) implements TraceEvent {}

    record LineShown(UUID session, String ref, TbId speaker, boolean seen) implements TraceEvent {}

    record LineSkipped(UUID session, String ref, String condition, String error) implements TraceEvent {}

    record ChoicesPresented(UUID session, String node, List<ChoiceTrace> choices) implements TraceEvent {
        public ChoicesPresented {
            choices = List.copyOf(choices);
        }
    }

    record ChoiceChosen(UUID session, String ref) implements TraceEvent {}

    record ChoiceRejected(UUID session, String key, String reason) implements TraceEvent {}

    record ChoiceTimedOut(UUID session, String node, String target) implements TraceEvent {}

    record InputRejected(UUID session, String input, String reason, String detail) implements TraceEvent {}

    record ActionRun(UUID session, String action, String result) implements TraceEvent {}

    record ActionPaused(UUID session, String action, int ticks, TbId event) implements TraceEvent {}

    record ActionResumed(UUID session, String cause) implements TraceEvent {}

    record ActionFailed(UUID session, String action, String error) implements TraceEvent {}

    record GiftGiven(UUID session, String node, TbId npc, String outcome, String target, boolean warning) implements TraceEvent {}

    record ItemsHandedIn(UUID session, String node, List<ItemGroup> items) implements TraceEvent {
        public ItemsHandedIn {
            items = List.copyOf(items);
        }
    }

    record ResumeSaved(UUID session, String key, String position, String reason) implements TraceEvent {}

    record ResumeOffered(UUID session, String key, String position) implements TraceEvent {}

    record ResumeRestored(UUID session, String key, String position) implements TraceEvent {}

    record ResumeDropped(UUID session, String key, String reason) implements TraceEvent {}

    record ContentReloaded(UUID session, String position, String outcome) implements TraceEvent {}

    record SessionEnded(UUID session, String reason, String detail) implements TraceEvent {}
}
