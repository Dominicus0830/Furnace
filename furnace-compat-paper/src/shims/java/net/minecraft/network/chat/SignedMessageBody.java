package net.minecraft.network.chat;

import java.time.Instant;

/** 서명된 채팅 본문 shim(Mojang 이름). 바닐라 1.21.1 과 같은 성분(content, timeStamp, salt, lastSeen — 잠금 파일 R 줄). */
record SignedMessageBody {

    /** 바닐라: 이전 서명을 번호로 줄여 보내는 본문. 패킷 읽기·쓰기와 되돌리기(unpack)는 Paper 몸통이 이 성분으로 돈다. */
    public record Packed(String content, Instant timeStamp, long salt, LastSeenMessages.Packed lastSeen) {}
}
