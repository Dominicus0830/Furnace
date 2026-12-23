package net.minecraft.network.chat;

/**
 * 서명된 채팅 본문 shim(Mojang 이름). 바닐라 1.21.1 과 같은 성분(content, timeStamp, salt, lastSeen — 잠금 파일 R 줄).
 */
record SignedMessageBody {

    /** 바닐라: 본 서명을 받는 이의 기억 번호로 줄인 본문(채팅 패킷에 실린다). 몸통은 Paper 것. */
    public record Packed(String content, java.time.Instant timeStamp, long salt, LastSeenMessages.Packed lastSeen) {}
}
