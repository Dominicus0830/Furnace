// 플레이어 연결별 채팅 상태(바닐라 ServerGamePacketListenerImpl 의 채팅 필드) — 채팅 세션·디코더·last seen 검증기·
// 시그니처 캐시·채팅 표시 설정·스팸 카운터·채팅 순서 사슬(T-035).
package org.domi.furnace.server.chat;

import java.util.UUID;
import java.util.function.BooleanSupplier;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.server.network.ServerGamePacketListenerImpl")
public final class PlayerChatState {

    public static final int VISIBILITY_FULL = 0, VISIBILITY_SYSTEM = 1, VISIBILITY_HIDDEN = 2;
    private static final int MAX_PENDING = 4096;

    /** 엔티티 UUID(바닐라 player.getUUID()) — 서명 디코더·sender 는 프로필 id 가 아니라 이것이다(Paper 도 같다, 설계 R6). */
    private final UUID ownerUuid;
    private final BooleanSupplier enforcesSecureChat;
    public final LastSeenMessagesValidator lastSeen = new LastSeenMessagesValidator(LastSeenMessages.LAST_SEEN_MESSAGES_MAX_LENGTH);
    private final MessageSignatureCache signatureCache = MessageSignatureCache.createDefault();
    /** 해독에 쓰는 세션(바닐라 ServerGamePacketListenerImpl.chatSession). */
    private volatile RemoteChatSession session;
    /** 탭 목록에 알리는 세션(바닐라 ServerPlayer.chatSession). 보통 위와 같고 플러그인이 따로 바꿀 수 있다. */
    private volatile RemoteChatSession announced;
    private volatile SignedMessageChain.Decoder decoder;
    private volatile int visibility = VISIBILITY_FULL;
    /** 이 연결의 채팅·명령·세션 갱신을 도착 순서대로 처리하는 사슬. 디코더(decoder)는 이 사슬의 단계에서만 쓴다. */
    private final ChatChain chain = new ChatChain();
    // 바닐라 chatSpamThrottler: 메시지마다 +20, 틱마다 -1, 200 초과면(OP 제외) 킥.
    private int spamTicks;
    private java.time.Instant lastChatTimeStamp = java.time.Instant.EPOCH;
    private long spamUpdatedNanos = System.nanoTime();

    public PlayerChatState(UUID ownerUuid, BooleanSupplier enforcesSecureChat) {
        this.ownerUuid = ownerUuid;
        this.enforcesSecureChat = enforcesSecureChat;
        this.decoder = SignedMessageChain.Decoder.unsigned(ownerUuid, enforcesSecureChat);
    }

    public RemoteChatSession session() { return session; }

    public SignedMessageChain.Decoder decoder() { return decoder; }

    public ChatChain chain() { return chain; }

    public RemoteChatSession announcedSession() { return announced; }

    /** 바닐라 ServerPlayer.setChatSession. */
    public void announce(RemoteChatSession s) { this.announced = s; }

    /** 바닐라 resetPlayerChatState(와 그 끝의 setChatSession). */
    public void resetSession(RemoteChatSession s) {
        decodeWith(s);
        this.announced = s;
    }

    /** 바닐라 resetPlayerChatState 의 앞부분: 해독 세션만. */
    public void decodeWith(RemoteChatSession s) {
        this.session = s;
        this.decoder = s.createMessageDecoder(ownerUuid);
    }

    /** 바닐라 updateChatOrder: 채팅·명령의 시각이 앞의 것보다 이르면 false(그때는 기준 시각을 그대로 둔다). */
    public synchronized boolean updateChatOrder(java.time.Instant timeStamp) {
        if (timeStamp.isBefore(lastChatTimeStamp)) return false;
        lastChatTimeStamp = timeStamp;
        return true;
    }

    public synchronized java.time.Instant lastChatTime() { return lastChatTimeStamp; }

    public int visibility() { return visibility; }

    public void visibility(int v) { this.visibility = v; }

    public boolean acceptsChatMessages() { return visibility == VISIBILITY_FULL; }

    public boolean acceptsSystemMessages(boolean overlay) { return visibility != VISIBILITY_HIDDEN || overlay; }

    /** 수신자 캐시로 압축한 뒤 서명을 기억한다(바닐라 sendPlayerChatMessage + addPendingMessage). 대기 서명이 너무 많으면 false. */
    public synchronized boolean packAndTrack(PlayerChatMessage m, java.util.function.Function<MessageSignatureCache, Object> pack) {
        pack.apply(signatureCache);
        return track(m);
    }

    /** 바닐라 addPendingMessage: 보낸 서명을 기억한다. 대기 서명이 너무 많으면 false. */
    public synchronized boolean track(PlayerChatMessage m) {
        MessageSignature sig = m.signature();
        if (sig == null) return true;
        signatureCache.push(m.signedBody(), sig);
        lastSeen.addPending(sig);
        return lastSeen.trackedMessagesCount() <= MAX_PENDING;
    }

    /** 이 수신자 캐시 기준으로 서명을 압축한다(캐시에 있으면 id, 없으면 전체 — 지우기 패킷용, 캐시는 바꾸지 않는다). */
    public synchronized MessageSignature.Packed pack(MessageSignature sig) { return sig.pack(signatureCache); }

    /** 서명 기억을 잠그고 쓴다(보내기와 엇갈리지 않게). */
    public synchronized <T> T withSignatures(java.util.function.Function<MessageSignatureCache, T> use) { return use.apply(signatureCache); }

    /** 스팸 카운터를 올리고, 기준(200)을 넘었는지 돌려준다. */
    public synchronized boolean incrementSpamAndCheck() {
        long now = System.nanoTime();
        long ticks = (now - spamUpdatedNanos) / 50_000_000L;
        if (ticks > 0) {
            spamTicks = (int) Math.max(0, spamTicks - ticks);
            spamUpdatedNanos += ticks * 50_000_000L;
        }
        spamTicks += 20;
        return spamTicks > 200;
    }
}
