package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.world.ItemMatcher;
import com.craisinlord.talkbox.core.world.ItemStackSpec;
import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.world.WorldEffects;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.List;
import java.util.OptionalInt;

final class NullWorld implements WorldView, WorldEffects {
    static final NullWorld INSTANCE = new NullWorld();
    private static final TbId OVERWORLD = TbId.of("minecraft", "overworld");
    private static final TbId PLAINS = TbId.of("minecraft", "plains");

    private NullWorld() {}

    @Override
    public int countItems(ItemMatcher matcher) {
        return 0;
    }

    @Override
    public boolean hasAdvancement(TbId advancement) {
        return false;
    }

    @Override
    public int killCount(TbId entityType) {
        return 0;
    }

    @Override
    public int statistic(TbId statType, TbId value) {
        return 0;
    }

    @Override
    public OptionalInt score(String objective) {
        return OptionalInt.empty();
    }

    @Override
    public long dayTime() {
        return 0;
    }

    @Override
    public long day() {
        return 0;
    }

    @Override
    public TbId dimension() {
        return OVERWORLD;
    }

    @Override
    public TbId biome() {
        return PLAINS;
    }

    @Override
    public boolean isRaining() {
        return false;
    }

    @Override
    public boolean isThundering() {
        return false;
    }

    @Override
    public int experienceLevel() {
        return 0;
    }

    @Override
    public boolean testPredicate(TbId predicate) {
        return false;
    }

    @Override
    public boolean isModLoaded(String modId) {
        return false;
    }

    @Override
    public double distanceToNpc() {
        return Double.NaN;
    }

    @Override
    public List<ReceivedItem> giveItem(ItemStackSpec stack) {
        return List.of();
    }

    @Override
    public int takeItems(ItemMatcher matcher, int count) {
        return 0;
    }

    @Override
    public List<ReceivedItem> giveLootTable(TbId lootTable) {
        return List.of();
    }

    @Override
    public void giveExperience(int points, boolean levels) {}

    @Override
    public void runCommand(String command, boolean asPlayer) {}

    @Override
    public void runFunction(TbId function) {}

    @Override
    public void playSound(TbId sound, float volume, float pitch) {}

    @Override
    public void grantAdvancement(TbId advancement) {}

    @Override
    public void showToast(String titleKeyOrText, String subtitleKeyOrText, ItemStackSpec icon) {}

    @Override
    public void npcGesture(String gesture) {}

    @Override
    public void npcEmote(String emote) {}
}
