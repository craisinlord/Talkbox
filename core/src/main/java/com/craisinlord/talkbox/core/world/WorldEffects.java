package com.craisinlord.talkbox.core.world;

import com.craisinlord.talkbox.core.api.event.ReceivedItem;
import com.craisinlord.talkbox.core.api.TbId;
import java.util.List;

public interface WorldEffects {
    List<ReceivedItem> giveItem(ItemStackSpec stack);

    default boolean canGiveItem(ItemStackSpec stack) {
        return true;
    }

    int takeItems(ItemMatcher matcher, int count);

    default boolean takeAllItems(List<ItemTake> takes) {
        for (int i = 0; i < takes.size(); i++) {
            ItemTake take = takes.get(i);
            int taken = takeItems(take.matcher(), take.count());
            if (taken < take.count()) {
                giveBack(take.matcher(), taken);
                for (int earlier = 0; earlier < i; earlier++) {
                    giveBack(takes.get(earlier).matcher(), takes.get(earlier).count());
                }
                return false;
            }
        }
        return true;
    }

    private void giveBack(ItemMatcher matcher, int count) {
        if (count > 0 && !matcher.tag()) {
            giveItem(new ItemStackSpec(matcher.id(), count, matcher.components()));
        }
    }

    List<ReceivedItem> giveLootTable(TbId lootTable);

    void giveExperience(int points, boolean levels);

    void runCommand(String command, boolean asPlayer);

    void runFunction(TbId function);

    void playSound(TbId sound, float volume, float pitch);

    void grantAdvancement(TbId advancement);

    void showToast(String titleKeyOrText, String subtitleKeyOrText, ItemStackSpec icon);

    void npcGesture(String gesture);

    default void npcGesture(String gesture, int ticks) {
        npcGesture(gesture);
    }

    void npcEmote(String emote);

    default int takeHeldItem(int count) {
        return 0;
    }
}
