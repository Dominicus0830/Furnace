package org.domi.furnace.compat.nms;

import io.netty.util.concurrent.FastThreadLocal;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.internal.ConnectionInternals;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.compat.i18n.CompatLang;
import org.domi.furnace.compat.thread.PrimaryThread;
import org.slf4j.LoggerFactory;

/**
 * 플러그인이 접속의 netty 파이프라인에 단 처리기에게 그 접속의 패킷을 보여 주는 걸개. {@link Connection} 이 처리기가 달렸을 때만 건다.
 *
 * <p>Furnace 패킷 → shim → 파이프라인 → shim' → Furnace 패킷으로 한 바퀴 돌린다. 처리기가 손대지 않았으면(값이 같으면) 받은 객체를 그대로 돌려줘
 * 서버가 원래 바이트를 보내고, 처리기가 넘기지 않으면 버린다. shim 으로 바꿀 수 없는 종류·값은 처리기에 보이지 않고 그대로 지나간다.
 */
public final class PipelineTap implements ConnectionInternals.Tap {

    /** 처리기가 {@code ctx.pipeline().remove(this)} 로 스스로 빠지면 알림이 없다 — 패킷 이만큼마다 다시 훑는다(2의 거듭제곱). */
    private static final int RESCAN_EVERY = 256;

    private final Connection connection;
    private final Player player;
    private int count;   // 네트워크 스레드에서만

    public PipelineTap(Connection connection, Player player) {
        this.connection = connection;
        this.player = player;
    }

    @Override
    public boolean wantsOutbound(PacketType<?> type) { return connection.compatHandlersSeeOutbound() && PacketDelivery.reversible(type); }

    @Override
    public boolean wantsInbound(PacketType<?> type) { return connection.compatHandlersSeeInbound() && ServerboundBridge.supports(type); }

    private void tick() {
        if ((++count & (RESCAN_EVERY - 1)) == 0) connection.compatRescanHandlers();
    }

    // ------------------------------------------------------------------ 보내는 쪽

    @Override
    public ClientboundPacket outbound(ClientboundPacket value) { return outbound(value, null); }

    @Override
    public ClientboundPacket outbound(ClientboundPacket value, byte[] body) {
        tick();
        if (!connection.compatObjectsOut() && !DeliveredPackets.watched(value.type())) return value;   // 라이브러리만 보는 접속(번들 때문에 건 걸개)
        Shown reuse = connection.compatProxied() ? null : reusable(value);   // 패킷 라이브러리는 객체마다 제 정보를 붙인다 — 접속마다 새로
        Packet<?> shim = reuse != null ? reuse.shim : show(value, body);
        if (shim == null) return value;
        Object[] shown = reuse != null ? reuse.values : plainValues(shim);
        if (reuse == null && shown != null) keep(new Shown(value, shim, shown));
        List<Packet<?>> left = pass(shim);
        if (left.size() == 1 && left.getFirst() == shim && untouched(shim, shown)) return value;
        if (left.isEmpty()) return null;
        for (Packet<?> extra : left.subList(0, left.size() - 1)) send(extra);   // 처리기가 더 쓴 것 — 마지막 것 앞에 순서대로 나간다
        Packet<?> last = left.getLast();
        if (last instanceof BundlePacket<?>) {
            send(last);
            return null;
        }
        return last == shim && body != null && PacketDelivery.byBytes(value.type()) ? restoreBytes(value, last, body) : restore(value, last);
    }

    /** 처리기에게 보인 패킷 하나: 받은 값, 그 shim, 보이기 전 shim 의 값. */
    private record Shown(ClientboundPacket value, Packet<?> shim, Object[] values) {}

    /**
     * 네트워크 스레드마다 최근에 보인 패킷. 엔티티 이동 하나는 보는 플레이어 수만큼 같은 값으로 오는데, Paper 도 그때 패킷 객체 하나를 모든 접속에 보낸다.
     * {@link #plainValues} 가 있는 것만 담고, 다시 쓰기 전에 값이 그대로인지 본다 — 앞 접속의 처리기가 고친 객체가 다른 접속으로 새지 않는다.
     */
    private static final FastThreadLocal<Shown[]> RECENT = new FastThreadLocal<>() {
        @Override
        protected Shown[] initialValue() { return new Shown[256]; }
    };

    private static int slot(ClientboundPacket value) { return System.identityHashCode(value) & 255; }

    private static void keep(Shown s) { RECENT.get()[slot(s.value)] = s; }

    private static Shown reusable(ClientboundPacket value) {
        Shown s = RECENT.get()[slot(value)];
        return s != null && s.value == value && untouched(s.shim, s.values) ? s : null;
    }

    private void send(Packet<?> packet) {
        try {
            PacketDelivery.deliverPastHandlers(player, packet);
        } catch (RuntimeException e) {
            warnOnce("extra", packet.getClass().getSimpleName(), "compat.netty-send-failed", e);
        }
    }

