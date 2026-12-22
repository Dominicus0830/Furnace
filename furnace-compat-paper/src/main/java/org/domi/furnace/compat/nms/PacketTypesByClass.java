package org.domi.furnace.compat.nms;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.protocol.PacketType;

/**
 * 패킷 클래스 → 종류 상수. 바닐라 {@code Packet#type()} 자리: {@code *PacketTypes} 의 상수 선언 {@code PacketType<패킷 클래스>} 에서 한 번 읽어 둔다.
 * netty 처리기를 다는 플러그인이 받은 패킷의 {@code type()} 으로 번호·종류를 가른다.
 */
public final class PacketTypesByClass {

    private PacketTypesByClass() {}

    private static final List<String> HOLDERS = List.of("game.GamePacketTypes", "common.CommonPacketTypes", "configuration.ConfigurationPacketTypes",
            "cookie.CookiePacketTypes", "ping.PingPacketTypes", "login.LoginPacketTypes", "status.StatusPacketTypes", "handshake.HandshakePacketTypes");

    private static final class Table {
        static final Map<Class<?>, PacketType<?>> BY_CLASS = read();
    }

    private static Map<Class<?>, PacketType<?>> read() {
        Map<Class<?>, PacketType<?>> out = new HashMap<>();
        for (String holder : HOLDERS) {
            Class<?> c;
            try {
                c = Class.forName("net.minecraft.network.protocol." + holder, true, PacketTypesByClass.class.getClassLoader());
            } catch (ClassNotFoundException e) {
                continue;   // shim 에 없는 단계
            }
            for (Field f : c.getFields()) {
                if (!Modifier.isStatic(f.getModifiers()) || !(f.getGenericType() instanceof ParameterizedType p) || f.getType() != PacketType.class) continue;
                Type arg = p.getActualTypeArguments()[0];
                if (arg instanceof ParameterizedType inner) arg = inner.getRawType();
                if (!(arg instanceof Class<?> packet)) continue;
                try {
                    out.putIfAbsent(packet, (PacketType<?>) f.get(null));
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return out;
    }

    /** 그 패킷 클래스(또는 가장 가까운 상위 클래스)의 종류. 상수가 없는 패킷은 UnsupportedNmsCall. */
    public static PacketType<?> of(Class<?> packet) {
        for (Class<?> c = packet; c != null; c = c.getSuperclass()) {
            PacketType<?> t = Table.BY_CLASS.get(c);
            if (t != null) return t;
        }
        throw new UnsupportedNmsCall("Packet#type() of " + packet.getName(), "there is no packet type constant for this class");
    }
}
