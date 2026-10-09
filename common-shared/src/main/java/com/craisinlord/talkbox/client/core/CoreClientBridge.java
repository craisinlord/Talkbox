package com.craisinlord.talkbox.client.core;

import com.craisinlord.talkbox.client.ClientHooks;
import com.craisinlord.talkbox.client.ClientInputSink;
import com.craisinlord.talkbox.client.TalkboxClientState;
import com.craisinlord.talkbox.client.resource.ClientContentCategory;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.camera.CameraSettings;
import com.craisinlord.talkbox.core.client.content.ClientContentStore;
import com.craisinlord.talkbox.core.config.ClientPreferences;
import com.craisinlord.talkbox.core.platform.TbLog;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.util.LinkedHashMap;
import java.util.Map;

public final class CoreClientBridge implements ClientHooks, ClientInputSink {
    private final TalkboxClientState state;
    private final TalkboxClientController controller;
    private final TbLog log;

    private CoreClientBridge(TalkboxClientState state) {
        this.state = state;
        this.controller = state.controller();
        this.log = state.platform().log();
    }

    public static CoreClientBridge install(TalkboxClientState state) {
        CoreClientBridge bridge = new CoreClientBridge(state);
        CoreConversationAdapter adapter = new CoreConversationAdapter(bridge.controller, () -> state.platform().nowMillis(),
                () -> state.platform().playerName());
        state.bind(bridge, bridge);
        state.bindConversation(adapter, adapter);
        state.setCameraSettings(bridge::cameraSettings);
        return bridge;
    }

    private CameraSettings cameraSettings() {
        ClientPreferences prefs = controller.preferences();
        return new CameraSettings(prefs.disableCameraMotion(), prefs.disableFovChange(), CameraSettings.DEFAULT_FOV_PUSH,
                prefs.reduceMotion() ? CameraSettings.DEFAULT_EASE_MS * 2 : CameraSettings.DEFAULT_EASE_MS, prefs.reduceMotion());
    }

    @Override
    public void onClientContentReload(Map<ClientContentCategory, Map<TbId, String>> content) {
        Map<String, Map<TbId, JsonObject>> parsed = new LinkedHashMap<>();
        parsed.put(ClientContentStore.SPEAKERS, parse(content.getOrDefault(ClientContentCategory.SPEAKERS, Map.of())));
        parsed.put(ClientContentStore.THEMES, parse(content.getOrDefault(ClientContentCategory.THEMES, Map.of())));
        parsed.put(ClientContentStore.GESTURES, parse(content.getOrDefault(ClientContentCategory.GESTURES, Map.of())));
        parsed.put(ClientContentStore.EMOTES, parse(content.getOrDefault(ClientContentCategory.EMOTES, Map.of())));
        parsed.put(ClientContentStore.ANIMATIONS, parse(content.getOrDefault(ClientContentCategory.ANIMATIONS, Map.of())));
        parsed.put(ClientContentStore.FONTS, parse(content.getOrDefault(ClientContentCategory.FONTS, Map.of())));
        parsed.put(ClientContentStore.CAMERAS, parse(content.getOrDefault(ClientContentCategory.CAMERAS, Map.of())));
        parsed.put(ClientContentStore.MODELS, parse(content.getOrDefault(ClientContentCategory.MODELS, Map.of())));
        controller.reloadContent(parsed);
    }

    @Override
    public void onPayload(byte[] frame) {
        controller.receive(frame);
    }

    @Override
    public void onClientTick() {
        controller.tick();
    }

    @Override
    public void onDisconnect() {
        controller.reset();
    }

    @Override
    public void onAdvance() {
        controller.advanceOrSkip();
    }

    @Override
    public void onAdvanceHeld(boolean held) {
        controller.setFastForward(held);
    }

    @Override
    public void onJournal() {
        state.ui().openJournal();
    }

    @Override
    public void onSettings() {
        state.ui().openSettings(null);
    }

    @Override
    public void onEdit() {
        controller.editCurrent();
    }

    @Override
    public void onBacklog() {
        controller.toggleBacklog();
    }

    private Map<TbId, JsonObject> parse(Map<TbId, String> files) {
        Map<TbId, JsonObject> result = new LinkedHashMap<>();
        files.forEach((id, json) -> {
            try {
                JsonElement element = JsonParser.parseString(json);
                if (element.isJsonObject()) {
                    result.put(id, element.getAsJsonObject());
                } else {
                    log.warn("Talkbox client content " + id + " is not a JSON object");
                }
            } catch (JsonParseException e) {
                log.warn("Talkbox client content " + id + " is not valid JSON: " + e.getMessage());
            }
        });
        return result;
    }
}
