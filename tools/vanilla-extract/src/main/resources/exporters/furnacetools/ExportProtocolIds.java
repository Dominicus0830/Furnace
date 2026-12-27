package furnacetools;

import java.io.FileOutputStream;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.SharedConstants;
import net.minecraft.network.protocol.PacketFlow;

/**
 * 프로토콜 패킷 종류·번호 표. 읽는 것: <상태>PacketTypes 의 PacketType 필드(선언 순서) 와 <상태>Protocols 의 방향별 등록부(등록 순서 = 번호).
 * 서버를 띄우지 않고 클래스만 읽는다. 출력 한 줄: type <상태> <방향> <와이어 이름> / id <프로토콜> <방향> <번호> <holder>:<와이어 이름>
 * (holder = 그 패킷 종류가 선언된 PacketTypes 클래스의 상태 이름). 인자: <출력>.
 *
 * <p>1.20.4 까지의 판에는 PacketType 이 없다. 1.20.1 은 ConnectionProtocol 이 단계마다 패킷 클래스를 번호 순서로 등록하므로 거기서 읽고,
 * holder 는 단계 이름, 와이어 이름은 클래스 이름에서 만든다({@link #wireName}). PacketType 은 그래서 이름으로만 다룬다(그 판에서도 컴파일되어야 한다).
 */
public class ExportProtocolIds {
    static final String P = "net.minecraft.network.protocol.";
    /** 상태 이름 → PacketTypes 클래스. */
    static final Map<String, String> TYPES = new TreeMap<>(Map.of(
            "common", P + "common.CommonPacketTypes", "configuration", P + "configuration.ConfigurationPacketTypes", "cookie", P + "cookie.CookiePacketTypes",
            "game", P + "game.GamePacketTypes", "handshake", P + "handshake.HandshakePacketTypes", "login", P + "login.LoginPacketTypes",
            "ping", P + "ping.PingPacketTypes", "status", P + "status.StatusPacketTypes"));
    /** 프로토콜 이름 → Protocols 클래스. */
    static final Map<String, String> PROTOCOLS = new TreeMap<>(Map.of(
            "configuration", P + "configuration.ConfigurationProtocols", "game", P + "game.GameProtocols", "handshake", P + "handshake.HandshakeProtocols",
            "login", P + "login.LoginProtocols", "status", P + "status.StatusProtocols"));

    static Class<?> packetType;

    static String flow(PacketFlow f) {
        return f == PacketFlow.SERVERBOUND ? "serverbound" : "clientbound";
    }

    /** 패킷 종류(PacketType)의 방향. */
    static String flow(Object type) {
        return flow((PacketFlow) Vanilla.call(type, "flow"));
    }

