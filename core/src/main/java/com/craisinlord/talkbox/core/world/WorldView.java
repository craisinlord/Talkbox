package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

public interface WorldView {
    int countItems(ItemMatcher matcher);

    default int countStoredItems(ItemMatcher matcher) {
        return 0;
    }

    default List<ItemGroup> findItems(ItemMatcher matcher, int count) {
        return ItemGroup.of(matcher, count);
    }

    boolean hasAdvancement(TbId advancement);

    int killCount(TbId entityType);

    int statistic(TbId statType, TbId value);

    OptionalInt score(String objective);

    long dayTime();

    default long questDayTime() {
        return dayTime();
    }

    long day();

    TbId dimension();

    TbId biome();

    boolean isRaining();

    boolean isThundering();

    int experienceLevel();

    boolean testPredicate(TbId predicate);

    boolean isModLoaded(String modId);

    double distanceToNpc();

    default boolean isInBiomeTag(TbId tag) {
        return false;
    }

    default int killCountForTag(TbId entityTag) {
        return 0;
    }

    default Optional<HeldStack> heldItem() {
        return Optional.empty();
    }
}
