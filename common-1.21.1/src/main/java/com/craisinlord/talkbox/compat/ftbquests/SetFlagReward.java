package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class SetFlagReward extends Reward {
    private static final String DEFAULT_VALUE = "true";

    private String flag = "";
    private String value = DEFAULT_VALUE;

    public SetFlagReward(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public RewardType getType() {
        return FtbQuestsIntegration.setFlagType();
    }

    @Override
    public boolean claim(ServerPlayer player, boolean notify) {
        if (flag.isEmpty()) {
            return false;
        }
        UUID id = player.getUUID();
        String name = flag;
        Value set = FtbAccess.parseValue(value);
        return TalkboxServerApi.whenLoaded(id, () -> TalkboxServerApi.setVariable(id, name, set));
    }

    @Override
    public void writeData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.writeData(nbt, provider);
        nbt.putString("flag", flag);
        if (!DEFAULT_VALUE.equals(value)) {
            nbt.putString("value", value);
        }
    }

    @Override
    public void readData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.readData(nbt, provider);
        flag = nbt.getString("flag").trim();
        value = nbt.contains("value") ? nbt.getString("value").trim() : DEFAULT_VALUE;
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(flag);
        buffer.writeUtf(value);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        flag = buffer.readUtf();
        value = buffer.readUtf();
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("flag", flag, input -> flag = input.trim(), "").setNameKey("talkbox.ftbquests.config.flag");
        config.addString("value", value, input -> value = input.trim(), DEFAULT_VALUE).setNameKey("talkbox.ftbquests.config.value");
    }

    @Override
    public Component getAltTitle() {
        if (flag.isEmpty()) {
            return super.getAltTitle();
        }
        return Component.translatable("talkbox.ftbquests.reward.set_flag.title", flag, value);
    }
}