    static boolean exists(String name) {
        try {
            Class.forName(name);
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    // ---- PacketType 이 없는 판 ----

    /** ConnectionProtocol 상수 → 표의 단계 이름. */
    static final Map<String, String> STAGES = new TreeMap<>(Map.of("HANDSHAKING", "handshake", "PLAY", "game", "STATUS", "status", "LOGIN", "login"));

    /** 추출기 PacketLayout.wireNameOf 와 같은 규칙. */
    static String wireName(Class<?> c) {
        String simple = c.getName().substring(c.getName().lastIndexOf('.') + 1);
        if (simple.equals("ClientIntentionPacket")) return "intention";
        if (simple.equals("ServerboundCustomQueryPacket")) return "custom_query_answer";
        return simple.replaceFirst("^(Clientbound|Serverbound)", "").replaceFirst("Packet(?=\\$|$)", "").replace("$", "")
                .replaceAll("(?<=[a-z0-9])(?=[A-Z])", "_").toLowerCase(java.util.Locale.ROOT);
    }

    static void registeredClasses(String output) throws Exception {
        Map<String, Object> stages = new TreeMap<>();
        for (Object stage : Class.forName("net.minecraft.network.ConnectionProtocol").getEnumConstants()) {
            String name = STAGES.get(((Enum<?>) stage).name());
            if (name == null) throw new IllegalStateException("모르는 단계: " + stage + " — 도구를 맞춰야 한다");
            stages.put(name, stage);
        }
        List<String> types = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        for (var e : stages.entrySet()) {
            for (PacketFlow flow : new PacketFlow[] {PacketFlow.CLIENTBOUND, PacketFlow.SERVERBOUND}) {
                if (e.getKey().equals("game") && flow == PacketFlow.CLIENTBOUND) types.add("type game clientbound bundle");   // 꾸러미는 번호가 없다
                Map<?, ?> byId = e.getKey().equals("handshake") && flow == PacketFlow.CLIENTBOUND ? Map.of()
                        : (Map<?, ?>) Vanilla.call(e.getValue(), "getPacketsByIds", flow);
                for (int i = 0; i < byId.size(); i++) {
                    String wire = wireName((Class<?>) byId.get(i));
                    types.add("type " + e.getKey() + " " + flow(flow) + " " + wire);
                    ids.add("id " + e.getKey() + " " + flow(flow) + " " + i + " " + e.getKey() + ":" + wire);
                }
            }
        }
        int protocol = SharedConstants.getProtocolVersion();
        try (PrintStream out = new PrintStream(new FileOutputStream(output), false, "UTF-8")) {
            out.println("# 프로토콜 " + protocol + "(Minecraft " + Vanilla.mc() + ") 패킷 종류·번호 표 — 바닐라 클래스에서 뽑은 사실(번호·이름)만 담았다(도구 protocol-ids).");
            out.println("# 이 판의 바닐라에는 패킷 이름이 없다. 이름은 클래스 이름에서 만든 것이고 1.20.5 부터의 바닐라 이름과 같은 규칙이다.");
            out.println("# type <단계> <방향> <와이어 이름>   : 그 단계의 패킷(번호 순서)");
            out.println("# id <단계> <방향> <번호> <단계>:<와이어 이름> : 단계 등록부의 번호. bundle 은 번호가 없다");
            types.forEach(out::println);
            ids.forEach(out::println);
        }
        System.out.println("protocol " + protocol);
    }

    public static void main(String[] a) throws Exception {
        Vanilla.boot();
        if (!exists(P + "PacketType")) {
            registeredClasses(a[0]);
            return;
        }
        packetType = Class.forName(P + "PacketType");
        int protocol = SharedConstants.getProtocolVersion();
        IdentityHashMap<Object, String> holderOf = new IdentityHashMap<>();
        try (PrintStream out = new PrintStream(new FileOutputStream(a[0]), false, "UTF-8")) {
            out.println("# 프로토콜 " + protocol + "(Minecraft " + Vanilla.mc() + ") 패킷 종류·번호 표 — tools/compat/protocol-ids-extract.py 로 바닐라 클래스에서 뽑은 사실(번호·이름)만 담았다.");
            out.println("# type <PacketTypes 상태> <방향> <와이어 이름>   : 그 <상태>PacketTypes 클래스가 선언한 종류(선언 순서)");
            out.println("# id <프로토콜> <방향> <번호> <PacketTypes 상태>:<와이어 이름> : 프로토콜 등록부의 번호(등록 순서). bundle 종류는 번호가 없다");
            for (var e : TYPES.entrySet()) {
                Class<?> c = Class.forName(e.getValue());
                for (Field f : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers()) || f.getType() != packetType) continue;
                    f.setAccessible(true);
                    Object t = f.get(null);
                    holderOf.put(t, e.getKey());
                    out.println("type " + e.getKey() + " " + flow(t) + " " + path(t));
                }
            }
            for (var e : PROTOCOLS.entrySet()) {
                Class<?> c = Class.forName(e.getValue());
                // 방향마다 한 개의 등록부(ProtocolInfo.Unbound). 클라이언트 쪽 → 서버 쪽 순서가 아니라 "첫 패킷의 방향"으로 정렬한다(clientbound 먼저).
                Map<String, List<String>> byFlow = new LinkedHashMap<>();
                for (Field f : c.getDeclaredFields()) {
                    if (!Modifier.isStatic(f.getModifiers())) continue;
                    f.setAccessible(true);
                    Object lister = lister(f.get(null));
                    if (lister == null) continue;   // 등록부가 아닌 상수
                    List<Object> order = listPackets(lister);
                    if (order.isEmpty()) continue;
                    String flow = flow(order.get(0));
                    List<String> lines = new ArrayList<>();
                    for (int i = 0; i < order.size(); i++) {
                        Object t = order.get(i);
                        lines.add("id " + e.getKey() + " " + flow + " " + i + " " + holderOf.get(t) + ":" + path(t));
                    }
                    byFlow.put(flow, lines);
                }
                for (String flow : new String[] {"clientbound", "serverbound"}) for (String l : byFlow.getOrDefault(flow, List.of())) out.println(l);
            }
        }
        System.out.println("protocol " + protocol);
    }

    static String path(Object t) {
        return (String) Vanilla.call(Vanilla.call(t, "id"), "getPath");
    }

    /**
     * 정적 상수가 패킷 등록부면 listPackets(visitor) 를 가진 객체를 돌려준다. 1.21.4 까지는 ProtocolInfo.Unbound 자신이고,
     * 그 뒤 판은 details() 가 돌려주는 객체다.
     */
    static Object lister(Object constant) {
        if (constant == null) return null;
        if (Vanilla.has(constant.getClass(), "listPackets", 1)) return constant;
        return Vanilla.has(constant.getClass(), "details", 0) ? Vanilla.call(constant, "details") : null;
    }

    /** listPackets(visitor) 가 방문하는 패킷 종류를 등록 순서로(방문자의 인자 구성은 판마다 달라 프록시로 받는다). */
    static List<Object> listPackets(Object lister) throws Exception {
        List<Object> res = new ArrayList<>();
        Method m = null;
        for (Method x : lister.getClass().getMethods()) if (x.getName().equals("listPackets") && x.getParameterCount() == 1) m = x;
        if (m == null) throw new IllegalStateException("listPackets 가 없다 — 이 판은 도구를 새로 맞춰야 한다");
        m.setAccessible(true);
        Class<?> visitor = m.getParameterTypes()[0];
        InvocationHandler h = (proxy, method, args) -> {
            if (method.getName().equals("accept") && args != null && args.length > 0 && packetType.isInstance(args[0])) res.add(args[0]);
            return null;
        };
        m.invoke(lister, Proxy.newProxyInstance(ExportProtocolIds.class.getClassLoader(), new Class<?>[] {visitor}, h));
        return res;
    }
}
