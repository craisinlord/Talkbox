package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.ToIntBiFunction;

public final class BuildJob {
    public enum State { SEARCHING, GATHERING, BUILDING, FINISHED, DONE, UNDOING }

    private static final String DIMENSION = "dim";
    private static final String X = "x";
    private static final String Y = "y";
    private static final String Z = "z";
    private static final String TURNS = "turns";
    private static final String CURSOR = "cursor";
    private static final String TOTAL = "total";
    private static final String STATE = "state";
    private static final String STEP = "step";
    private static final String SUPPLIED = "supplied";
    private static final String VILLAGE = "village";
    private static final String COPIED = "copied";
    private static final String ARRIVED = "arrived";
    private static final String DEPTH = "depth";
    private static final String FILL = "fill";
    private static final String STARTER = "starter";

    private final BuildRequest request;
    private final TbId dimension;
    private final int x;
    private final int y;
    private final int z;
    private final int quarterTurns;
    private final Village village;
    private final BuildStage.Footing footing;
    private final List<String> arrived = new ArrayList<>();
    private int cursor;
    private int total;
    private int step;
    private int[] supplied;
    private boolean copied;
    private State state;
    private double owed;
    private UUID starter;
    private String blocked = "";
    private long nextCheck;

    public BuildJob(BuildRequest request, BuildStage.Place place) {
        this(request, place, place.village());
    }

    public BuildJob(BuildRequest request, BuildStage.Place place, Village village) {
        this.request = Objects.requireNonNull(request, "request");
        this.dimension = Objects.requireNonNull(place.dimension(), "dimension");
        this.x = place.x();
        this.y = place.y();
        this.z = place.z();
        this.quarterTurns = place.quarterTurns();
        this.village = village;
        this.footing = place.footing();
        enter(0);
        if (request.site() instanceof BuildSite.Find) {
            state = State.SEARCHING;
        }
    }

    private void enter(int next) {
        step = next;
        supplied = new int[step().needs().size()];
        state = missing().isEmpty() ? State.BUILDING : State.GATHERING;
    }

    public static String key(TbId id, BuildStage.Place place) {
        return id + "@" + place.dimension() + "@" + place.x() + "," + place.y() + "," + place.z();
    }

    public String key() {
        return key(request.id(), new BuildStage.Place(dimension, x, y, z, quarterTurns, null));
    }

    public TbId id() {
        return request.id();
    }

    public BuildRequest request() {
        return request;
    }

    public TbId dimension() {
        return dimension;
    }

    public int x() {
        return x;
    }

    public int y() {
        return y;
    }

    public int z() {
        return z;
    }

    public int quarterTurns() {
        return quarterTurns;
    }

    public BuildStage.Footing footing() {
        return footing;
    }

    public int depth() {
        return footing == null ? 0 : footing.depth();
    }

    public UUID starter() {
        return starter;
    }

    public void starter(UUID player) {
        starter = player;
    }

    public String blocked() {
        return blocked;
    }

    public boolean blocked(String reason) {
        boolean changed = !blocked.equals(reason);
        blocked = reason;
        return changed;
    }

    public long nextCheck() {
        return nextCheck;
    }

    public void nextCheck(long tick) {
        nextCheck = tick;
    }

    public Village village() {
        return village;
    }

    public int cursor() {
        return cursor;
    }

    public int total() {
        return total;
    }

    public State state() {
        return state;
    }

    public void state(State next) {
        state = Objects.requireNonNull(next, "next");
    }

    public void progress(int newCursor, int newTotal) {
        cursor = newCursor;
        total = newTotal;
    }

    public boolean copied() {
        return copied;
    }

    public void copied(boolean value) {
        copied = value;
    }

    public List<String> arrived() {
        return Collections.unmodifiableList(arrived);
    }

    public void arrived(List<String> entities) {
        arrived.addAll(entities);
    }

    public BuildStep step() {
        return request.steps().get(step);
    }

    public boolean lastStep() {
        return step == request.steps().size() - 1;
    }

    public void nextStep() {
        enter(step + 1);
    }

    public List<ItemTake> missing() {
        List<ItemTake> missing = new ArrayList<>();
        List<ItemTake> needs = step().needs();
        for (int i = 0; i < needs.size(); i++) {
            int left = needs.get(i).count() - supplied[i];
            if (left > 0) {
                missing.add(new ItemTake(needs.get(i).matcher(), left));
            }
        }
        return missing;
    }

