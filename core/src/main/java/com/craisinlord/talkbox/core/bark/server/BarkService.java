package com.craisinlord.talkbox.core.bark.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.Bark;
import com.craisinlord.talkbox.core.bark.BarkAudience;
import com.craisinlord.talkbox.core.bark.BarkKeys;
import com.craisinlord.talkbox.core.bark.BarkLine;
import com.craisinlord.talkbox.core.bark.BarkSet;
import com.craisinlord.talkbox.core.bark.BarkTrigger;
import com.craisinlord.talkbox.core.bark.BarkTriggerSpec;
import com.craisinlord.talkbox.core.bark.BarkTriggerType;
import com.craisinlord.talkbox.core.bark.net.BarkClear;
import com.craisinlord.talkbox.core.bark.net.BarkShow;
import com.craisinlord.talkbox.core.bark.net.BarkWireLimits;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.logic.builtin.ActionRunner;
import com.craisinlord.talkbox.core.logic.builtin.TimeCondition;
import com.craisinlord.talkbox.core.logic.builtin.WeatherCondition;
import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class BarkService {
    public static final int MAX_ACTION_DEPTH = 4;
    public static final long TICKS_PER_DAY = 24_000L;

    private final BarkEnvironment env;
    private final BarkOptions options;
    private final RandomGenerator random;
    private final Map<UUID, PlayerTracker> trackers = new HashMap<>();
    private int actionDepth;
    private final Map<String, Long> npcNextAllowed = new HashMap<>();
    private final Map<String, ActiveBark> active = new HashMap<>();
    private final Map<TbId, BarkProfile> profiles = new HashMap<>();
    private BarkLibrary library = BarkLibrary.EMPTY;
    private BarkListener listener = BarkListener.NONE;

    record ActiveBark(NpcHandle npc, long until, Set<UUID> recipients) {}

    public BarkService(BarkEnvironment env, BarkOptions options, RandomGenerator random) {
        this.env = Objects.requireNonNull(env, "env");
        this.options = options == null ? BarkOptions.DEFAULT : options;
        this.random = Objects.requireNonNull(random, "random");
    }

    public void reload(BarkLibrary library) {
        this.library = library == null ? BarkLibrary.EMPTY : library;
        profiles.clear();
        npcNextAllowed.clear();
        active.clear();
        for (PlayerTracker tracker : trackers.values()) {
            tracker.idleDue.clear();
        }
    }

    public BarkLibrary library() {
        return library;
    }

    public BarkOptions options() {
        return options;
    }

    public void listener(BarkListener listener) {
        this.listener = listener == null ? BarkListener.NONE : listener;
    }

    public List<BarkDispatch> onNearby(UUID player, Map<NpcHandle, Double> distances, HeldItem held) {
        Objects.requireNonNull(player, "player");
        PlayerTracker tracker = trackers.computeIfAbsent(player, p -> new PlayerTracker());
        List<PlayerTracker.Near> before = tracker.replace(distances);
        List<PlayerTracker.Near> current = tracker.byDistance();
        List<BarkDispatch> out = new ArrayList<>();
        if (!options.enabled() || library.isEmpty()) {
            tracker.idleDue.clear();
            tracker.held = held;
            return out;
        }
        long now = env.gameTime();
        Map<String, Double> previous = new HashMap<>();
        for (PlayerTracker.Near last : before) {
            previous.put(last.key(), last.distance());
            if (tracker.near(last.key()) != null) {
                continue;
            }
            tracker.idleDue.remove(last.key());
            BarkProfile profile = profile(last.handle());
            if (profile != null) {
                for (double radius : profile.proximityRadii()) {
                    if (last.distance() <= radius) {
                        fire(new BarkTrigger.Proximity(last.handle(), player, false, radius)).ifPresent(out::add);
                    }
                }
            }
        }
        for (PlayerTracker.Near near : current) {
            BarkProfile profile = profile(near.handle());
            if (profile == null) {
                continue;
            }
            Double last = previous.get(near.key());
            for (double radius : profile.proximityRadii()) {
                boolean wasIn = last != null && last <= radius;
                boolean isIn = near.distance() <= radius;
                if (wasIn != isIn) {
                    fire(new BarkTrigger.Proximity(near.handle(), player, isIn, radius)).ifPresent(out::add);
                }
            }
        }
        if (held != null && !held.equals(tracker.held)) {
            fire(new BarkTrigger.ItemNearby(null, player, held.item(), held.tags(), false)).ifPresent(out::add);
        }
        tracker.held = held;
        ambient(player, tracker, out);
        idle(player, tracker, now, out);
        return out;
    }

    private BarkProfile profile(NpcHandle handle) {
        BarkSet set = library.setFor(handle.npc()).orElse(null);
        return set == null ? null : profiles.computeIfAbsent(set.id(), id -> new BarkProfile(set));
    }

    public Optional<BarkDispatch> fire(BarkTrigger trigger) {
        Objects.requireNonNull(trigger, "trigger");
        if (!options.enabled() || library.isEmpty()) {
            return Optional.empty();
        }
        PlayerTracker tracker = trackers.get(trigger.player());
        if (!trigger.targetsNearby()) {
            double distance = tracker == null ? Double.NaN : tracker.distance(trigger.npc());
            return attempt(trigger, trigger.npc(), distance);
        }
        if (tracker == null) {
            return Optional.empty();
        }
        for (PlayerTracker.Near near : tracker.byDistance()) {
            NpcHandle handle = near.handle();
            if (!trigger.accepts(handle)) {
                continue;
            }
            BarkTrigger targeted = trigger instanceof BarkTrigger.ItemNearby item ? item.at(handle) : trigger;
            Optional<BarkDispatch> dispatch = attempt(targeted, handle, near.distance());
            if (dispatch.isPresent()) {
                return dispatch;
            }
        }
        return Optional.empty();
    }

    public Optional<BarkDispatch> onConversationStarted(UUID player, NpcHandle npc) {
        return dismiss(player, npc);
    }

    public Optional<BarkDispatch> dismiss(UUID player, NpcHandle npc) {
        if (player == null || npc == null) {
            return Optional.empty();
        }
        String key = BarkKeys.key(npc);
        ActiveBark bark = active.get(key);
        if (bark == null || env.gameTime() >= bark.until() || !bark.recipients().contains(player)) {
            return Optional.empty();
        }
        Set<UUID> remaining = new HashSet<>(bark.recipients());
        remaining.remove(player);
        if (remaining.isEmpty()) {
            active.remove(key);
        } else {
            active.put(key, new ActiveBark(bark.npc(), bark.until(), remaining));
        }
        return Optional.of(new BarkDispatch(List.of(player), new BarkClear(npc)));
    }

    public Optional<BarkDispatch> forget(String handle) {
        Optional<BarkDispatch> cleared = Optional.empty();
        for (ActiveBark bark : new ArrayList<>(active.values())) {
            if (bark.npc().handle().equals(handle)) {
                active.remove(BarkKeys.key(bark.npc()));
                npcNextAllowed.remove(BarkKeys.key(bark.npc()));
                if (env.gameTime() < bark.until()) {
                    cleared = Optional.of(new BarkDispatch(List.copyOf(bark.recipients()), new BarkClear(bark.npc())));
                }
            }
        }
        return cleared;
    }

    public void onPlayerLeave(UUID player) {
        trackers.remove(player);
        active.values().removeIf(bark -> bark.recipients().size() == 1 && bark.recipients().contains(player));
    }

    public void clear() {
        trackers.clear();
        npcNextAllowed.clear();
        active.clear();
    }

    private Optional<BarkDispatch> attempt(BarkTrigger trigger, NpcHandle handle, double distance) {
        List<BarkDispatch> result = new ArrayList<>(1);
        env.turn(() -> attemptNow(trigger, handle, distance).ifPresent(result::add));
        return result.isEmpty() ? Optional.empty() : Optional.of(result.get(0));
    }

    private Optional<BarkDispatch> attemptNow(BarkTrigger trigger, NpcHandle handle, double distance) {
        if (actionDepth >= MAX_ACTION_DEPTH) {
            return Optional.empty();
        }
        BarkProfile profile = profile(handle);
        boolean observed = listener != BarkListener.NONE;
        if (profile == null || !observed && !profile.listensTo(trigger.type())) {
            return Optional.empty();
        }
        BarkSet set = profile.set();
        UUID player = trigger.player();
        long now = env.gameTime();
        String npcKey = BarkKeys.key(handle);
        PlayerTracker tracker = trackers.get(player);
        boolean npcLimited = now < npcNextAllowed.getOrDefault(npcKey, Long.MIN_VALUE);
        boolean playerLimited = tracker != null && tracker.lastBark != PlayerTracker.NEVER
                && now - tracker.lastBark < options.minPlayerIntervalTicks();
        if ((npcLimited || playerLimited) && !observed && !profile.interruptsOn(trigger.type())) {
            return Optional.empty();
        }
        if (!observed && !profile.answers(trigger, distance)) {
            return Optional.empty();
        }
        if (env.inConversation(player, handle) || !env.canSee(player, handle)) {
            return Optional.empty();
        }
        ActionContext ctx;
        try {
            ctx = env.context(player, handle);
        } catch (RuntimeException e) {
            env.log("Talkbox could not build a bark context for " + player, e);
            return Optional.empty();
        }
        BarkMemory memory = env.memory(player);
        long day = dayOf(ctx, now);
        BarkSelection selection = BarkSelector.select(new BarkSelector.Request(
                set, trigger, distance, ctx, memory, now, day, npcLimited || playerLimited));
        listener.onSelection(player, handle, trigger, selection);
        if (selection.winner() == null) {
            return Optional.empty();
        }
        Bark bark = selection.winner();
        String ref = set.ref(bark);
        BarkLine line = BarkSelector.pickLine(bark, ctx, memory.lastLine(ref));
        if (line == null) {
            return Optional.empty();
        }
        TextPacker packer = new TextPacker(BarkText.resolver(ctx, env.npcName(player, handle)));
        String markup = BarkText.clip(packer.pack(line.text()), BarkWireLimits.MAX_MARKUP_CHARS);
        String translateKey = BarkText.translateKey(line.text());
        int displayTicks = bark.durationTicks() > 0
                ? Math.min(BarkWireLimits.MAX_DISPLAY_TICKS, bark.durationTicks())
                : options.autoDuration(BarkText.plainLength(markup, packer.values()));
        memory.record(ref, now, day, line.key());
        env.memoryChanged(player);
        int gap = Math.max(Math.max(options.minNpcIntervalTicks(), set.globalCooldownTicks()), displayTicks);
        npcNextAllowed.put(npcKey, now + gap);
        if (tracker != null) {
            tracker.lastBark = now;
        }
        if (!bark.actions().isEmpty()) {
            actionDepth++;
            try {
                ActionRunner.run(bark.actions(), ctx);
            } catch (RuntimeException e) {
                env.log("Talkbox bark " + ref + " action failed for " + player, e);
            } finally {
                actionDepth--;
            }
        }
        List<UUID> recipients = recipients(bark.audience(), player, handle);
        TbId speaker = set.speakerFor(bark) != null ? set.speakerFor(bark) : library.speakerFor(handle.npc());
        BarkShow show = new BarkShow(handle, ref, speaker, markup, translateKey,
                line.mood() == null ? "" : BarkText.clip(line.mood(), BarkWireLimits.MAX_MOOD_CHARS),
                line.voiceClip(), displayTicks, bark.styleFlags(), packer.values());
        active.put(npcKey, new ActiveBark(handle, now + displayTicks, new LinkedHashSet<>(recipients)));
        return Optional.of(new BarkDispatch(recipients, show,
                Optional.of(new BarkDispatch.Shown(player, handle.npc(), set.id(), bark.key()))));
    }

    private List<UUID> recipients(BarkAudience audience, UUID player, NpcHandle handle) {
        Set<UUID> result = new LinkedHashSet<>();
        if (env.canReceive(player)) {
            result.add(player);
        }
        if (audience.kind() == BarkAudience.Kind.NEARBY) {
            String key = BarkKeys.key(handle);
            for (Map.Entry<UUID, PlayerTracker> entry : sortedTrackers()) {
                UUID other = entry.getKey();
                if (other.equals(player)) {
                    continue;
                }
                PlayerTracker.Near near = entry.getValue().near(key);
                if (near != null && near.distance() <= audience.radius() && env.canReceive(other)
                        && !env.inConversation(other, handle) && env.canSee(other, handle)) {
                    result.add(other);
                }
            }
        }
        return new ArrayList<>(result);
    }

    private void ambient(UUID player, PlayerTracker tracker, List<BarkDispatch> out) {
        boolean listensTime = listens(tracker, BarkTriggerType.TIME);
        boolean listensWeather = listens(tracker, BarkTriggerType.WEATHER);
        if (!listensTime) {
            tracker.phase = null;
        }
        if (!listensWeather) {
            tracker.weather = null;
        }
        if (!listensTime && !listensWeather) {
            return;
        }
        WorldView world;
        try {
            world = env.context(player, null).world();
        } catch (RuntimeException e) {
            env.log("Talkbox could not read the world for barks of " + player, e);
            return;
        }
        if (listensTime) {
            TimeCondition.Period phase = phaseOf(world.dayTime());
            TimeCondition.Period before = tracker.phase;
            tracker.phase = phase;
            if (before != null && before != phase) {
                fire(new BarkTrigger.TimePhase(player, null, phase)).ifPresent(out::add);
            }
        }
        if (listensWeather) {
            WeatherCondition.Weather weather = weatherOf(world);
            WeatherCondition.Weather before = tracker.weather;
            tracker.weather = weather;
            if (before != null && before != weather) {
                fire(new BarkTrigger.Weather(player, null, weather)).ifPresent(out::add);
            }
        }
    }

    private void idle(UUID player, PlayerTracker tracker, long now, List<BarkDispatch> out) {
        for (PlayerTracker.Near near : tracker.byDistance()) {
            NpcHandle handle = near.handle();
            String key = near.key();
            BarkProfile profile = profile(handle);
            BarkTriggerSpec.Idle spec = profile == null ? null : profile.idle(near.distance());
            if (spec == null) {
                tracker.idleDue.remove(key);
                continue;
            }
            Long due = tracker.idleDue.get(key);
            if (due == null) {
                tracker.idleDue.put(key, now + interval(spec));
                continue;
            }
            if (now >= due) {
                tracker.idleDue.put(key, now + interval(spec));
                fire(new BarkTrigger.Idle(handle, player)).ifPresent(out::add);
            }
        }
    }

    private boolean listens(PlayerTracker tracker, BarkTriggerType type) {
        for (PlayerTracker.Near near : tracker.byDistance()) {
            BarkProfile profile = profile(near.handle());
            if (profile != null && profile.listensTo(type)) {
                return true;
            }
        }
        return false;
    }

    private long interval(BarkTriggerSpec.Idle spec) {
        int min = spec.minIntervalTicks();
        int max = spec.maxIntervalTicks();
        return max > min ? min + random.nextInt(max - min + 1) : min;
    }

    public static TimeCondition.Period phaseOf(long dayTime) {
        int time = (int) Math.floorMod(dayTime, TICKS_PER_DAY);
        for (TimeCondition.Period period : TimeCondition.Period.values()) {
            if (TimeCondition.of(period).contains(time)) {
                return period;
            }
        }
        return TimeCondition.Period.DAY;
    }

    public static WeatherCondition.Weather weatherOf(WorldView world) {
        if (world.isThundering()) {
            return WeatherCondition.Weather.THUNDER;
        }
        return world.isRaining() ? WeatherCondition.Weather.RAIN : WeatherCondition.Weather.CLEAR;
    }

    private static long dayOf(ActionContext ctx, long now) {
        try {
            WorldView world = ctx.world();
            if (world != null) {
                return world.day();
            }
        } catch (RuntimeException ignored) {
            return Math.floorDiv(now, TICKS_PER_DAY);
        }
        return Math.floorDiv(now, TICKS_PER_DAY);
    }

    private List<Map.Entry<UUID, PlayerTracker>> sortedTrackers() {
        List<Map.Entry<UUID, PlayerTracker>> list = new ArrayList<>(trackers.entrySet());
        list.sort(Map.Entry.comparingByKey());
        return list;
    }
}
