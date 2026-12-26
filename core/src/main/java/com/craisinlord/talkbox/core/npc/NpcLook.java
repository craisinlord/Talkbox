package com.craisinlord.talkbox.core.npc;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.Objects;

public record NpcLook(String nameJson, String titleJson, String skin, boolean slimArms, String pose, TbId disguise,
        boolean nameplateVisible, boolean showArmor, TbId model, VillagerDress villager) {
    public static final int MAX_TEXT_JSON_CHARS = 2_048;
    private static final int MAX_DRESS_CHARS = VillagerDress.PARTS * (NetLimits.MAX_ID_CHARS + 1);

    public NpcLook {
        Objects.requireNonNull(nameJson, "nameJson");
        titleJson = titleJson == null ? "" : titleJson;
        skin = skin == null ? "" : skin;
        pose = pose == null ? "" : pose;
    }

    public NpcLook(String nameJson, String titleJson, String skin, boolean slimArms, String pose, TbId disguise, boolean nameplateVisible,
            boolean showArmor) {
        this(nameJson, titleJson, skin, slimArms, pose, disguise, nameplateVisible, showArmor, null, null);
    }

    public String plateName() {
        return nameplateVisible ? nameJson : "";
    }

    public String plateTitle() {
        return nameplateVisible ? titleJson : "";
    }

    public static NpcLook read(ByteReader in) throws MalformedMessageException {
        return new NpcLook(in.readString(MAX_TEXT_JSON_CHARS), in.readString(MAX_TEXT_JSON_CHARS), in.readString(NetLimits.MAX_ID_CHARS),
                in.readBoolean(), in.readString(NetLimits.MAX_ID_CHARS), in.readNullableId(), in.readBoolean(),
                in.readBoolean(), in.readNullableId(), VillagerDress.decode(in.readString(MAX_DRESS_CHARS)));
    }

    public void write(ByteWriter out) {
        out.writeString(nameJson, MAX_TEXT_JSON_CHARS);
        out.writeString(titleJson, MAX_TEXT_JSON_CHARS);
        out.writeString(skin, NetLimits.MAX_ID_CHARS);
        out.writeBoolean(slimArms);
        out.writeString(pose, NetLimits.MAX_ID_CHARS);
        out.writeNullableId(disguise);
        out.writeBoolean(nameplateVisible);
        out.writeBoolean(showArmor);
        out.writeNullableId(model);
        out.writeString(villager == null ? "" : villager.encode(), MAX_DRESS_CHARS);
    }
}
