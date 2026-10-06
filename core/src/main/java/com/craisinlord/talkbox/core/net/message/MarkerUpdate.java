package com.craisinlord.talkbox.core.net.message;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.wire.ByteReader;
import com.craisinlord.talkbox.core.net.wire.ByteWriter;
import com.craisinlord.talkbox.core.net.wire.MalformedMessageException;
import java.util.List;
import java.util.Objects;

public record MarkerUpdate(List<Entry> entries) implements ClientboundMessage {
    private static final int TARGET_ENTITY = 0;
    private static final int TARGET_NPC = 1;
    private static final int TARGET_BLOCK = 2;

    public MarkerUpdate {
        entries = List.copyOf(entries);
    }

    public static MarkerUpdate read(ByteReader in) throws MalformedMessageException {
        return new MarkerUpdate(in.readList(NetLimits.MAX_MARKERS, Entry::read));
    }

    @Override
    public void write(ByteWriter out) {
        out.writeList(entries, NetLimits.MAX_MARKERS, (o, entry) -> entry.write(o));
    }

    @Override
    public void dispatch(ClientboundHandler handler) {
        handler.onMarkerUpdate(this);
    }

    public sealed interface Target permits EntityTarget, NpcTarget, BlockTarget {
    }

    public record EntityTarget(int entityHandle) implements Target {
    }

    public record NpcTarget(TbId npcId) implements Target {
        public NpcTarget {
            Objects.requireNonNull(npcId, "npcId");
        }
    }

    public record BlockTarget(String blockHandle) implements Target {
        public BlockTarget {
            Objects.requireNonNull(blockHandle, "blockHandle");
        }
    }

    public record Entry(Target target, MarkerKind kind) {
        public Entry {
            Objects.requireNonNull(target, "target");
            Objects.requireNonNull(kind, "kind");
        }

        public static Entry entity(int entityHandle, MarkerKind kind) {
            return new Entry(new EntityTarget(entityHandle), kind);
        }

        public static Entry npc(TbId npcId, MarkerKind kind) {
            return new Entry(new NpcTarget(npcId), kind);
        }

        public static Entry block(String blockHandle, MarkerKind kind) {
            return new Entry(new BlockTarget(blockHandle), kind);
        }

        static Entry read(ByteReader in) throws MalformedMessageException {
            int tag = in.readUnsignedByte();
            Target target;
            if (tag == TARGET_ENTITY) {
                target = new EntityTarget(in.readSignedVarInt());
            } else if (tag == TARGET_NPC) {
                target = new NpcTarget(in.readId());
            } else if (tag == TARGET_BLOCK) {
                target = new BlockTarget(in.readString(NetLimits.MAX_ID_CHARS));
            } else {
                throw new MalformedMessageException("Unknown marker target tag " + tag);
            }
            return new Entry(target, in.readEnum(MarkerKind.class));
        }

        void write(ByteWriter out) {
            if (target instanceof EntityTarget entity) {
                out.writeByte(TARGET_ENTITY);
                out.writeSignedVarInt(entity.entityHandle());
            } else if (target instanceof NpcTarget npc) {
                out.writeByte(TARGET_NPC);
                out.writeId(npc.npcId());
            } else if (target instanceof BlockTarget block) {
                out.writeByte(TARGET_BLOCK);
                out.writeString(block.blockHandle(), NetLimits.MAX_ID_CHARS);
            }
            out.writeEnum(kind);
        }
    }
}
