package com.craisinlord.talkbox.compat.ftbquests;

import com.craisinlord.talkbox.core.api.TbId;
import dev.ftb.mods.ftblibrary.config.ConfigGroup;
import dev.ftb.mods.ftbquests.quest.Quest;
import dev.ftb.mods.ftbquests.quest.TeamData;
import dev.ftb.mods.ftbquests.quest.task.AbstractBooleanTask;
import dev.ftb.mods.ftbquests.quest.task.TaskType;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class TalkToNpcTask extends AbstractBooleanTask {
    private String npc = "";
    private String dialogue = "";
    private String node = "";

    public TalkToNpcTask(long id, Quest quest) {
        super(id, quest);
    }

    @Override
    public TaskType getType() {
        return FtbQuestsIntegration.talkToNpcType();
    }

    boolean matches(TbId talkedTo, TbId currentDialogue, String reachedNode) {
        boolean wantsNode = !node.isEmpty();
        if (wantsNode != (reachedNode != null)) {
            return false;
        }
        if (wantsNode && !node.equals(reachedNode)) {
            return false;
        }
        if (npc.isEmpty() && dialogue.isEmpty()) {
            return false;
        }
        return (npc.isEmpty() || sameId(npc, talkedTo)) && (dialogue.isEmpty() || sameId(dialogue, currentDialogue));
    }

    private static boolean sameId(String configured, TbId actual) {
        return actual != null && actual.equals(TbId.tryParse(configured, TbId.DEFAULT_NAMESPACE));
    }

    @Override
    public void writeData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.writeData(nbt, provider);
        nbt.putString("npc", npc);
        if (!dialogue.isEmpty()) {
            nbt.putString("dialogue", dialogue);
        }
        if (!node.isEmpty()) {
            nbt.putString("node", node);
        }
    }

    @Override
    public void readData(CompoundTag nbt, HolderLookup.Provider provider) {
        super.readData(nbt, provider);
        npc = nbt.getString("npc").trim();
        dialogue = nbt.getString("dialogue").trim();
        node = nbt.getString("node").trim();
    }

    @Override
    public void writeNetData(RegistryFriendlyByteBuf buffer) {
        super.writeNetData(buffer);
        buffer.writeUtf(npc);
        buffer.writeUtf(dialogue);
        buffer.writeUtf(node);
    }

    @Override
    public void readNetData(RegistryFriendlyByteBuf buffer) {
        super.readNetData(buffer);
        npc = buffer.readUtf();
        dialogue = buffer.readUtf();
        node = buffer.readUtf();
    }

    @Override
    public void fillConfigGroup(ConfigGroup config) {
        super.fillConfigGroup(config);
        config.addString("npc", npc, value -> npc = value.trim(), "").setNameKey("talkbox.ftbquests.config.npc");
        config.addString("dialogue", dialogue, value -> dialogue = value.trim(), "").setNameKey("talkbox.ftbquests.config.dialogue");
        config.addString("node", node, value -> node = value.trim(), "").setNameKey("talkbox.ftbquests.config.node");
    }

    @Override
    public Component getAltTitle() {
        String target = npc.isEmpty() ? dialogue : npc;
        if (target.isEmpty()) {
            return super.getAltTitle();
        }
        return Component.translatable("talkbox.ftbquests.task.talk_to_npc.title", target);
    }

    @Override
    public boolean canSubmit(TeamData teamData, ServerPlayer player) {
        return false;
    }
}
