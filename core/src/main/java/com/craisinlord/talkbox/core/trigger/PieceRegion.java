package com.craisinlord.talkbox.core.trigger;

import com.craisinlord.talkbox.core.sequence.Vec3;
import com.craisinlord.talkbox.core.world.LocalArea;
import com.craisinlord.talkbox.core.world.PieceFrame;
import com.craisinlord.talkbox.core.world.PieceMatcher;
import java.util.Objects;

public record PieceRegion(IdMatcher structure, PieceMatcher piece, LocalArea area) {
    public PieceRegion {
        Objects.requireNonNull(structure, "structure");
    }

    public boolean matches(PieceFrame frame) {
        return structure.matches(frame.structure(), frame.structureTags()) && (piece == null || piece.matches(frame.template()));
    }

    public boolean contains(PieceFrame frame, double x, double y, double z) {
        if (!matches(frame) || !frame.contains(x, y, z)) {
            return false;
        }
        if (area == null) {
            return true;
        }
        Vec3 local = frame.toLocal(x, y, z);
        return area.contains(local.x(), local.y(), local.z());
    }

    public String describe() {
        return structure + (piece == null ? "" : " piece " + piece) + (area == null ? "" : area instanceof LocalArea.Sphere ? " (local sphere)" : " (local box)");
    }
}
