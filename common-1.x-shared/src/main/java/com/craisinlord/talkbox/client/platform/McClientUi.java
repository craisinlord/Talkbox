package com.craisinlord.talkbox.client.platform;

import com.craisinlord.talkbox.client.camera.ConversationCamera;
import com.craisinlord.talkbox.client.cinematic.McCinematicView;
import com.craisinlord.talkbox.client.screen.ConversationIntents;
import com.craisinlord.talkbox.client.screen.ConversationScreen;
import com.craisinlord.talkbox.client.screen.ConversationView;
import com.craisinlord.talkbox.client.screen.EditorLinkScreen;
import com.craisinlord.talkbox.client.screen.EditorPanel;
import com.craisinlord.talkbox.client.screen.JournalScreen;
import com.craisinlord.talkbox.client.screen.NpcPickerScreen;
import com.craisinlord.talkbox.client.screen.QuickFixScreen;
import com.craisinlord.talkbox.client.screen.ScreenServices;
import com.craisinlord.talkbox.client.screen.SettingsScreen;
import com.craisinlord.talkbox.client.screen.TalkboxToast;
import com.craisinlord.talkbox.client.screen.TradeScreen;
import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.TalkboxClientController;
import com.craisinlord.talkbox.core.client.camera.CameraOrder;
import com.craisinlord.talkbox.core.client.editor.QuickFixModel;
import com.craisinlord.talkbox.core.client.toast.ToastPage;
import com.craisinlord.talkbox.core.client.wand.NpcPickerModel;
import com.craisinlord.talkbox.core.platform.ClientPlatform;
import com.craisinlord.talkbox.core.platform.ClientUi;
import com.craisinlord.talkbox.core.sequence.client.CinematicView;
import com.craisinlord.talkbox.mc.server.EditorLink;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

public final class McClientUi implements ClientUi {
    private final ConversationCamera camera;
    private final McCinematicView cinematic;
    private final Supplier<ScreenServices> services;
    private ConversationView view;
    private ConversationIntents intents;
    private TalkboxClientController controller;
    private ClientPlatform platform;
    private boolean pauseRequested;

    public McClientUi(ConversationCamera camera, McCinematicView cinematic, Supplier<ScreenServices> services) {
        this.camera = camera;
        this.cinematic = cinematic;
        this.services = services;
    }

    public void bindConversation(ConversationView view, ConversationIntents intents) {
        this.view = view;
        this.intents = intents;
    }

    public void bindController(TalkboxClientController controller, ClientPlatform platform) {
        this.controller = controller;
        this.platform = platform;
        EditorLink.promptWith(address -> Minecraft.getInstance().execute(() -> EditorLinkScreen.ask(address)));
    }

    public boolean pauseRequested() {
        return pauseRequested;
    }

    public void setPauseRequested(boolean paused) {
        this.pauseRequested = paused;
    }

    @Override
    public void openConversationScreen() {
        if (view == null || intents == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof TradeScreen || minecraft.screen instanceof EditorPanel) {
            return;
        }
        if (!(minecraft.screen instanceof ConversationScreen)) {
            closeContainer(minecraft);
            minecraft.setScreen(new ConversationScreen(view, intents, services.get()));
        }
    }

    private static void closeContainer(Minecraft minecraft) {
        if (minecraft.screen instanceof AbstractContainerScreen<?> && minecraft.player != null) {
            minecraft.player.closeContainer();
        }
    }

    @Override
    public void closeConversationScreen() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof ConversationScreen || minecraft.screen instanceof TradeScreen) {
            minecraft.setScreen(null);
        }
    }

    @Override
    public boolean showConversationScreenAgain() {
        if (Minecraft.getInstance().screen != null) {
            return false;
        }
        openConversationScreen();
        return isConversationScreenOpen();
    }

    @Override
    public boolean isConversationScreenOpen() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.screen instanceof ConversationScreen || minecraft.screen instanceof TradeScreen;
    }

    @Override
    public void openNpcPicker(NpcPickerModel model) {
        if (controller != null && Minecraft.getInstance().screen == null) {
            Minecraft.getInstance().setScreen(new NpcPickerScreen(controller, model));
        }
    }

    @Override
    public void openTradeScreen() {
        if (controller == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof TradeScreen) && !(minecraft.screen instanceof EditorPanel)) {
            closeContainer(minecraft);
            minecraft.setScreen(new TradeScreen(controller, platform, services.get()));
        }
    }

    @Override
    public void closeTradeScreen() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof TradeScreen)) {
            return;
        }
        if (controller != null && controller.conversation().isActive() && view != null && intents != null) {
            minecraft.setScreen(new ConversationScreen(view, intents, services.get()));
        } else {
            minecraft.setScreen(null);
        }
    }

    @Override
    public void openQuickFix(QuickFixModel model) {
        if (controller != null) {
            Minecraft.getInstance().setScreen(new QuickFixScreen(controller, platform, model, services.get()));
        }
    }

    @Override
    public void closeQuickFix() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.screen instanceof EditorPanel)) {
            return;
        }
        minecraft.setScreen(null);
        resume();
    }

    public void resume() {
        if (controller != null && controller.trade().isOpen()) {
            openTradeScreen();
        } else if (controller != null && controller.conversation().isActive()) {
            openConversationScreen();
        }
    }

    @Override
    public CinematicView cinematicView() {
        return cinematic;
    }

    @Override
    public void focusCamera(int entityNetworkId, CameraOrder order) {
        camera.focus(entityNetworkId, order);
    }

    @Override
    public void releaseCamera() {
        camera.release();
    }

    @Override
    public void showToast(String title, String subtitle, TbId iconItem) {
        showToast(title, List.of(new ToastPage(subtitle, iconItem)));
    }

    @Override
    public void showToast(String title, List<ToastPage> pages) {
        Minecraft.getInstance().getToasts().addToast(new TalkboxToast(Component.literal(title), pages.stream().map(McClientUi::toastPage).toList()));
    }

    private static TalkboxToast.Page toastPage(ToastPage page) {
        ItemStack icon = page.icon() == null ? ItemStack.EMPTY
                : BuiltInRegistries.ITEM.getOptional(McIds.toMc(page.icon())).map(ItemStack::new).orElse(ItemStack.EMPTY);
        Component subtitle = page.subtitle() == null || page.subtitle().isEmpty() ? null : Component.literal(page.subtitle());
        return new TalkboxToast.Page(subtitle, icon);
    }

    @Override
    public void openJournal() {
        if (controller != null && controller.serverSettings().journal()) {
            Minecraft.getInstance().setScreen(new JournalScreen(controller));
        }
    }

    public void openSettings(Screen parent) {
        if (controller != null) {
            Minecraft.getInstance().setScreen(new SettingsScreen(parent, controller, services.get()));
        }
    }

    public void reset() {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof ConversationScreen || minecraft.screen instanceof TradeScreen
                || minecraft.screen instanceof EditorPanel) {
            minecraft.setScreen(null);
        }
        cinematic.reset();
        pauseRequested = false;
    }
}
