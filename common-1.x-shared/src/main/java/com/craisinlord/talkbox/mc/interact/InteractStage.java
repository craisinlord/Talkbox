package com.craisinlord.talkbox.mc.interact;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

public final class InteractStage {
    private InteractStage() {}

    // armor stands only answer the interactAt pass, everything else the plain one. otherwise npcs open twice
    public static boolean handles(Entity target, boolean atPosition) {
        return target instanceof ArmorStand == atPosition;
    }
}
