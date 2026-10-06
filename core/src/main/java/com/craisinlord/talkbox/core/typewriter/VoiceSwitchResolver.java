package com.craisinlord.talkbox.core.typewriter;

import java.util.Map;

@FunctionalInterface
public interface VoiceSwitchResolver {
    VoiceSwitchResolver NONE = (current, tag, value, attributes) -> current;

    VoiceProfile resolve(VoiceProfile current, String tag, String value, Map<String, String> attributes);
}
