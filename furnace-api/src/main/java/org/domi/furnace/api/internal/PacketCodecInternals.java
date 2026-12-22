package org.domi.furnace.api.internal;

import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketDirection;

/**
 * <b>호환 어댑터 전용</b>: 게임(play) 단계 패킷 값 ↔ 이 버전의 와이어 바이트. 불안정하다.
 *
 * <p>Paper 플러그인은 NMS 의 패킷 코덱({@code GameProtocols} 의 {@code codec()}, 패킷마다의 {@code STREAM_CODEC})으로 패킷을 바이트로 바꾸고 되돌린다.
 * 그 코덱이 서버가 실제로 쓰는 코덱을 부르게 하는 다리다. 연결이 없어도 되고 아무 스레드에서나 부를 수 있다.
 */
public interface PacketCodecInternals {

    /** 와이어 번호와 그 뒤의 본문. */
    record Encoded(int id, byte[] body) {}

    /** 값을 와이어로. 쓸 수 없는 종류·값이면 IllegalArgumentException. */
    Encoded encode(Packet packet);

    /** 이 번호의 내용을 읽을 수 있는가(모르는 번호면 거짓). */
    boolean readable(PacketDirection direction, int id);

    /** 읽은 값과 본문에서 쓴 바이트 수. 뒤에 남은 바이트를 어떻게 볼지는 부른 쪽이 정한다(바닐라는 거절). */
    record Decoded(Packet packet, int length) {}

    /** 본문을 값으로. 모르는 번호·읽을 수 없는 종류·모양이 어긋난 본문이면 예외. */
    Decoded decode(PacketDirection direction, int id, byte[] body);
}
