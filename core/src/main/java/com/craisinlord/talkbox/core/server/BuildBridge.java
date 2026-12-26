package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.behavior.BehaviorPlan;
import com.craisinlord.talkbox.core.behavior.PlaceRef;
import com.craisinlord.talkbox.core.behavior.Then;
import com.craisinlord.talkbox.core.construct.BuildControl;
import com.craisinlord.talkbox.core.construct.BuildFinder;
import com.craisinlord.talkbox.core.construct.BuildJob;
import com.craisinlord.talkbox.core.construct.BuildMemory;
import com.craisinlord.talkbox.core.construct.BuildRequest;
import com.craisinlord.talkbox.core.construct.BuildSite;
import com.craisinlord.talkbox.core.construct.BuildStage;
import com.craisinlord.talkbox.core.construct.BuildStatus;
import com.craisinlord.talkbox.core.construct.BuildView;
import com.craisinlord.talkbox.core.construct.Lands;
import com.craisinlord.talkbox.core.construct.Resident;
import com.craisinlord.talkbox.core.load.ContentKey;
import com.craisinlord.talkbox.core.load.ContentSet;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.platform.ServerPlatform;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.state.VariableScope;
import com.craisinlord.talkbox.core.village.Village;
import com.craisinlord.talkbox.core.village.VillageLink;
import com.craisinlord.talkbox.core.world.WorldEffects;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

public final class BuildBridge implements ServerService {
    private static final int RETRY_TICKS = 20;
    private static final int SEARCH_AGAIN_TICKS = 600;
    private static final String FOUND = "/placed";
    private static final String MINECRAFT = "minecraft";

    private final TalkboxServer server;
    private BuildStage stage;
    private boolean unchecked = true;
    private List<String> problems = List.of();

    BuildBridge(TalkboxServer server) {
        this.server = server;
    }

    @Override
    public String serviceName() {
        return "builds";
    }

    @Override
    public void contentReloaded(ContentSet content) {
        unchecked = true;
    }

    @Override
    public void stop() {
        if (stage != null && server.isStarted()) {
            for (BuildJob job : jobs()) {
                try {
                    stage.rest(job.key());
                } catch (RuntimeException e) {
                    server.platform().log().error("Talkbox could not send home the crew of " + job.key(), e);
                }
            }
            server.behaviors().service().clear();
        }
        stage = null;
        unchecked = true;
    }

    BuildView view(VillageLink link) {
        return (id, village) -> find(id, village, link).map(BuildJob::status).orElse(BuildStatus.NOT_STARTED);
    }

    BuildControl control(UUID player, VillageLink link) {
        return new BuildControl() {
            @Override
            public Outcome start(BuildRequest request) {
                Optional<ServerPlatform.Spot> spot = server.platform().spotOf(player);
                Outcome outcome;
                if (spot.isEmpty()) {
                    outcome = new Outcome(false, "The player is not in a world");
                } else {
                    ServerPlatform.Spot at = spot.get();
                    outcome = BuildBridge.this.start(request, TbId.parse(at.dimension(), MINECRAFT), new Vec3(at.x(), at.y(), at.z()), link, false, player);
                }
                if (outcome.started()) {
                    server.platform().log().info("Talkbox: " + outcome.message());
                } else {
                    server.platform().log().warn("Talkbox build " + request.id() + ": " + outcome.message());
                }
                return outcome;
            }

            @Override
            public int supply(TbId id, TbId village, WorldEffects from) {
                BuildJob job = find(id, village, link).orElse(null);
                if (job == null) {
                    server.platform().log().warn("Talkbox could not supply the build " + id + ": it has not been started here");
                    return 0;
                }
                int taken = job.supply(from::takeItems);
                if (taken > 0) {
                    changed();
                }
                return taken;
            }
        };
    }

    private Optional<BuildJob> find(TbId id, TbId structure, VillageLink link) {
        if (!server.isStarted()) {
            return Optional.empty();
        }
        Village village = (structure == null ? link.village() : link.village(structure)).orElse(null);
        BuildJob loose = null;
        for (BuildJob job : memory().jobs()) {
            if (!job.id().equals(id)) {
                continue;
            }
            if (village != null && village.equals(job.village())) {
                return Optional.of(job);
            }
            if (structure == null && job.village() == null) {
                loose = job;
            }
        }
        return Optional.ofNullable(loose);
    }

    public BuildControl.Outcome start(BuildRequest request, TbId dimension, Vec3 near, boolean again) {
        return start(request, dimension, near, VillageLink.NONE, again);
    }

