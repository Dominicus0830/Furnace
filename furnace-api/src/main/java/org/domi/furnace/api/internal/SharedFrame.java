package org.domi.furnace.api.internal;

/**
 * <b>호환 어댑터 전용</b>: 여러 접속에 나눠 쓰려고 미리 압축해 둔 패킷(청크)의 속({@link Internals#sharedFrame}). 불안정.
 *
 * @param message  서버가 채널에 쓴 원래 것 — 본문이 바뀌지 않았으면 이것을 그대로 아래로 넘긴다(다시 압축하지 않는다)
 * @param packetId 패킷 번호
 * @param body     번호 뒤의 본문(함께 쓰는 배열 — 고치지 않는다)
 */
public record SharedFrame(Object message, int packetId, byte[] body) {}
