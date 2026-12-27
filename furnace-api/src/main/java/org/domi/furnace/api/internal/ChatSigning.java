// 접속 하나의 채팅 서명 상태 다리(2026-12-23). 값의 주인은 서버이고, 호환 계층의 해독기·본 메시지 검증기·서명 기억·채팅 사슬 껍데기가 이것을 본다.
// 불안정한 내부 다리다(호환 계층 전용). 설계: docs/compat/player-lifecycle-chat-signing-2026-12-23.md
package org.domi.furnace.api.internal;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import org.domi.furnace.api.text.Text;

public interface ChatSigning {

    /** 서명의 바탕이 되는 본문: 글, 시각, 솔트, 보낸 이가 마지막으로 본 서명들. */
    record Body(String content, Instant timestamp, long salt, List<byte[]> lastSeen) {}

    /**
     * 서명 메시지 하나의 값 전부(서버 안쪽 메시지와 오간다 — {@link ChatInternals#message}·{@link ChatInternals#describe}).
     *
     * @param index 사슬에서 몇 번째 메시지인가
     * @param signature 서명 256바이트, 서명 없으면 null
     * @param unsignedContent 서명 안 된 내용(꾸밈·플러그인 변경), 없으면 null
     */
    record Message(int index, UUID sender, UUID sessionId, byte[] signature, Body body, Text unsignedContent, boolean fullyFiltered) {}

    /** 서명을 풀 수 없다. reason 은 클라이언트에 보이는 번역 글, disconnect 가 참이면 그 글로 끊는다(아니면 알림만). */
    final class DecodeFailure extends Exception {
        private final transient Text reason;
        private final boolean disconnect;

        public DecodeFailure(Text reason, boolean disconnect) {
            super(reason.getString(), null, false, false);
            this.reason = reason;
            this.disconnect = disconnect;
        }

        public Text reason() { return reason; }

        public boolean disconnect() { return disconnect; }
    }

    // ---- 해독기 — 바닐라처럼 채팅 사슬의 차례({@link #append})에서만 부른다

    /** 서명을 확인하고 사슬의 다음 메시지로 만든다(서버 안쪽 메시지). */
    Object unpack(byte[] signature, Body body) throws DecodeFailure;

    // ---- 본 메시지 검증기 · 서명 기억(아무 스레드)

    void addPending(byte[] signature);

    int trackedMessages();

    boolean applyOffset(int offset);

    /** 클라이언트의 확인(비트 i = 최근 i 번째)을 적용한다. 그 메시지들의 서명, 맞지 않으면 null. */
    List<byte[]> applyUpdate(int offset, java.util.BitSet acknowledged);

    /** 이 접속이 기억하는 서명의 번호, 없으면 -1. */
    int packSignature(byte[] signature);

    /** 그 번호의 서명, 빈 자리면 null. */
    byte[] unpackSignature(int id);

    void remember(Body body, byte[] signature);

    // ---- 사슬·세션·보내기(아무 스레드)

    /** 앞선 채팅이 다 끝나고 future 도 끝나면 채팅 실행기에서 then 을 부른다. 접속이 끝난 뒤의 차례는 버린다. */
    <T> void append(CompletableFuture<T> future, Consumer<T> then);

    /** 아직 돌지 않은 차례를 버린다(바닐라 FutureChain.close). */
    void close();

    /** 해독에 쓰는 세션(바닐라 ServerGamePacketListenerImpl.chatSession), 없으면 null. */
    Internals.ChatSession session();

    /** 바닐라 resetPlayerChatState: 해독 세션을 바꾸고, 채팅 사슬 차례에 모두의 탭 목록에 알린다. */
    void resetSession(Internals.ChatSession session);

    /** 탭 목록에 알리는 세션(바닐라 ServerPlayer.chatSession)만 바꾼다. 이미 보낸 탭 목록은 그대로다. null 이면 서명 채팅을 안 쓰는 것으로 보인다. */
    void announceSession(Internals.ChatSession session);

    /** 바닐라 updateChatOrder: 이 채팅의 시각이 앞의 것보다 이르면 거짓, 아니면 기준 시각을 이것으로 옮긴다. */
    boolean updateChatOrder(java.time.Instant timeStamp);

    /** 마지막으로 받은 채팅·명령의 시각(없으면 {@code Instant.EPOCH}). */
    java.time.Instant lastChatTime();

    /** 바닐라 detectRateSpam: 도배 셈을 올리고 넘쳤으면 끊는다(운영자·빼는 글머리는 세지 않는다). */
    void detectSpam(String message);

    /**
     * 바닐라 ServerGamePacketListenerImpl.sendPlayerChatMessage: 채팅 보기 설정을 묻지 않고 보낸다. 보낸 이가 이 플레이어에게 안 보이면 서명 없는 채팅으로.
     *
     * @param mask 가려진 글자 자리, 없으면 null
     */
    void send(Object handle, java.util.BitSet mask, String chatType, Text name, Text target);

    /** 바닐라 addPendingMessage: 보낸 것으로 치고 서명을 기억한다. 확인 안 된 메시지가 너무 많으면 끊는다. */
    void track(Object handle);
}
