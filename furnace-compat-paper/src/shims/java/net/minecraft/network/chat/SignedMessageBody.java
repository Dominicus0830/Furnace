package net.minecraft.network.chat;

/**
 * 서명된 채팅 본문 shim(Mojang 이름). 바닐라 1.21.1 과 같은 성분(content, timeStamp, salt, lastSeen — 잠금 파일 R 줄).
 * 패킷 껍데기가 필드 형식으로 쓰던 빈 자리표시를 성분이 있는 실제 레코드로 바꿨다. {@link Packed} 는 패킷 쪽 자리표시 그대로(성분 없음, 호출하면 던진다).
 */
record SignedMessageBody {

    /** 패킷 껍데기가 필드 형식으로 쓰는 자리표시(바닐라: 이전 서명 번호로 줄인 본문). 성분은 아직 없다. */
    public record Packed() {}
}
