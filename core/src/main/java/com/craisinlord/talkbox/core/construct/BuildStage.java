package com.craisinlord.talkbox.core.construct;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.sequence.StructureFrame;
import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.village.Village;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BuildStage {
    BuildStage NONE = new BuildStage() {
        @Override
        public boolean supported() {
            return false;
        }

        @Override
        public Place locate(BuildRequest request, TbId dimension, Vec3 near, Village village) {
            return Place.problem("Buildings are not supported on this Minecraft version");
        }

        @Override
        public Progress advance(BuildJob job, int blocks) {
            return new Progress(Status.WAITING, job.cursor(), job.total(), "");
        }

        @Override
        public List<UUID> witnesses(BuildJob job) {
            return List.of();
        }

        @Override
        public void forget(String key) {}
    };

    enum Status { WORKING, WAITING, STEP, FINISHED, FAILED }

    record Footing(int depth, TbId block) {}

    record Place(TbId dimension, int x, int y, int z, int quarterTurns, String problem, Village village, Footing footing) {
        public Place(TbId dimension, int x, int y, int z, int quarterTurns, String problem, Village village) {
            this(dimension, x, y, z, quarterTurns, problem, village, null);
        }

        public Place(TbId dimension, int x, int y, int z, int quarterTurns, String problem) {
            this(dimension, x, y, z, quarterTurns, problem, null);
        }

        public static Place problem(String message) {
            return new Place(null, 0, 0, 0, 0, message);
        }

        public boolean found() {
            return problem == null;
        }
    }

    record Progress(Status status, int cursor, int total, String message) {}

    interface Foreman {
        Foreman NONE = new Foreman() {
            @Override
            public boolean walk(NpcHandle npc, Vec3 target) {
                return false;
            }

            @Override
            public void release(NpcHandle npc) {}
        };

        boolean walk(NpcHandle npc, Vec3 target);

        void release(NpcHandle npc);
    }

    default boolean supported() {
        return true;
    }

    default void foreman(Foreman foreman) {}

    Place locate(BuildRequest request, TbId dimension, Vec3 near, Village village);

    Progress advance(BuildJob job, int blocks);

    default Optional<Place> search(BuildJob job, Collection<BuildJob> others) {
        return Optional.of(Place.problem("Buildings are not supported on this Minecraft version"));
    }

    default List<Lands.Chunk> chunks(BuildJob job) {
        return List.of();
    }

    default Optional<StructureFrame> frame(BuildJob job) {
        return Optional.empty();
    }

    default Progress undo(BuildJob job) {
        return new Progress(Status.FAILED, 0, 0, "buildings are not supported on this Minecraft version");
    }

    default List<NpcHandle> moveIn(BuildJob job) {
        return List.of();
    }

    default List<String> check(BuildRequest request) {
        return List.of();
    }

    List<UUID> witnesses(BuildJob job);

    default void rest(String key) {}

    void forget(String key);
}
