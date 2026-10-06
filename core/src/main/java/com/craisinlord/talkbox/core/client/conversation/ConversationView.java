package com.craisinlord.talkbox.core.client.conversation;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.net.message.PromptKind;
import com.craisinlord.talkbox.core.present.layout.TextLayout;
import com.craisinlord.talkbox.core.style.ThemeDefinition;
import com.craisinlord.talkbox.core.text.StyledText;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ConversationView {
    boolean isActive();

    boolean isClosing();

    UUID sessionId();

    Integer npcEntityHandle();

    Integer speakerEntity();

    boolean playerSpeaking();

    List<Integer> actorEntities();

    List<TbId> speakerIds();

    ThemeDefinition theme();

    ThemeDefinition.Transition activeTransition();

    float transitionProgress();

    boolean hasLine();

    SpeakerPresentation speaker();

    StyledText text();

    String plainText();

    TextLayout layout();

    int revealedCount();

    int lineTimeMs();

    boolean lineComplete();

    boolean lineSeenBefore();

    boolean inNoskip();

    boolean continueIndicatorVisible();

    PromptKind pendingPrompt();

    boolean awaitingServer();

    boolean choicesVisible();

    List<ChoiceView> choices();

    int selectedChoice();

    int choiceTimeoutTicksRemaining();

    float choiceTimeoutFraction();

    Optional<HandInView> handIn();

    Optional<InputView> input();

    List<BacklogEntry> backlog();

    boolean backlogOpen();
}
