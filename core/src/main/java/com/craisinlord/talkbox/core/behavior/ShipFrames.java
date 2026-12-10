package com.craisinlord.talkbox.core.behavior;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.sequence.Vec3;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.UUID;

public final class ShipFrames {
    public interface Frames {
        Optional<Vec3> resolve(TbId dimension, String ship, Vec3 offset);

        Optional<PlaceRef.Point> anchor(TbId dimension, Vec3 pos);

        default Optional<String> carrying(UUID entity) {
            return Optional.empty();
        }

        default OptionalDouble distance(String ship, UUID entity) {
            return OptionalDouble.empty();
        }

        default OptionalDouble speed(TbId dimension, String ship) {
            return OptionalDouble.empty();
        }
    }

    private static volatile Frames frames;

    private ShipFrames() {}

    public static void install(Frames installed) {
        frames = installed;
    }

    public static Optional<Vec3> resolve(TbId dimension, String ship, Vec3 offset) {
        Frames current = frames;
        return current == null ? Optional.empty() : current.resolve(dimension, ship, offset);
    }

    public static Optional<Vec3> resolve(PlaceRef.Point point, TbId fallbackDimension) {
        if (!point.onShip()) {
            return Optional.of(point.pos());
        }
        return resolve(point.dimension() == null ? fallbackDimension : point.dimension(), point.ship(), point.pos());
    }

    public static boolean installed() {
        return frames != null;
    }

    public static Optional<String> carrying(UUID entity) {
        Frames current = frames;
        return current == null || entity == null ? Optional.empty() : current.carrying(entity);
    }

    public static OptionalDouble distance(String ship, UUID entity) {
        Frames current = frames;
        return current == null || entity == null ? OptionalDouble.empty() : current.distance(ship, entity);
    }

    public static OptionalDouble speed(TbId dimension, String ship) {
        Frames current = frames;
        return current == null ? OptionalDouble.empty() : current.speed(dimension, ship);
    }

    public static PlaceRef.Point anchor(Vec3 pos, TbId dimension) {
        Frames current = frames;
        if (current == null || pos == null) {
            return new PlaceRef.Point(pos, dimension);
        }
        return current.anchor(dimension, pos).orElseGet(() -> new PlaceRef.Point(pos, dimension));
    }
}
