// 패킷 종류. 방향과 이름(바닐라 패킷 이름, 예: minecraft:system_chat)으로 정해진다.
// 숫자 id 는 버전마다 달라서 드러내지 않는다.
// 상수는 PacketTypes 에 있다. 같은 종류는 언제나 같은 객체이므로 == 로 비교해도 된다.
package org.domi.furnace.api.packet;

import java.util.Objects;
import java.util.function.Function;

public final class PacketType<P extends Packet> {

    private final PacketDirection direction;
    private final String name;
    private final Class<P> packetClass;
    private final Function<PacketStruct, P> fromFields;   // 필드 기반 타입 레코드만

    PacketType(PacketDirection direction, String name, Class<P> packetClass) { this(direction, name, packetClass, null); }

    PacketType(PacketDirection direction, String name, Class<P> packetClass, Function<PacketStruct, P> fromFields) {
        this.fromFields = fromFields;
        this.direction = Objects.requireNonNull(direction, "direction");
        this.name = Objects.requireNonNull(name, "name");
        this.packetClass = Objects.requireNonNull(packetClass, "packetClass");
    }

    public PacketDirection direction() { return direction; }

    /** "minecraft:system_chat" 같은 이름. 방향마다 따로 매긴다(custom_payload 는 양쪽에 있다). */
    public String name() { return name; }

    /** 이 종류의 값 클래스. 타입 레코드가 없으면 GenericPacket. */
    public Class<P> packetClass() { return packetClass; }

    /** 타입 레코드가 있는가. 없으면 GenericPacket 이며 이름 붙은 필드로 다룬다. */
    public boolean typed() { return packetClass != GenericPacket.class; }

    /**
     * 필드 기반 타입 레코드인가({@link FieldBacked}). 와이어와 필드 이름·순서는 {@link GenericPacket} 과 같고, 레코드가 그 위에 타입 있는 접근을 준다.
     * 서버·호환 계층이 같은 범용 코덱을 그대로 쓰게 하는 표시다.
     */
    public boolean fieldBacked() { return fromFields != null; }

    /** 필드 묶음 → 이 종류의 레코드(필드 기반 종류만). 모양이 어긋나면 IllegalArgumentException. */
    public P ofFields(PacketStruct fields) {
        if (fromFields == null) throw new UnsupportedOperationException(this + " is not a field-backed kind");
        return fromFields.apply(Objects.requireNonNull(fields, "fields"));
    }

    @Override
    public String toString() { return direction.name().toLowerCase(java.util.Locale.ROOT) + "/" + name; }
}
