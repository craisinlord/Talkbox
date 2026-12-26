package com.craisinlord.talkbox.core.village;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Optional;

public interface VillageLink {
    VillageLink NONE = new VillageLink() {
        @Override
        public Optional<Village> village() {
            return Optional.empty();
        }

        @Override
        public Optional<Village> village(TbId structure) {
            return Optional.empty();
        }
    };

    Optional<Village> village();

    Optional<Village> village(TbId structure);

    default void missed(String variable) {}

    static VillageLink of(Village village) {
        if (village == null) {
            return NONE;
        }
        return new VillageLink() {
            @Override
            public Optional<Village> village() {
                return Optional.of(village);
            }

            @Override
            public Optional<Village> village(TbId structure) {
                return Optional.of(village).filter(known -> known.structure().equals(structure));
            }
        };
    }
}