    public int supply(ToIntBiFunction<ItemMatcher, Integer> source) {
        if (state != State.GATHERING) {
            return 0;
        }
        int taken = 0;
        List<ItemTake> needs = step().needs();
        for (int i = 0; i < needs.size(); i++) {
            int left = needs.get(i).count() - supplied[i];
            if (left > 0) {
                int given = Math.max(0, Math.min(left, source.applyAsInt(needs.get(i).matcher(), left)));
                supplied[i] += given;
                taken += given;
            }
        }
        if (missing().isEmpty()) {
            state = State.BUILDING;
        }
        return taken;
    }

    public int percent() {
        if (state == State.FINISHED || state == State.DONE) {
            return 100;
        }
        return total <= 0 ? 0 : (int) Math.min(99, 200L * Math.min(cursor, total) / total);
    }

    public BuildStatus status() {
        BuildStatus.State shown = switch (state) {
            case GATHERING -> BuildStatus.State.NEEDS_ITEMS;
            case SEARCHING, BUILDING -> blocked.isEmpty() ? BuildStatus.State.BUILDING : BuildStatus.State.BLOCKED;
            case FINISHED, DONE -> BuildStatus.State.DONE;
            case UNDOING -> BuildStatus.State.NOT_STARTED;
        };
        if (shown == BuildStatus.State.NOT_STARTED) {
            return BuildStatus.NOT_STARTED;
        }
        boolean done = shown == BuildStatus.State.DONE;
        List<String> finished = request.steps().subList(0, done ? request.steps().size() : step).stream().map(BuildStep::id).toList();
        return new BuildStatus(shown, percent(), done ? "" : step().id(), finished, state == State.GATHERING ? missing() : List.of());
    }

    public int takeBudget() {
        owed += request.speed() / 20;
        int whole = (int) owed;
        owed -= whole;
        return whole;
    }

    public JsonObject encode() {
        JsonObject json = new JsonObject();
        BuildCodec.encode(request, json);
        json.addProperty(DIMENSION, dimension.toString());
        json.addProperty(X, x);
        json.addProperty(Y, y);
        json.addProperty(Z, z);
        json.addProperty(TURNS, quarterTurns);
        json.addProperty(CURSOR, cursor);
        json.addProperty(TOTAL, total);
        json.addProperty(STATE, state.name());
        json.addProperty(STEP, step);
        JsonArray counts = new JsonArray();
        for (int count : supplied) {
            counts.add(count);
        }
        json.add(SUPPLIED, counts);
        json.addProperty(COPIED, copied);
        if (footing != null) {
            json.addProperty(DEPTH, footing.depth());
            json.addProperty(FILL, footing.block().toString());
        }
        if (starter != null) {
            json.addProperty(STARTER, starter.toString());
        }
        if (village != null) {
            json.addProperty(VILLAGE, village.key());
        }
        JsonArray entities = new JsonArray();
        arrived.forEach(entities::add);
        json.add(ARRIVED, entities);
        return json;
    }

    public static BuildJob decode(JsonObject json) {
        TbId dimension = TbId.parse(json.get(DIMENSION).getAsString());
        BuildStage.Place place = new BuildStage.Place(dimension, json.get(X).getAsInt(), json.get(Y).getAsInt(), json.get(Z).getAsInt(),
                json.get(TURNS).getAsInt(), null, null,
                json.has(FILL) ? new BuildStage.Footing(json.get(DEPTH).getAsInt(), TbId.parse(json.get(FILL).getAsString())) : null);
        BuildRequest request = BuildCodec.decode(json, new BuildSite.At(place.x(), place.y(), place.z(), place.quarterTurns(), dimension));
        BuildJob job = new BuildJob(request, place, json.has(VILLAGE) ? Village.parse(json.get(VILLAGE).getAsString()).orElse(null) : null);
        job.starter = json.has(STARTER) ? UUID.fromString(json.get(STARTER).getAsString()) : null;
        if (json.has(STEP)) {
            job.enter(Math.max(0, Math.min(json.get(STEP).getAsInt(), request.steps().size() - 1)));
            JsonArray counts = json.getAsJsonArray(SUPPLIED);
            for (int i = 0; i < Math.min(counts.size(), job.supplied.length); i++) {
                job.supplied[i] = counts.get(i).getAsInt();
            }
            job.copied = json.get(COPIED).getAsBoolean();
            json.getAsJsonArray(ARRIVED).forEach(entity -> job.arrived.add(entity.getAsString()));
        }
        job.progress(json.get(CURSOR).getAsInt(), json.get(TOTAL).getAsInt());
        job.state(State.valueOf(json.get(STATE).getAsString()));
        return job;
    }
}
