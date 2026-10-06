package com.craisinlord.talkbox.core.state.store;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Objects;

public record BlockLocation(TbId dimension, int x, int y, int z) {
    public BlockLocation {
        Objects.requireNonNull(dimension, "dimension");
    }

    @Override
    public String toString() {
        return dimension + "@" + x + "," + y + "," + z;
    }
}
