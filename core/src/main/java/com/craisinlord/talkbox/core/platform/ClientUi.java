package com.craisinlord.talkbox.core.platform;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.client.camera.CameraOrder;
import com.craisinlord.talkbox.core.client.editor.QuickFixModel;
import com.craisinlord.talkbox.core.client.toast.ToastPage;
import com.craisinlord.talkbox.core.client.wand.NpcPickerModel;
import com.craisinlord.talkbox.core.sequence.client.CinematicView;
import com.craisinlord.talkbox.core.sequence.client.NoopCinematicView;
import java.util.List;

public interface ClientUi {
    void openConversationScreen();

    void closeConversationScreen();

    default boolean showConversationScreenAgain() {
        return false;
    }

    boolean isConversationScreenOpen();

    void focusCamera(int entityNetworkId, CameraOrder order);

    void releaseCamera();

    void showToast(String title, String subtitle, TbId iconItem);

    default void showToast(String title, List<ToastPage> pages) {
        for (ToastPage page : pages) {
            showToast(title, page.subtitle(), page.icon());
        }
    }

    void openJournal();

    default void openNpcPicker(NpcPickerModel model) {}

    default void openQuickFix(QuickFixModel model) {}

    default void closeQuickFix() {}

    default void openTradeScreen() {}

    default void closeTradeScreen() {}

    default CinematicView cinematicView() {
        return NoopCinematicView.INSTANCE;
    }
}
