package com.craisinlord.talkbox.fabric.compat;

import com.craisinlord.talkbox.client.TalkboxClient;
import com.terraformersmc.modmenu.api.ConfigScreenFactory;
import com.terraformersmc.modmenu.api.ModMenuApi;

public final class TalkboxModMenu implements ModMenuApi {
    @Override
    public ConfigScreenFactory<?> getModConfigScreenFactory() {
        return TalkboxClient::createSettingsScreen;
    }
}
