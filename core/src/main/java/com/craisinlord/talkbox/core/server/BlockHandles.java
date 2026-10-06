package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.state.store.BlockLocation;
import java.util.Optional;

public final class BlockHandles {
    private BlockHandles() {}

    public static String format(BlockLocation location) {
        return location.toString();
    }

    public static Optional<BlockLocation> parse(String handle) {
        if (handle == null) {
            return Optional.empty();
        }
        int at = handle.lastIndexOf('@');
        if (at <= 0) {
            return Optional.empty();
        }
        TbId dimension = TbId.tryParse(handle.substring(0, at).trim(), "minecraft");
        String[] parts = handle.substring(at + 1).split(",");
        if (dimension == null || parts.length != 3) {
            return Optional.empty();
        }
        try {
            return Optional.of(new BlockLocation(dimension,
                    Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()), Integer.parseInt(parts[2].trim())));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
