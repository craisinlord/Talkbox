package com.craisinlord.talkbox.compat.wthit;

import com.craisinlord.talkbox.client.TalkboxClient;
import java.awt.Rectangle;
import mcp.mobius.waila.api.ICommonAccessor;
import mcp.mobius.waila.api.IEventListener;
import mcp.mobius.waila.api.IPluginConfig;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;

final class NpcWthitOverlay implements IEventListener {
    static final NpcWthitOverlay INSTANCE = new NpcWthitOverlay();

    private NpcWthitOverlay() {}

    @Override
    public void onBeforeTooltipRender(GuiGraphicsExtractor graphics, Rectangle rect, ICommonAccessor accessor, IPluginConfig config, Canceller canceller) {
        if (TalkboxClient.ready() && TalkboxClient.state().controller().hidesNameplates()) {
            canceller.cancel();
        }
    }

    @Override
    public void onAfterTooltipRender(GuiGraphicsExtractor graphics, Rectangle rect, ICommonAccessor accessor, IPluginConfig config) {
        Entity entity = accessor.getEntity();
        if (entity != null && TalkboxClient.ready()) {
            TalkboxClient.state().controller().tooltipShown(entity.getId());
        }
    }
}