    /** Furnace → shim. 못 바꾸면 null(처리기는 못 보고 원래 패킷이 나간다). */
    private Packet<?> show(ClientboundPacket value, byte[] body) {
        String refusal = PacketDelivery.quickRefusal(value);
        if (refusal != null) return null;
        try {
            return body != null && PacketDelivery.byBytes(value.type()) ? PacketBytes.read(value.type(), body) : PacketDelivery.fromFurnace(value);
        } catch (RuntimeException e) {
            warn("from", value.type(), "compat.pl-out-show-failed", e);
            return null;
        }
    }

    /**
     * shim 의 필드 값이 모두 바뀔 수 없는 간단한 값(숫자·글·참거짓·enum·UUID)이면 그 값들, 아니면 null. 이동·회전·속도처럼 가장 잦은 패킷이 여기에 든다.
     * shim → Furnace 변환은 이 값들만 보므로, 처리기가 돌려준 것이 같은 shim 이고 값도 그대로면 되돌려 견주지 않아도 결과를 안다.
     */
    private static Object[] plainValues(Packet<?> shim) {
        Object[] values = valuesOf(shim);
        if (values == null) return null;
        for (Object v : values) {
            if (!(v instanceof Integer || v instanceof Short || v instanceof Byte || v instanceof Boolean || v instanceof Double || v instanceof Float || v instanceof Long
                    || v instanceof String || v instanceof net.minecraft.world.phys.Vec3 || v instanceof Enum<?> || v instanceof java.util.UUID)) return null;
        }
        return values;
    }

    /** shim → Furnace 변환이 보는 값 전부. 모르는 종류(변환을 손으로 쓴 클래스)면 null. */
    private static Object[] valuesOf(Packet<?> shim) {
        if (shim instanceof ClientboundSetEntityMotionPacket m) return new Object[] {m.getId(), m.getMovement()};
        return shim instanceof NmsPacket || !(shim instanceof SchemaPacket s) ? null : s.schemaValues();
    }

    /** 처리기를 지난 뒤에도 값이 {@link #plainValues} 로 적어 둔 것과 같은가(처리기가 리플렉션으로 필드를 고쳤을 수 있다). */
    private static boolean untouched(Packet<?> shim, Object[] shown) { return shown != null && java.util.Arrays.equals(valuesOf(shim), shown); }

    /** 본문으로 옮기는 종류(명령 목록은 100KB 가 넘기도 한다): 다시 쓴 본문이 받은 것과 같으면 손대지 않았다 — 풀어서 값끼리 견주지 않는다. */
    private ClientboundPacket restoreBytes(ClientboundPacket value, Packet<?> after, byte[] body) {
        try {
            byte[] now = PacketBytes.write(value.type(), after);
            if (java.util.Arrays.equals(now, body)) return value;
            ClientboundPacket out = (ClientboundPacket) PacketBytes.toFurnace(value.type(), now);
            return out.equals(value) || out.equals(PacketDelivery.convert(PacketDelivery.fromFurnace(value))) ? value : out;
        } catch (RuntimeException e) {
            warn("to", value.type(), "compat.pl-out-convert-back-failed", e);
            return value;
        }
    }

    /** 처리기를 지난 shim → Furnace. 손대지 않았으면 받은 값 그대로. */
    private ClientboundPacket restore(ClientboundPacket value, Packet<?> after) {
        try {
            ClientboundPacket out = PacketDelivery.convert(after);
            if (out.equals(value)) return value;
            // 되돌리기가 값을 조금 바꾸는 종류가 있다(와이어 반올림 등) — 손대지 않은 shim 을 새로 만들어 되돌린 것과 같으면 처리기는 손대지 않았다
            if (!PacketDelivery.losslessRoundTrip(value.type()) && out.equals(PacketDelivery.convert(PacketDelivery.fromFurnace(value)))) return value;
            return out;
        } catch (RuntimeException e) {
            warn("to", value.type(), "compat.pl-out-convert-back-failed", e);
            return value;
        }
    }

    /**
     * 파이프라인을 지난다. 패킷 라이브러리가 채널을 프록시로 바꿔 두었으면 그 가로채기도 이 안에서 지나므로(ProtocolLib 다리는 이 접속을 건너뛴다),
     * 그 다리처럼 주 스레드로 표시한다 — 표시는 라이브러리까지만이고 처리기는 Paper 처럼 네트워크 스레드로 돈다({@link Connection#compatPass}).
     */
    private List<Packet<?>> pass(Packet<?> shim) {
        if (!connection.compatProxied()) return connection.compatPass(shim);
        try (PrimaryThread.Scope scope = PrimaryThread.enter()) {
            return connection.compatPass(shim);
        }
    }

    // ------------------------------------------------------------------ 번들

    /** 처리기에게 보일 shim 이 없는 묶음 속 패킷의 자리. 처리기가 그대로 넘기면 원래 패킷이 그 자리에 나간다. */
    private static final class Opaque implements Packet<ClientGamePacketListener> {
        final ConnectionInternals.BundleItem item;

        Opaque(ConnectionInternals.BundleItem item) { this.item = item; }

