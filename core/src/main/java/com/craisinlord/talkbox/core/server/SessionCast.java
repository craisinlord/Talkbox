package com.craisinlord.talkbox.core.server;

import com.craisinlord.talkbox.core.api.TbId;
import com.craisinlord.talkbox.core.content.DialogueDefinition;
import com.craisinlord.talkbox.core.content.NpcDefinition;
import com.craisinlord.talkbox.core.content.TextSource;
import com.craisinlord.talkbox.core.logic.ActionContext;
import com.craisinlord.talkbox.core.net.NetLimits;
import com.craisinlord.talkbox.core.net.message.ConversationCast;
import com.craisinlord.talkbox.core.platform.NpcHandle;
import com.craisinlord.talkbox.core.runtime.ConversationSession;
import com.craisinlord.talkbox.core.runtime.effect.ConversationEffect;
import com.craisinlord.talkbox.core.text.Localized;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.function.Predicate;

final class SessionCast {
    private final TalkboxServer server;
    private final ServerSessions sessions;

    SessionCast(TalkboxServer server, ServerSessions sessions) {
        this.server = server;
        this.sessions = sessions;
    }

    void started(ConversationSession session, SessionLink link) {
        recruit(link, session.dialogue());
        sync(session, link);
    }

    void before(ConversationSession session, SessionLink link, ConversationEffect effect) {
        recruit(link, session.dialogue());
        recruit(link, dialogueOf(effect));
        TbId speaker = speakerOf(effect);
        if (speaker != null) {
            link.speaking(speaker);
        }
        sync(session, link);
    }

    void release(SessionLink link) {
        link.members().forEach(member -> release(link, member));
    }

    private void release(SessionLink link, SessionLink.Member member) {
        server.platform().setNpcTalking(member.handle(), link.player(), false);
        if (!sessions.isTalking(member.handle())) {
            server.behaviors().talking(member.handle(), member.npc(), false);
        }
    }

    void reloaded(ConversationSession session, SessionLink link, Predicate<TbId> changedNpcs) {
        boolean changed = link.npc() != null && changedNpcs.test(link.npc().id());
        for (SessionLink.Member member : new ArrayList<>(link.members())) {
            TbId id = member.npc().id();
            if (!changedNpcs.test(id)) {
                continue;
            }
            changed = true;
            Optional<NpcDefinition> npc = server.content().content().npc(id);
            if (npc.isPresent()) {
                link.join(new SessionLink.Member(npc.get(), member.handle()));
            } else {
                link.leave(id);
                release(link, member);
            }
        }
        if (changed) {
            sync(session, link);
        }
    }

    Optional<NpcHandle> speakerHandle(SessionLink link) {
        return find(link, link.speaking());
    }

    Optional<NpcHandle> actor(SessionLink link, TbId speaker) {
        Optional<NpcHandle> found = find(link, speaker);
        return found.isPresent() || ServerSessions.PLAYER_SPEAKER.equals(speaker) ? found : Optional.ofNullable(link.handle());
    }

    private Optional<NpcHandle> find(SessionLink link, TbId speaking) {
        if (speaking == null) {
            return Optional.empty();
        }
        if (link.npc() != null && link.handle() != null && speaking.equals(ServerSessions.speakerOf(link.npc()))) {
            return Optional.of(link.handle());
        }
        return link.members().stream().filter(member -> speaking.equals(member.speaker())).findFirst().map(SessionLink.Member::handle);
    }

    private void recruit(SessionLink link, TbId dialogue) {
        List<TbId> cast = dialogue == null ? List.of()
                : server.content().content().dialogue(dialogue).map(DialogueDefinition::cast).orElse(List.of());
        for (TbId id : cast) {
            if (link.hasNpc(id)) {
                continue;
            }
            Optional<NpcDefinition> npc = server.content().content().npc(id);
            Optional<NpcHandle> handle = npc.isEmpty() ? Optional.empty() : nearest(link, id);
            if (handle.isPresent()) {
                link.join(new SessionLink.Member(npc.get(), handle.get()));
                server.platform().setNpcTalking(handle.get(), link.player(), true);
                server.barks().conversationStarted(link.player(), handle.get());
                server.behaviors().talking(handle.get(), npc.get(), true);
            }
        }
    }

    private Optional<NpcHandle> nearest(SessionLink link, TbId npc) {
        return server.online(link.player()).flatMap(online -> online.nearby().values().stream()
                .filter(handle -> handle.npc().equals(npc) && server.npcViews().canSee(link.player(), handle))
                .filter(handle -> server.platform().resolveNpc(handle.handle()).isPresent())
                .min(Comparator.comparingDouble(handle -> server.platform().distanceTo(link.player(), handle))));
    }

    private void sync(ConversationSession session, SessionLink link) {
        if (link.members().isEmpty()) {
            return;
        }
        Map<TbId, ConversationCast.Member> found = new LinkedHashMap<>();
        if (link.npc() != null) {
            add(found, link.npc(), link.handle(), session.context());
        }
        for (SessionLink.Member member : link.members()) {
            add(found, member.npc(), member.handle(), server.context(link.player(), member.npc().id(), member.handle(), new HashMap<>(),
                    new SplittableRandom(0L)));
        }
        List<ConversationCast.Member> members = new ArrayList<>(found.values());
        if (members.size() > NetLimits.MAX_SPEAKERS) {
            members = members.subList(0, NetLimits.MAX_SPEAKERS);
        }
        if (link.castChanged(members)) {
            server.outbound().send(link.player(), new ConversationCast(session.id(), members));
        }
    }

    private void add(Map<TbId, ConversationCast.Member> found, NpcDefinition npc, NpcHandle handle, ActionContext context) {
        TbId speaker = ServerSessions.speakerOf(npc);
        if (found.containsKey(speaker)) {
            return;
        }
        NpcHandle current = handle == null ? null : server.platform().resolveNpc(handle.handle()).orElse(null);
        Integer entity = current != null && current.kind() == NpcHandle.Kind.ENTITY && current.networkId() >= 0 ? current.networkId() : null;
        Localized name = NpcPresentation.of(npc, context).localizedName();
        found.put(speaker, new ConversationCast.Member(speaker, entity, Texts.clip(name.text(), NetLimits.MAX_NAME_CHARS), Texts.clipKey(name)));
    }

    private static TbId speakerOf(ConversationEffect effect) {
        if (effect instanceof ConversationEffect.ShowLine line) {
            return line.speaker();
        }
        if (effect instanceof ConversationEffect.ShowChoices choices) {
            return spoken(choices.prompt(), choices.speaker());
        }
        if (effect instanceof ConversationEffect.RequestHandIn handIn) {
            return spoken(handIn.prompt(), handIn.speaker());
        }
        return effect instanceof ConversationEffect.RequestInput input ? spoken(input.prompt(), input.speaker()) : null;
    }

    private static TbId spoken(TextSource prompt, TbId speaker) {
        return prompt.isEmpty() ? null : speaker;
    }

    private static TbId dialogueOf(ConversationEffect effect) {
        String ref = effect instanceof ConversationEffect.ShowLine line ? line.contentRef()
                : effect instanceof ConversationEffect.ShowChoices choices ? choices.node() : null;
        int hash = ref == null ? -1 : ref.indexOf('#');
        return hash < 0 ? null : TbId.tryParse(ref.substring(0, hash), TbId.DEFAULT_NAMESPACE);
    }
}
