package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.markup.TextPacker;
import com.craisinlord.talkbox.core.markup.ValueResolver;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.RequestHandIn;
import com.craisinlord.talkbox.core.net.message.RequestInput;
import com.craisinlord.talkbox.core.net.message.ShowChoices;
import com.craisinlord.talkbox.core.net.message.ShowLine;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.InputResult;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.runtime.effect.PresentedChoice;
import com.craisinlord.talkbox.core.text.Localized;
import com.craisinlord.talkbox.core.world.ItemTake;
import com.craisinlord.talkbox.core.world.WorldView;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class SessionEffects {
    private final TalkboxServer server;
    private final ServerSessions sessions;

    SessionEffects(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    void apply(ConversationSession session, SessionLink link, ConversationEffect effect) {
        server.editor().shown(link.player(), session.cursor(), effect);
        if (effect instanceof ConversationEffect.ShowLine line) {
            showLine(session, link, line);
        } else if (effect instanceof ConversationEffect.ShowChoices choices) {
            showChoices(session, link, choices);
        } else if (effect instanceof ConversationEffect.RequestHandIn handIn) {
            TextPacker packer = packer(session, link);
            Localized name = npcName(session, link, handIn.speaker());
            server.outbound().send(link.player(), new RequestHandIn(session.id(), seq(handIn.seq()),
                    Texts.clip(packer.pack(handIn.prompt()), NetLimits.MAX_PROMPT_CHARS), handInItems(session.context().world(), handIn.items()),
                    Texts.translateKey(handIn.prompt()), handIn.speaker(), text(name), key(name), packer.values()));
        } else if (effect instanceof ConversationEffect.RequestInput input) {
            TextPacker packer = packer(session, link);
            Localized name = npcName(session, link, input.speaker());
            server.outbound().send(link.player(), new RequestInput(session.id(), seq(input.seq()),
                    Texts.clip(packer.pack(input.prompt()), NetLimits.MAX_PROMPT_CHARS),
                    Math.max(1, Math.min(NetLimits.MAX_INPUT_CHARS, input.maxLength())),
                    Texts.translateKey(input.prompt()), input.speaker(), text(name), key(name), packer.values()));
        } else if (effect instanceof ConversationEffect.Animate animate) {
            sessions.animate(link, animate);
        } else if (effect instanceof ConversationEffect.OpenTrade trade) {
            report(session, server.trades().open(session, link, trade, this));
        } else if (effect instanceof ConversationEffect.StartSequence sequence) {
            report(session, server.sequences().start(session, link, sequence, this));
        }
    }

    private static List<RequestHandIn.Item> handInItems(WorldView world, List<ItemTake> takes) {
        List<RequestHandIn.Item> items = new ArrayList<>();
        for (ItemTake take : takes) {
            if (items.size() == NetLimits.MAX_HAND_IN_ITEMS) {
                break;
            }
            items.add(new RequestHandIn.Item(take.matcher().id(), take.matcher().tag(),
                    Math.max(1, Math.min(NetLimits.MAX_HAND_IN_COUNT, take.count())),
                    Math.max(0, Math.min(NetLimits.MAX_HAND_IN_COUNT, world.countStoredItems(take.matcher())))));
        }
        return items;
    }

    private void report(ConversationSession session, InputResult result) {
        if (!result.accepted()) {
            server.platform().log().warn("Talkbox could not finish an external step of " + session.id() + ": " + result.detail());
        }
    }

    private void showLine(ConversationSession session, SessionLink link, ConversationEffect.ShowLine line) {
        TextPacker packer = packer(session, link);
        String markup = packer.pack(line.text());
        if (markup.length() > NetLimits.MAX_MARKUP_CHARS) {
            server.platform().log().warn("Talkbox line " + line.contentRef() + " has " + markup.length() + " characters; only the first "
                    + NetLimits.MAX_MARKUP_CHARS + " are sent");
        }
        Localized name = npcName(session, link, line.speaker());
        server.outbound().send(link.player(), new ShowLine(
                session.id(),
                seq(line.seq()),
                Texts.clip(line.contentRef(), NetLimits.MAX_LINE_REF_CHARS),
                line.speaker(),
                Texts.clip(markup, NetLimits.MAX_MARKUP_CHARS),
                Texts.translateKey(line.text()),
                Texts.clip(line.mood() == null ? "" : line.mood(), NetLimits.MAX_MOOD_CHARS),
                line.voiceClip(),
                line.seen(),
                text(name),
                key(name),
                packer.values()));
    }

    private void showChoices(ConversationSession session, SessionLink link, ConversationEffect.ShowChoices effect) {
        TextPacker packer = packer(session, link);
        List<ShowChoices.Option> options = new ArrayList<>();
        for (PresentedChoice choice : effect.choices()) {
            if (options.size() >= NetLimits.MAX_CHOICES) {
                server.platform().log().warn("Talkbox can only send " + NetLimits.MAX_CHOICES + " choices; dropped '" + choice.key()
                        + "' at " + effect.node());
                continue;
            }
            String hint = choice.lockedHint().isEmpty() ? null : Texts.clip(packer.pack(choice.lockedHint()), NetLimits.MAX_LOCKED_HINT_CHARS);
            options.add(new ShowChoices.Option(
                    Texts.clip(choice.key(), NetLimits.MAX_CHOICE_KEY_CHARS),
                    Texts.clip(packer.pack(choice.text()), NetLimits.MAX_CHOICE_TEXT_CHARS),
                    choice.locked(),
                    hint,
                    choice.dimmed(),
                    Texts.translateKey(choice.text()),
                    hint == null ? null : Texts.translateKey(choice.lockedHint())));
        }
        String prompt = effect.prompt().isEmpty() ? null : Texts.clip(packer.pack(effect.prompt()), NetLimits.MAX_PROMPT_CHARS);
        int timeout = Math.max(0, Math.min(NetLimits.MAX_TIMEOUT_TICKS, effect.timeoutTicks()));
        Localized name = npcName(session, link, effect.speaker());
        server.outbound().send(link.player(), new ShowChoices(session.id(), seq(effect.seq()), prompt, options, timeout,
                prompt == null ? null : Texts.translateKey(effect.prompt()), effect.speaker(), text(name), key(name), packer.values()));
    }

    private Localized npcName(ConversationSession session, SessionLink link, TbId speaker) {
        if (link.npc() == null || !ServerSessions.speakerOf(link.npc()).equals(speaker)) {
            return null;
        }
        return presentation(session, link).map(NpcPresentation::localizedName).orElse(null);
    }

    private static String text(Localized name) {
        return name == null ? null : Texts.clip(name.text(), NetLimits.MAX_NAME_CHARS);
    }

    private static String key(Localized name) {
        return name == null ? null : Texts.clipKey(name);
    }

    TextPacker packer(ConversationSession session, SessionLink link) {
        return new TextPacker(values(session, link));
    }

    ValueResolver values(ConversationSession session, SessionLink link) {
        return ContextValues.of(session.context(), () -> server.playerName(link.player()),
                () -> presentation(session, link).map(NpcPresentation::localizedName).orElse(null));
    }

    private Optional<NpcPresentation> presentation(ConversationSession session, SessionLink link) {
        if (link.npc() == null) {
            return Optional.empty();
        }
        return Optional.of(NpcPresentation.of(link.npc(), session.context()));
    }

    static int seq(long seq) {
        return (int) Math.max(0, Math.min(Integer.MAX_VALUE, seq));
    }
}