        /** 바닐라 {@code Packet#type()}(손 인터페이스에는 없다) — 처리기가 종류를 물으면 답한다. 종류도 모르는 자리는 furnace:opaque. */
        public net.minecraft.network.protocol.PacketType<Opaque> type() {
            var id = item.packet() == null ? "furnace:opaque" : item.packet().type().name();
            return new net.minecraft.network.protocol.PacketType<>(net.minecraft.network.protocol.PacketFlow.CLIENTBOUND, net.minecraft.resources.ResourceLocation.parse(id));
        }
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<?> outboundBundle(List<ConnectionInternals.BundleItem> items) {
        if (!connection.compatHandlersSeeOutbound()) return items;
        tick();
        List<Packet<? super ClientGamePacketListener>> shims = new ArrayList<>(items.size());
        Map<Packet<?>, ConnectionInternals.BundleItem> origin = new IdentityHashMap<>();
        Map<Packet<?>, Object[]> shown = new IdentityHashMap<>();
        boolean opaque = false;
        for (ConnectionInternals.BundleItem i : items) {
            Packet<?> shim = i.packet() == null ? null : show(i.packet(), null);
            if (shim == null) {
                opaque = true;
                shim = new Opaque(i);
            }
            shims.add((Packet<? super ClientGamePacketListener>) shim);
            origin.put(shim, i);
            Object[] plain = plainValues(shim);
            if (plain != null) shown.put(shim, plain);
        }
        if (opaque && connection.compatProxied()) return oneByOne(items);   // 패킷 라이브러리는 모르는 패킷 클래스를 받지 못한다
        List<Packet<?>> left = new ArrayList<>(shims.size());   // 처리기가 묶음을 풀어 따로 썼어도 한 묶음으로 나간다(순서는 같다)
        for (Packet<?> p : pass(new ClientboundBundlePacket(shims))) {
            if (p instanceof BundlePacket<?> b) for (Object sub : b.subPackets()) left.add((Packet<?>) sub);
            else left.add(p);
        }
        List<Object> out = new ArrayList<>(items.size());
        try {
            for (Packet<?> p : left) {
                if (p instanceof Opaque o) {
                    out.add(o.item);
                    continue;
                }
                ConnectionInternals.BundleItem i = origin.get(p);
                if (i != null && untouched(p, shown.get(p))) {
                    out.add(i);
                    continue;
                }
                ClientboundPacket was = i == null ? null : i.packet();
                ClientboundPacket now = was == null ? PacketDelivery.convert(p) : restore(was, p);
                out.add(was != null && now == was ? i : now);
            }
        } catch (RuntimeException e) {
            warn("bundle", null, "compat.pl-out-convert-back-failed", e);
            return items;
        }
        return out;
    }

    private List<?> oneByOne(List<ConnectionInternals.BundleItem> items) {
        List<Object> out = new ArrayList<>(items.size());
        for (ConnectionInternals.BundleItem i : items) {
            if (i.packet() == null) {
                out.add(i);
                continue;
            }
            ClientboundPacket now = outbound(i.packet());
            if (now == i.packet()) out.add(i);
            else if (now != null) out.add(now);
        }
        return out;
    }

    // ------------------------------------------------------------------ 받는 쪽

    @Override
    public ServerboundPacket inbound(ServerboundPacket value) {
        tick();
        if (value instanceof GenericPacket g && !g.readable()) return value;
        Packet<?> shim;
        try {
            shim = ServerboundBridge.fromFurnace(value);
        } catch (RuntimeException e) {
            warn("in-from", value.type(), "compat.pl-in-show-failed", e);
            return value;
        }
        List<Packet<?>> left = connection.compatPassInbound(shim);
        if (left.isEmpty()) return null;
        for (Packet<?> extra : left.subList(0, left.size() - 1)) {   // 처리기가 더 읽힌 것 — 마지막 것 앞에 순서대로 처리한다
            try {
                org.domi.furnace.api.Furnace.server().packets().receive(player, ServerboundBridge.toFurnace(extra));
            } catch (RuntimeException e) {
                warnOnce("in-extra", extra.getClass().getSimpleName(), "compat.pl-in-inject-failed", e);
            }
        }
        try {
            ServerboundPacket out = ServerboundBridge.toFurnace(left.getLast());
            if (ServerboundBridge.same(out, value) || ServerboundBridge.same(out, ServerboundBridge.toFurnace(ServerboundBridge.fromFurnace(value)))) return value;
            return out;
        } catch (RuntimeException e) {
            warn("in-to", value.type(), "compat.pl-in-convert-back-failed", e);
            return value;
        }
    }

    // ------------------------------------------------------------------

    private static final java.util.Set<String> WARNED = java.util.concurrent.ConcurrentHashMap.newKeySet();

    private static void warn(String at, PacketType<?> type, String key, RuntimeException e) { warnOnce(at, type == null ? "bundle" : type.name(), key, e); }

    private static void warnOnce(String at, String name, String key, RuntimeException e) {
        if (WARNED.add(at + ":" + name)) LoggerFactory.getLogger("Furnace").warn(CompatLang.t(key, name, e.getMessage()));
    }
}
