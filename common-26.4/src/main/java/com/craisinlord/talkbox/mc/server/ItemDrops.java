package com.craisinlord.talkbox.mc.server;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;

public final class ItemDrops {
    private ItemDrops() {}

    public static ItemEntity drop(ServerPlayer player, ItemStack stack) {
        return player.drop(stack, false, Prediction.SERVER_ONLY);
    }
}
