package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import com.craisinlord.talkbox.core.net.wire.TextValues;
import com.craisinlord.talkbox.core.text.TextValue;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

public record ShowChoices(UUID sessionId, int seq, String prompt, List<Option> choices, int timeoutTicks, String promptKey,
        TbId speakerId, String speakerName, String speakerNameKey, List<TextValue> values)
        implements ClientboundMessage, Prompt {
    public ShowChoices {
        Objects.requireNonNull(sessionId, "sessionId");
        Checks.seq(seq);
        choices = List.copyOf(choices);
        Set<String> keys = new HashSet<>();
        for (Option option : choices) {
            if (!keys.add(option.key())) {
                throw new IllegalArgumentException("Duplicate choice key '" + option.key() + "'");
            }
        }
        Checks.range(timeoutTicks, 0, NetLimits.MAX_TIMEOUT_TICKS, "timeoutTicks");
        values = TextValues.checked(values);
    }

    public ShowChoices(UUID sessionId, int seq, String prompt, List<Option> choices, int timeoutTicks) {
        this(sessionId, seq, prompt, choices, timeoutTicks, null, null, null, null, List.of());
    }

    public ShowChoices(UUID sessionId, int seq, String prompt, List<Option> choices, int timeoutTicks, String promptKey) {
        this(sessionId, seq, prompt, choices, timeoutTicks, promptKey, null, null, null, List.of());
    }

    public ShowChoices(UUID sessionId, int seq, String prompt, List<Option> choices, int timeoutTicks, String promptKey, TbId speakerId) {
        this(sessionId, seq, prompt, choices, timeoutTicks, promptKey, speakerId, null, null, List.of());
    }

    public boolean hasTimeout() {
        return timeoutTicks > 0;
    }

    public static ShowChoices read(ByteReader in) throws MalformedMessageException {
        return new ShowChoices(
                in.readUuid(),
                in.readUnsignedVarInt(Integer.MAX_VALUE),
                in.readNullableString(NetLimits.MAX_PROMPT_CHARS),
                in.readList(NetLimits.MAX_CHOICES, Option::read),
                in.readUnsignedVarInt(NetLimits.MAX_TIMEOUT_TICKS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                in.readNullableId(),
                in.readNullableString(NetLimits.MAX_NAME_CHARS),
                in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                TextValues.read(in));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeUuid(sessionId);
        out.writeVarInt(seq);
        out.writeNullableString(prompt, NetLimits.MAX_PROMPT_CHARS);
        out.writeList(choices, NetLimits.MAX_CHOICES, (o, option) -> option.write(o));
        out.writeVarInt(timeoutTicks);
        out.writeNullableString(promptKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        out.writeNullableId(speakerId);
        out.writeNullableString(speakerName, NetLimits.MAX_NAME_CHARS);
        out.writeNullableString(speakerNameKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        TextValues.write(out, values);
    }

    @Override
    public PromptKind promptKind() {
        return PromptKind.CHOICES;
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onShowChoices(this);
    }

    public record Option(String key, String text, boolean locked, String lockedHint, boolean dimmed, String textKey,
            String lockedHintKey) {
        public Option {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(text, "text");
        }

        public Option(String key, String text, boolean locked, String lockedHint, boolean dimmed) {
            this(key, text, locked, lockedHint, dimmed, null, null);
        }

        static Option read(ByteReader in) throws MalformedMessageException {
            return new Option(
                    in.readString(NetLimits.MAX_CHOICE_KEY_CHARS),
                    in.readString(NetLimits.MAX_CHOICE_TEXT_CHARS),
                    in.readBoolean(),
                    in.readNullableString(NetLimits.MAX_LOCKED_HINT_CHARS),
                    in.readBoolean(),
                    in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS),
                    in.readNullableString(NetLimits.MAX_TRANSLATE_KEY_CHARS));
        }

        void write(ByteWriter out) {
            out.writeString(key, NetLimits.MAX_CHOICE_KEY_CHARS);
            out.writeString(text, NetLimits.MAX_CHOICE_TEXT_CHARS);
            out.writeBoolean(locked);
            out.writeNullableString(lockedHint, NetLimits.MAX_LOCKED_HINT_CHARS);
            out.writeBoolean(dimmed);
            out.writeNullableString(textKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
            out.writeNullableString(lockedHintKey, NetLimits.MAX_TRANSLATE_KEY_CHARS);
        }
    }
}
