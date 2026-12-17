// 필드 기반 타입 레코드. 와이어 모양은 GenericPacket 과 같고(바닐라 필드 이름·순서), 레코드가 타입 있는 접근과 이름 있는 상수를 더한다.
// 값 단위는 와이어 그대로다(각도·속도를 바꾼 편의 값은 손 코덱 레코드가 맡는다). 숫자 id 는 여기에도 없다 — 서버의 범용 코덱이 와이어를 맡는다.
package org.domi.furnace.api.packet;

public interface FieldBacked extends Packet {

    /** 범용 코덱이 읽고 쓰는 필드 묶음(바닐라 필드 이름 snake_case, 와이어 순서). {@code type().ofFields(fields())} 가 원래 레코드와 같다. */
    PacketStruct fields();

    /** 이름으로 읽기 — GenericPacket#get 과 같다(타입 래퍼가 되기 전 코드가 그대로 돈다). 없는 이름이면 IllegalArgumentException. */
    default Object get(String name) { return fields().get(name); }

    default boolean has(String name) { return fields().has(name); }
}
