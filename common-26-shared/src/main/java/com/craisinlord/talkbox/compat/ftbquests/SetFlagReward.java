package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.api.Value;
import com.craisinlord.talkbox.core.api.server.TalkboxServerApi;
import de.marhali.json5.Json5Object;
import dev.ftb.mods.ftblibrary.client.config.EditableConfigGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.reward.Reward;
import dev.ftb.mods.ftbquests.quest.reward.RewardType;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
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
    public void writeData(Json5Object data, HolderLookup.Provider provider) {
        super.writeData(data, provider);
        data.addProperty("flag", flag);
        if (!DEFAULT_VALUE.equals(value)) {
            data.addProperty("value", value);
        }
    }

    @Override
    public void readData(Json5Object data, HolderLookup.Provider provider) {
        super.readData(data, provider);
        flag = FtbAccess.string(data, "flag").trim();
        value = data.has("value") ? FtbAccess.string(data, "value").trim() : DEFAULT_VALUE;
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
    public void fillConfigGroup(EditableConfigGroup config) {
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