    public BuildControl.Outcome start(BuildRequest request, TbId dimension, Vec3 near, VillageLink link, boolean again) {
        return start(request, dimension, near, link, again, null);
    }

    public BuildControl.Outcome start(BuildRequest request, TbId dimension, Vec3 near, VillageLink link, boolean again, UUID starter) {
        if (!server.isStarted()) {
            return new BuildControl.Outcome(false, "The server is not running");
        }
        Village wanted = (request.village() == null ? link.village() : link.village(request.village())).orElse(null);
        if (request.village() != null && wanted == null) {
            return new BuildControl.Outcome(false, "The player has not been to a " + request.village() + " yet");
        }
        BuildStage.Place place = stage().locate(request, dimension, near, wanted);
        if (!place.found()) {
            return new BuildControl.Outcome(false, place.problem());
        }
        Village village = place.village() == null ? wanted : place.village();
        if (request.flag() != null && request.flag().scope() == VariableScope.VILLAGE && village == null) {
            return new BuildControl.Outcome(false, "Its flag " + request.flag() + " needs a village, and there is none here");
        }
        String key = BuildJob.key(request.id(), place);
        BuildJob known = request.site() instanceof BuildSite.Find ? settled(request.id(), place.dimension(), village) : memory().job(key).orElse(null);
        if (known != null) {
            key = known.key();
            place = new BuildStage.Place(known.dimension(), known.x(), known.y(), known.z(), known.quarterTurns(), null, known.village(), known.footing());
        }
        if (known != null && known.state() == BuildJob.State.SEARCHING) {
            return new BuildControl.Outcome(true, request.id() + " is still looking for a free place");
        }
        if (known != null && known.state() == BuildJob.State.UNDOING) {
            return new BuildControl.Outcome(false, request.id() + " is still being taken down");
        }
        if (known != null && known.state() == BuildJob.State.GATHERING) {
            return new BuildControl.Outcome(true, request.id() + " is waiting for materials");
        }
        if (known != null && known.state() == BuildJob.State.BUILDING) {
            return new BuildControl.Outcome(true, request.id() + " is already being built (" + known.percent() + "%)");
        }
        if (known != null && !again) {
            return new BuildControl.Outcome(true, request.id() + " is already built there");
        }
        stage().forget(key);
        BuildRequest settled = known != null && request.site() instanceof BuildSite.Find ? request.at(known.request().site()) : request;
        BuildJob job = new BuildJob(settled, place, village);
        job.starter(starter);
        if (known != null) {
            job.copied(known.copied());
            job.arrived(known.arrived());
        }
        memory().put(job);
        changed();
        if (job.state() == BuildJob.State.SEARCHING) {
            return new BuildControl.Outcome(true, "Looking for a free place for " + request.id() + " around " + place.x() + " " + place.z() + " in "
                    + place.dimension());
        }
        return new BuildControl.Outcome(true, (job.state() == BuildJob.State.GATHERING ? "Waiting for the materials of " : "Building ") + request.id()
                + " at " + place.x() + " " + place.y() + " " + place.z() + " in " + place.dimension());
    }

    private BuildJob settled(TbId id, TbId dimension, Village village) {
        for (BuildJob job : memory().jobs()) {
            if (job.id().equals(id) && (village == null ? job.village() == null && job.dimension().equals(dimension) : village.equals(job.village()))) {
                return job;
            }
        }
        return null;
    }

    public Optional<StructureFrame> frame(UUID player, TbId id) {
        BuildJob job = server.online(player).flatMap(online -> find(id, null, server.villages().link(online, null))).or(() -> server.platform().spotOf(player)
                .flatMap(at -> nearest(id, TbId.parse(at.dimension(), MINECRAFT), new Vec3(at.x(), at.y(), at.z())))).orElse(null);
        return job == null || job.state() == BuildJob.State.SEARCHING ? Optional.empty() : stage().frame(job);
    }

    public List<BuildJob> jobs() {
        return server.isStarted() ? List.copyOf(memory().jobs()) : List.of();
    }

