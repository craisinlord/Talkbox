package com.craisinlord.talkbox.client.screen;

import com.craisinlord.talkbox.core.client.conversation.HandInView;
import com.craisinlord.talkbox.core.present.draw.DrawList;
import com.craisinlord.talkbox.core.present.effect.AccessibilitySettings;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import java.util.List;
import java.util.Optional;

public interface ConversationView {
    ThemeDefinition theme();

    BoxPhase phase();

    ThemeDefinition.Transition transition();

    float transitionProgress();

    ConversationMode mode();

    AccessibilitySettings accessibility();

    float boxOpacityScale();

    boolean hidesHud();

    String speakerName();

    int speakerNameColor();

    PortraitSpec portrait();

    int textHeight(int maxWidth);

    void fillText(DrawList out, int maxWidth, long nowMs);

    boolean continueVisible();

    List<ChoiceView> choices();

    int selectedChoice();

    boolean fillChoice(int index, DrawList out, int maxWidth);

    TextLayout choiceLayout(int index, int maxWidth);

    int inputMaxLength();

    List<BacklogEntry> backlog();

    boolean backlogOpen();

    Optional<HandInView> handIn();

    boolean cinematicActive();
}
