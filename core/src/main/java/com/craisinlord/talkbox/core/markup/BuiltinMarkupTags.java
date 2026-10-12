package com.craisinlord.talkbox.core.markup;

import com.craisinlord.talkbox.core.client.camera.CameraTune;
import java.util.List;

import static com.craisinlord.talkbox.core.markup.TagValidators.all;
import static com.craisinlord.talkbox.core.markup.TagValidators.booleanAttribute;
import static com.craisinlord.talkbox.core.markup.TagValidators.easingAttribute;
import static com.craisinlord.talkbox.core.markup.TagValidators.numberAttribute;
import static com.craisinlord.talkbox.core.markup.TagValidators.numberValue;
import static com.craisinlord.talkbox.core.markup.TagValidators.resourceIdValue;
import static com.craisinlord.talkbox.core.markup.TagValidators.sideAttribute;

final class BuiltinMarkupTags {
    private static final double MAX_AMPLITUDE = 64;
    private static final double MAX_RATE = 100;
    private static final double MAX_DURATION_SECONDS = 600;

    private BuiltinMarkupTags() {
    }

    static List<TagSpec> specs() {
        return List.of(
                TagSpec.range("b").build(),
                TagSpec.range("i").build(),
                TagSpec.range("u").build(),
                TagSpec.range("s").build(),
                TagSpec.range("color").value(ValueRule.REQUIRED).validator(TagValidators.colorValue()).build(),
                TagSpec.range("gradient").value(ValueRule.REQUIRED).validator(TagValidators.gradientValue()).build(),
                TagSpec.range("rainbow").value(ValueRule.OPTIONAL).attributes("s")
                        .validator(all(numberValue(0, MAX_RATE), numberAttribute("s", 0, MAX_RATE))).build(),
                motion("shake"),
                motion("wave"),
                TagSpec.range("small").build(),
                TagSpec.range("big").build(),
                TagSpec.range("font").value(ValueRule.OPTIONAL).attributes("id")
                        .validator(TagValidators.resourceIdValueOrAttribute("id")).build(),
                TagSpec.range("speed").value(ValueRule.REQUIRED).validator(numberValue(0, MAX_RATE)).build(),
                TagSpec.range("noskip").build(),
                TagSpec.point("pause").value(ValueRule.REQUIRED).attributes("fixed")
                        .validator(all(TagValidators.pauseValue(), booleanAttribute("fixed"))).build(),
                TagSpec.rangeOrPoint("voice").value(ValueRule.REQUIRED).validator(resourceIdValue()).build(),
                TagSpec.rangeOrPoint("mood").value(ValueRule.REQUIRED).validator(resourceIdValue()).build(),
                TagSpec.point("player").substitution().build(),
                TagSpec.point("npc").substitution().build(),
                TagSpec.point("affinity").value(ValueRule.OPTIONAL).validator(resourceIdValue()).substitution().build(),
                TagSpec.point("affinity_tier").value(ValueRule.OPTIONAL).validator(resourceIdValue()).substitution().build(),
                TagSpec.point("reputation").value(ValueRule.REQUIRED).validator(resourceIdValue()).substitution().build(),
                TagSpec.point("reputation_tier").value(ValueRule.REQUIRED).validator(resourceIdValue()).substitution().build(),
                TagSpec.point("var").value(ValueRule.REQUIRED).attributes("default").substitution()
                        .validator(TagValidators.variablePathValue()).build(),
                TagSpec.point("item").value(ValueRule.REQUIRED).validator(resourceIdValue()).build(),
                TagSpec.point("action").value(ValueRule.REQUIRED).anyAttributes().validator(resourceIdValue()).build(),
                TagSpec.point("camera").value(ValueRule.REQUIRED).attributes("duration", "ease", "side", "zoom", "distance", "height", "roll")
                        .validator(all(resourceIdValue(), numberAttribute("duration", 0, MAX_DURATION_SECONDS), easingAttribute("ease"),
                                sideAttribute("side"), numberAttribute("zoom", CameraTune.MIN_ZOOM, CameraTune.MAX_ZOOM),
                                numberAttribute("distance", CameraTune.MIN_DISTANCE, CameraTune.MAX_DISTANCE),
                                numberAttribute("height", -CameraTune.MAX_HEIGHT, CameraTune.MAX_HEIGHT),
                                numberAttribute("roll", -CameraTune.MAX_ROLL, CameraTune.MAX_ROLL))).build(),
                TagSpec.point("sound").value(ValueRule.REQUIRED).attributes("volume", "pitch")
                        .validator(all(resourceIdValue(), numberAttribute("volume", 0, 10), numberAttribute("pitch", 0.5, 2))).build(),
                TagSpec.point("music").value(ValueRule.REQUIRED).attributes("fade")
                        .validator(all(resourceIdValue(), numberAttribute("fade", 0, MAX_DURATION_SECONDS))).build(),
                TagSpec.point("gesture").value(ValueRule.REQUIRED).attributes("duration")
                        .validator(all(resourceIdValue(), numberAttribute("duration", 0, MAX_DURATION_SECONDS))).build(),
                TagSpec.point("emote").value(ValueRule.REQUIRED).attributes("duration")
                        .validator(all(resourceIdValue(), numberAttribute("duration", 0, MAX_DURATION_SECONDS))).build());
    }

    private static TagSpec motion(String name) {
        return TagSpec.range(name).value(ValueRule.OPTIONAL).attributes("a", "s")
                .validator(all(
                        numberValue(0, MAX_AMPLITUDE),
                        numberAttribute("a", 0, MAX_AMPLITUDE),
                        numberAttribute("s", 0, MAX_RATE)))
                .build();
    }
}