    private Optional<BuildJob> nearest(TbId id, TbId dimension, Vec3 near) {
        BuildJob best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BuildJob job : jobs()) {
            double distance = new Vec3(job.x(), job.y(), job.z()).distanceTo(near);
            if (job.id().equals(id) && job.dimension().equals(dimension) && distance < bestDistance) {
                best = job;
                bestDistance = distance;
            }
        }
        return Optional.ofNullable(best);
    }

    public BuildControl.Outcome supplyAll(TbId id, TbId dimension, Vec3 near) {
        BuildJob job = nearest(id, dimension, near).orElse(null);
        if (job == null) {
            return new BuildControl.Outcome(false, "There is no build " + id + " in this dimension");
        }
        if (job.state() != BuildJob.State.GATHERING) {
            return new BuildControl.Outcome(false, id + " needs nothing right now");
        }
        String step = job.step().id();
        job.supply((item, count) -> count);
        changed();
        return new BuildControl.Outcome(true, "Brought everything for the stage " + step + " of " + id);
    }

    public BuildControl.Outcome reset(TbId id, TbId dimension, Vec3 near) {
        BuildJob job = nearest(id, dimension, near).orElse(null);
        if (job == null) {
            return new BuildControl.Outcome(false, "There is no build " + id + " in this dimension");
        }
        if (job.state() == BuildJob.State.UNDOING) {
            return new BuildControl.Outcome(true, id + " is already being taken down");
        }
        boolean touched = job.total() > 0;
        if (touched && job.request().replaces() == null && !job.copied()) {
            return new BuildControl.Outcome(false, "Talkbox has no copy of what stood there before " + id);
        }
        stage().forget(job.key());
        if (job.request().flag() != null) {
            server.setShared(job.request().flag(), job.village(), null);
        }
        if (touched) {
            job.state(BuildJob.State.UNDOING);
            job.progress(0, 0);
        } else {
            memory().remove(job.key());
        }
        changed();
        return new BuildControl.Outcome(true, "Took back " + id + " at " + job.x() + " " + job.y() + " " + job.z()
                + (job.request().flag() == null ? "" : " and cleared " + job.request().flag()));
    }

    public List<String> problems() {
        return problems;
    }

    private void check() {
        unchecked = false;
        ContentSet content = server.content().content();
        BuildFinder finder = new BuildFinder();
        Set<String> found = new LinkedHashSet<>();
        for (ContentKey key : content.keys()) {
            Object value = content.value(key).orElse(null);
            for (BuildRequest request : finder.in(value)) {
                List<String> wrong = new ArrayList<>(stage().check(request));
                Set<TbId> npcs = new LinkedHashSet<>(request.crew().npcs());
                request.residents().stream().map(Resident::npc).filter(npc -> npc != null).forEach(npcs::add);
                npcs.stream().filter(npc -> content.npc(npc).isEmpty()).forEach(npc -> wrong.add("there is no NPC " + npc));
                wrong.forEach(problem -> found.add("WARNING [" + key + "] Build " + request.id() + ": " + problem));
            }
        }
        problems = List.copyOf(found);
        problems.forEach(problem -> server.platform().log().warn("Talkbox " + problem));
    }

    void tick() {
        if (unchecked) {
            check();
        }
        for (BuildJob job : new ArrayList<>(memory().jobs())) {
            switch (job.state()) {
                case SEARCHING -> search(job);
                case BUILDING -> {
                    if (open(job)) {
                        build(job);
                    }
                }
                case UNDOING -> undo(job);
                case FINISHED -> {
                    if (server.ticks() % RETRY_TICKS == 0) {
                        announce(job);
                    }
                }
                default -> {}
            }
        }
    }

    private void search(BuildJob job) {
        if (server.ticks() < job.nextCheck()) {
            return;
        }
        BuildStage.Place place;
        try {
            place = stage().search(job, memory().jobs()).orElse(null);
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not look for a place for " + job.id(), e);
            place = BuildStage.Place.problem("the search failed");
        }
        if (place == null) {
            return;
        }
        if (!place.found()) {
            job.nextCheck(server.ticks() + SEARCH_AGAIN_TICKS);
            block(job, place.problem());
            return;
        }
        BuildSite site = new BuildSite.At(place.x(), place.y(), place.z(), place.quarterTurns(), place.dimension());
        BuildJob placed = new BuildJob(job.request().at(site), place, job.village());
        placed.starter(job.starter());
        stage().forget(job.key());
        memory().remove(job.key());
        memory().put(placed);
        changed();
        server.platform().log().info("Talkbox found a place for " + job.id() + " at " + place.x() + " " + place.y() + " " + place.z());
        tell(placed, TbId.of(job.id().namespace(), job.id().path() + FOUND));
    }

    private boolean open(BuildJob job) {
        if (job.request().ignoreClaims()) {
            return true;
        }
        if (server.ticks() >= job.nextCheck()) {
            job.nextCheck(server.ticks() + RETRY_TICKS);
            block(job, Lands.GLOBAL.closedTo(job.starter(), job.dimension(), stage().chunks(job)) ? "someone else claimed the land" : "");
        }
        return job.blocked().isEmpty();
    }

    private void block(BuildJob job, String reason) {
        if (!job.blocked(reason)) {
            return;
        }
        server.refreshMarkers(null);
        if (!reason.isEmpty()) {
            stage().rest(job.key());
            server.platform().log().warn("Talkbox build " + job.id() + " is waiting: " + reason);
        }
    }

    private void build(BuildJob job) {
        BuildStage.Progress progress = attempt(job, () -> stage().advance(job, job.takeBudget()));
        if (progress.status() == BuildStage.Status.FAILED) {
            giveUp(job, progress);
        } else if (progress.status() == BuildStage.Status.STEP) {
            TbId event = TbId.of(job.id().namespace(), job.id().path() + "/" + job.step().id());
            job.nextStep();
            if (job.state() == BuildJob.State.GATHERING) {
                stage().rest(job.key());
            }
            changed();
            tell(job, event);
        } else if (progress.status() == BuildStage.Status.FINISHED) {
            server.platform().log().info("Talkbox finished the build " + job.key() + (progress.message().isEmpty() ? "" : ": " + progress.message()));
            job.state(BuildJob.State.FINISHED);
            changed();
            moveIn(job);
            stage().forget(job.key());
            changed();
            announce(job);
        }
    }

    private void moveIn(BuildJob job) {
        try {
            for (NpcHandle npc : stage().moveIn(job)) {
                server.behaviors().service().setHome(npc, PlaceRef.HERE, null);
            }
        } catch (RuntimeException e) {
            server.platform().log().error("Talkbox could not move everyone into the build " + job.key(), e);
        }
    }

    private void undo(BuildJob job) {
        BuildStage.Progress progress = attempt(job, () -> stage().undo(job));
        if (progress.status() == BuildStage.Status.FAILED) {
            giveUp(job, progress);
        } else if (progress.status() == BuildStage.Status.FINISHED) {
            server.platform().log().info("Talkbox took back the build " + job.key() + (progress.message().isEmpty() ? "" : ": " + progress.message()));
            stage().forget(job.key());
            memory().remove(job.key());
            changed();
        }
    }

    private BuildStage.Progress attempt(BuildJob job, Supplier<BuildStage.Progress> work) {
        BuildStage.Progress progress;
        try {
            progress = work.get();
        } catch (RuntimeException e) {
            progress = new BuildStage.Progress(BuildStage.Status.FAILED, job.cursor(), job.total(), e.toString());
            server.platform().log().error("Talkbox build " + job.key() + " failed", e);
        }
        if (progress.cursor() != job.cursor() || progress.total() != job.total()) {
            job.progress(progress.cursor(), progress.total());
            changed();
        }
        return progress;
    }

    private void giveUp(BuildJob job, BuildStage.Progress progress) {
        server.platform().log().warn("Talkbox gave up on the build " + job.key() + ": " + progress.message());
        stage().forget(job.key());
        memory().remove(job.key());
        changed();
    }

    private void announce(BuildJob job) {
        if (server.readyPlayers().isEmpty()) {
            return;
        }
        job.state(BuildJob.State.DONE);
        changed();
        if (job.request().flag() != null) {
            server.setShared(job.request().flag(), job.village(), Value.of(true));
        }
        tell(job, job.id());
    }

    private void tell(BuildJob job, TbId event) {
        List<UUID> ready = server.readyPlayers();
        for (UUID player : stage().witnesses(job)) {
            if (ready.contains(player)) {
                server.react("build event", () -> {
                    server.postSequenceEvent(player, event);
                    server.postEvent(player, event);
                });
            }
        }
        server.refreshMarkers(null);
    }

    private BuildStage stage() {
        if (stage == null) {
            stage = server.platform().buildStage();
            stage.foreman(new BuildStage.Foreman() {
                @Override
                public boolean walk(NpcHandle npc, Vec3 target) {
                    TbId dimension = server.behaviors().stage().npcDimension(npc).orElse(null);
                    server.behaviors().service().walkTo(npc, new PlaceRef.Point(target, dimension), BehaviorPlan.DEFAULT_SPEED, Then.STAY, null, false);
                    return true;
                }

                @Override
                public void release(NpcHandle npc) {
                    server.behaviors().service().stop(npc, Then.RESUME);
                    server.npcViews().sharedEquipmentChanged(npc);
                }
            });
        }
        return stage;
    }

    private BuildMemory memory() {
        return server.storage().world().sections().get(BuildMemory.SECTION);
    }

    private void changed() {
        server.storage().world().markDirty();
    }
}
