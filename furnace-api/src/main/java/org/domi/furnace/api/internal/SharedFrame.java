package org.domi.furnace.api.internal;

/**
 * <b>호환 어댑터 전용</b>: 여러 접속에 나눠 쓰려고 미리 압축해 둔 패킷(청크). 서버는 접속 채널에 바이트 대신 이 객체를 쓴다. 패킷 본문을 봐야 하는 처리기는
 * {@link #body} 로 풀어 쓰고, 바뀌지 않았으면 이 객체를 그대로 아래로 넘긴다(다시 압축하지 않는다). 불안정.
 */
public interface SharedFrame {

    /** 패킷 번호. {@link #body} 가 null 이면 뜻이 없다. */
    int packetId();

    /** 번호 뒤의 본문(함께 쓰는 배열 — 고치지 않는다). 풀 수 없으면 null. */
    byte[] body();
}
