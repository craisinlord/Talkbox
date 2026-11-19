package com.craisinlord.talkbox.core.npc.model;

import com.craisinlord.talkbox.core.api.TbId;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record NpcModelDefinition(
        TbId id,
        TbId geometry,
        TbId texture,
        TbId animationFile,
        boolean animationFileNamed,
        Map<String, String> animations,
        Map<String, String> gestures,
        String head,
        String rightItem,
        String leftItem,
        float scale,
        float shadow,
        float labelHeight,
        float eyeHeight,
        int blendMillis) {
    public static final int CURRENT_FORMAT = 1;
    public static final float UNSET = 0f;
    public static final float DEFAULT_SHADOW = 0.5f;
    public static final int DEFAULT_BLEND_MILLIS = 250;
    public static final int MILLIS_PER_TICK = 50;
    public static final String DEFAULT_HEAD = "head";
    public static final String DEFAULT_RIGHT_ITEM = "right_item";
    public static final String DEFAULT_LEFT_ITEM = "left_item";

    public NpcModelDefinition {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(geometry, "geometry");
        Objects.requireNonNull(texture, "texture");
        Objects.requireNonNull(animationFile, "animationFile");
        Objects.requireNonNull(head, "head");
        Objects.requireNonNull(rightItem, "rightItem");
        Objects.requireNonNull(leftItem, "leftItem");
        animations = Collections.unmodifiableMap(new LinkedHashMap<>(animations));
        gestures = Collections.unmodifiableMap(new LinkedHashMap<>(gestures));
    }

    public int blendTicks() {
        return Math.round(blendMillis / (float) MILLIS_PER_TICK);
    }
}
