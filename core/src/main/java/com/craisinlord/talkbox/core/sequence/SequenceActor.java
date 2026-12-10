package com.craisinlord.talkbox.core.sequence;

import com.craisinlord.talkbox.core.ability.MountSpec;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.logic.Condition;
import java.util.Locale;
import java.util.Objects;

public record SequenceActor(String alias, Kind kind, TbId npc, Anchor at, Anchor lookAt, Condition when, Arrival arrive, String pose, boolean seated,
        Arrival leave, MountSpec mount) {
    public enum Kind {
        NPC, TEMPLATE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public enum Arrival {
        INSTANT, PORTAL, WAYSTONE;

        public String key() {
            return name().toLowerCase(Locale.ROOT);
        }
    }

    public SequenceActor {
        Objects.requireNonNull(alias, "alias");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(npc, "npc");
        Objects.requireNonNull(at, "at");
        lookAt = lookAt == null ? Anchor.player(new Vec3(0, Anchor.EYE_HEIGHT, 0)) : lookAt;
        when = when == null ? Condition.ALWAYS : when;
        arrive = arrive == null ? Arrival.INSTANT : arrive;
        pose = seated && pose == null ? ScenePose.SIT : pose;
        leave = leave == null ? arrive : leave;
    }

    public SequenceActor(String alias, Kind kind, TbId npc, Anchor at, Anchor lookAt, Condition when, Arrival arrive, String pose, boolean seated) {
        this(alias, kind, npc, at, lookAt, when, arrive, pose, seated, null, null);
    }

    public SequenceActor(String alias, Kind kind, TbId npc, Anchor at, Anchor lookAt, Condition when, Arrival arrive) {
        this(alias, kind, npc, at, lookAt, when, arrive, null, false);
    }

    public boolean posed() {
        return pose != null;
    }

    public boolean staged() {
        return pose != null || mount != null;
    }

    public boolean standIn() {
        return kind == Kind.NPC;
    }
}
