package com.craisinlord.talkbox.core.ability;

import java.util.List;

public record NpcAbilities(MountSpec mount, PetSpec pet, List<CurioSpec> curios) {
    public static final NpcAbilities NONE = new NpcAbilities(null, null, List.of());

    public NpcAbilities {
        curios = curios == null ? List.of() : List.copyOf(curios);
    }

    public boolean isEmpty() {
        return mount == null && pet == null && curios.isEmpty();
    }

    public NpcAbilities withMount(MountSpec replacement) {
        return new NpcAbilities(replacement, pet, curios);
    }
}
