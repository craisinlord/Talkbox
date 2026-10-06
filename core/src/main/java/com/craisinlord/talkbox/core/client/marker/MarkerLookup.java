package com.craisinlord.talkbox.core.client.marker;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.MarkerKind;
import java.util.Map;

public interface MarkerLookup {
    default MarkerKind forBlock(String blockHandle) {
        return MarkerKind.NONE;
    }

    default Map<Integer, MarkerKind> entityMarkers() {
        return Map.of();
    }

    default Map<String, MarkerKind> blockMarkers() {
        return Map.of();
    }

    MarkerKind markerFor(int entityHandle, TbId npcId);

    MarkerKind forEntity(int entityHandle);

    MarkerKind forNpc(TbId npcId);

    int size();

    int revision();
}
