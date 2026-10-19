package com.craisinlord.talkbox.core.bark.net;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.bark.BarkStyle;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.text.TextValue;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import java.util.List;
import java.util.Objects;

public record BarkShow(
        NpcHandle npc,
        String barkRef,
        TbId speakerId,
        String markup,
        String translateKey,
        String mood,
        TbId voiceClip,
        int displayTicks,
        int styleFlags,
        List<TextValue> values) implements BarkPayload {
    public BarkShow {
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(barkRef, "barkRef");
        Objects.requireNonNull(markup, "markup");
        mood = mood == null ? "" : mood;
        translateKey = translateKey == null || translateKey.isEmpty() ? null : translateKey;
        if (displayTicks < 1 || displayTicks > BarkWireLimits.MAX_DISPLAY_TICKS) {
            throw new IllegalArgumentException("displayTicks " + displayTicks + " outside 1.." + BarkWireLimits.MAX_DISPLAY_TICKS);
        }
        if (styleFlags < 0 || styleFlags > BarkWireLimits.MAX_STYLE_FLAGS) {
            throw new IllegalArgumentException("styleFlags " + styleFlags + " outside 0.." + BarkWireLimits.MAX_STYLE_FLAGS);
        }
        values = TextValues.checked(values);
    }

    public BarkShow(NpcHandle npc, String barkRef, TbId speakerId, String markup, String translateKey, String mood, TbId voiceClip,
            int displayTicks, int styleFlags) {
        this(npc, barkRef, speakerId, markup, translateKey, mood, voiceClip, displayTicks, styleFlags, List.of());
    }

    public boolean isTranslated() {
        return translateKey != null;
    }

    public boolean hasStyle(int flag) {
        return BarkStyle.has(styleFlags, flag);
    }

    public static BarkShow read(ByteReader in) throws MalformedMessageException {
        NpcHandle npc = BarkPayload.readHandle(in);
        String barkRef = in.readString(BarkWireLimits.MAX_BARK_REF_CHARS);
        TbId speaker = in.readNullableId();
        String markup = in.readString(BarkWireLimits.MAX_MARKUP_CHARS);
        String translateKey = in.readNullableString(BarkWireLimits.MAX_TRANSLATE_KEY_CHARS);
        String mood = in.readString(BarkWireLimits.MAX_MOOD_CHARS);
        TbId voice = in.readNullableId();
        int displayTicks = in.readUnsignedVarInt(BarkWireLimits.MAX_DISPLAY_TICKS);
        int style = in.readUnsignedVarInt(BarkWireLimits.MAX_STYLE_FLAGS);
        List<TextValue> values = TextValues.read(in);
        try {
            return new BarkShow(npc, barkRef, speaker, markup, translateKey, mood, voice, displayTicks, style, values);
        } catch (IllegalArgumentException e) {
            throw new MalformedMessageException(e.getMessage());
        }
    }

    @Override
    public void write(ByteWriter out) {
        BarkPayload.writeHandle(npc, out);
        out.writeString(barkRef, BarkWireLimits.MAX_BARK_REF_CHARS);
        out.writeNullableId(speakerId);
        out.writeString(markup, BarkWireLimits.MAX_MARKUP_CHARS);
        out.writeNullableString(translateKey, BarkWireLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeString(mood, BarkWireLimits.MAX_MOOD_CHARS);
        out.writeNullableId(voiceClip);
        out.writeUnsignedVarInt(displayTicks, BarkWireLimits.MAX_DISPLAY_TICKS);
        out.writeUnsignedVarInt(styleFlags, BarkWireLimits.MAX_STYLE_FLAGS);
        TextValues.write(out, values);
    }
}
