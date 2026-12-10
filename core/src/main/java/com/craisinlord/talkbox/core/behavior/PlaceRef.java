package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Objects;

public sealed interface PlaceRef {
    String HOME_NAME = "home";
    String HERE_NAME = "here";
    String PLAYER_NAME = "player";
    String NPC_NAME = "npc";

    PlaceRef HOME = new Home();
    PlaceRef HERE = new Here();
    PlaceRef PLAYER = new Player();

    record Point(Vec3 pos, TbId dimension, String ship) implements PlaceRef {
        public Point {
            Objects.requireNonNull(pos, "pos");
        }

        public Point(Vec3 pos, TbId dimension) {
            this(pos, dimension, null);
        }

        public boolean onShip() {
            return ship != null;
        }

        @Override
        public String toString() {
            return (ship == null ? "" : ship + ":") + pos.x() + "," + pos.y() + "," + pos.z() + (dimension == null ? "" : "@" + dimension);
        }
    }

    record Named(String name) implements PlaceRef {
        public Named {
            Objects.requireNonNull(name, "name");
        }

        @Override
        public String toString() {
            return name;
        }
    }

    record Home() implements PlaceRef {
        @Override
        public String toString() {
            return HOME_NAME;
        }
    }

    record Here() implements PlaceRef {
        @Override
        public String toString() {
            return HERE_NAME;
        }
    }

    record Player() implements PlaceRef {
        @Override
        public String toString() {
            return PLAYER_NAME;
        }
    }

    record Relative(PlaceRef base, Vec3 offset) implements PlaceRef {
        public Relative {
            Objects.requireNonNull(base, "base");
            Objects.requireNonNull(offset, "offset");
        }

        @Override
        public String toString() {
            return base + "+" + offset.x() + "," + offset.y() + "," + offset.z();
        }
    }

    static boolean isReserved(String name) {
        return HOME_NAME.equals(name) || HERE_NAME.equals(name) || PLAYER_NAME.equals(name);
    }

    default PlaceRef root() {
        return this instanceof Relative relative ? relative.base().root() : this;
    }
}
