// 채팅 다리(2026-12-05). 호환 계층이 Paper 채팅 단계(AsyncChatDecorateEvent → 옛 AsyncPlayerChatEvent → 새 AsyncChatEvent)를
// 같은 순서로 끼우고, Adventure 서명 메시지·채팅 타입으로 한 사람에게 보내는 길이다. 불안정한 내부 다리다(호환 계층 전용).
package org.domi.furnace.api.internal;

import java.time.Instant;
import java.util.UUID;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.player.AsyncChatEvent;
import org.domi.furnace.api.text.Text;

/** 채팅 타입은 chat_type 레지스트리 키({@code minecraft:chat})다. 없는 키면 {@link IllegalStateException}. */
public interface ChatInternals {

    /**
     * 채팅 한 줄의 서명 정보(Paper SignedMessage 보기). handle 은 서버 안쪽 메시지라 {@link #sendSigned}·{@link #withUnsignedContent} 에만 넘긴다.
     *
     * @param signature 서명 256바이트, 서명 없는 채팅이면 null
     * @param unsignedContent 서명 안 된 내용(꾸밈·플러그인 변경), 없으면 null
     */
    record Signed(UUID sender, String signedContent, Text unsignedContent, Instant timestamp, long salt, byte[] signature, Object handle) {}

    /** 채팅 뒷단계: Furnace AsyncChatEvent 처리기(옛 Bukkit 채팅 처리기 포함)가 다 끝난 뒤 같은 채팅 실행기 스레드에서. */
    interface Phase {
        /** 할 일이 있는가(처리기가 있는가). Furnace 처리기도 없고 이것도 false 면 서버는 이벤트를 만들지 않는다. */
        boolean active();

        /** 취소된 이벤트에도 부른다(뒷단계가 다시 풀 수 있다). 바꾼 값은 그 이벤트에 쓴다. */
        void run(AsyncChatEvent event, Signed message);
    }

    /** 채팅 꾸밈(Paper ChatDecorator): 서명 뒤, 채팅 이벤트 전. 채팅 실행기 스레드에서. */
    interface Decorator {
        boolean active();

        /** 꾸민 내용(바꾸지 않으면 받은 것 그대로). */
        Text decorate(Player player, Text message);

        /** 명령의 메시지 인자를 꾸밀 일이 있는가. */
        default boolean activeForCommands() { return false; }

        /** 명령(/say·/me·/msg·/teammsg)의 메시지 인자를 꾸민 내용. 보낸 이가 플레이어가 아니면 player 는 null. 채팅 실행기 스레드에서. */
        default Text decorateCommand(Player player, Text message) { return message; }
    }

    /**
     * 명령의 채팅 메시지 인자를 메시지로(Paper SignedMessageResolver#resolveSignedMessage, 바닐라 MessageArgument.resolveChatMessage): 출처가 그 인자를
     * 서명해 보냈으면 그 서명 메시지, 아니면 시스템 메시지. 서명 안 된 내용은 선택자를 펼친 글이다. 전역 스레드에서 끝나는 future.
     */
    java.util.concurrent.CompletableFuture<Signed> commandMessage(org.domi.furnace.api.command.CommandSourceView source, String argument,
                                                                  org.domi.furnace.api.command.VanillaArg.Message message);

    /** 뒷단계를 단다(null 이면 뗀다). 하나만. */
    void phase(Phase phase);

    /** 꾸밈을 단다(null 이면 뗀다). 하나만. */
    void decorator(Decorator decorator);

    /** handle 메시지의 서명 안 된 내용을 바꾼 새 handle(원문과 같으면 서명 안 된 내용 없음 — 바닐라 withUnsignedContent). */
    Object withUnsignedContent(Object handle, Text unsigned);

    /** 서명 메시지를 그 사람에게(바닐라 ServerPlayer.sendChatMessage — 채팅을 모두 보는 설정일 때만, 서명 없으면 disguised_chat). */
    void sendSigned(Player receiver, Object handle, String chatType, Text name, Text target);

    /** 서명 없는 채팅(disguised_chat)을 채팅 타입 장식으로(Paper sendMessage(Component, ChatType.Bound)). 채팅을 모두 보는 설정일 때만. */
    void sendDisguised(Player receiver, Text message, String chatType, Text name, Text target);

    /** 그 접속의 서명 상태(이 서버의 접속한 플레이어가 아니면 IllegalArgumentException). */
    ChatSigning signing(Player player);

    /** 값으로 서버 안쪽 메시지를 만든다(서명은 확인하지 않는다). */
    Object message(ChatSigning.Message message);

    /** 서버 안쪽 메시지의 값. */
    ChatSigning.Message describe(Object handle);

    /** 도배 셈에서 빼는 글머리(spigot.yml commands.spam-exclusions)를 물을 곳. */
    void spamExclusions(java.util.function.Supplier<java.util.List<String>> prefixes);
}
