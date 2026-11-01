package com.craisinlord.talkbox.compat;

import com.craisinlord.talkbox.core.integration.Integrations.Descriptor;
import java.util.List;

public final class McIntegrations {
    public static final List<Descriptor> SERVER = List.of(
            Descriptor.of("antos", "AntOS", "antos", "com.craisinlord.talkbox.compat.antos.AntosIntegration"),
            Descriptor.of("ftbquests", "FTB Quests", "ftbquests", "com.craisinlord.talkbox.compat.ftbquests.FtbQuestsIntegration"),
            Descriptor.of("embers_questing", "Ember's Questing", "embersquesting", "com.craisinlord.talkbox.compat.embers.EmbersIntegration"));

    private McIntegrations() {}
}
