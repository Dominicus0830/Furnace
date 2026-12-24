// 패킷 API 구현. 등록은 잠금 아래 목록에 쌓고, 바뀔 때마다 방향별 "id → 리스너 배열" 표를 새로 구워 volatile 로 바꿔 끼운다.
// 패킷 경로(이벤트 루프)는 표 한 칸만 읽는다 — 구독자 없는 id 는 null 이라 디코드·할당이 없다.
package org.domi.furnace.server.plugin.packet;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicLong;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.EventPriority;
import org.domi.furnace.api.event.EventSubscription;
import org.domi.furnace.api.packet.ClientboundPacket;
import org.domi.furnace.api.packet.GenericPacket;
import org.domi.furnace.api.packet.Packet;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.PacketEvent;
import org.domi.furnace.api.packet.PacketListener;
import org.domi.furnace.api.packet.PacketService;
import org.domi.furnace.api.packet.PacketType;
import org.domi.furnace.api.packet.PacketTypes;
import org.domi.furnace.api.packet.ServerboundPacket;
import org.domi.furnace.api.plugin.FurnacePlugin;
import org.domi.furnace.server.net.ConnectionHandler;
import org.domi.furnace.server.net.PacketTap;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.protocol.RawPacket;
import org.domi.furnace.server.plugin.PlayerHandle;
import org.domi.furnace.server.plugin.PluginHost;
import org.domi.furnace.server.i18n.Lang;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class PacketServiceImpl implements PacketService {

    private static final Logger log = LoggerFactory.getLogger("Furnace");

    private record Reg(FurnacePlugin plugin, PacketType<?> type, EventPriority priority, PacketListener<Packet> fn, long order, Object token) {}

    private final PluginHost host;
    private final ProtocolCodec codec;
    private final Object lock = new Object();
    private final List<Reg> regs = new ArrayList<>();   // lock 아래
    private final AtomicLong order = new AtomicLong();
    private volatile Reg[][] outbound = new Reg[0][];
    private volatile Reg[][] inbound = new Reg[0][];

    public PacketServiceImpl(PluginHost host, ProtocolCodec codec) {
        this.host = host;
        this.codec = codec;
    }

    public ProtocolCodec codec() { return codec; }

    // ------------------------------------------------------------------ 등록

    @Override
    @SuppressWarnings("unchecked")
    public <P extends Packet> EventSubscription listen(FurnacePlugin owner, PacketType<P> type, EventPriority priority, PacketListener<P> listener) {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(type, "type");
        return add(owner, priority, (PacketListener<Packet>) (PacketListener<?>) listener, List.of(type));
    }

    @Override
    public EventSubscription listen(FurnacePlugin owner, EventPriority priority, PacketListener<Packet> listener, PacketType<?>... types) {
        Objects.requireNonNull(owner, "owner");
        if (types.length == 0) throw new IllegalArgumentException("at least one type is required");
        for (PacketType<?> t : types) Objects.requireNonNull(t, "type");
        return add(owner, priority, listener, List.of(types));
    }

    private EventSubscription add(FurnacePlugin owner, EventPriority priority, PacketListener<Packet> fn, List<PacketType<?>> types) {
        Objects.requireNonNull(priority, "priority");
        Objects.requireNonNull(fn, "listener");
        Object token = new Object();
        synchronized (lock) {
            for (PacketType<?> t : types) {
                if (!isSupported(t)) log.debug("[{}] Subscribed to a packet this server version does not have: {}", name(owner), t);
                regs.add(new Reg(owner, t, priority, fn, order.getAndIncrement(), token));
            }
            rebuild();
        }
        return () -> {
            synchronized (lock) {
                if (regs.removeIf(r -> r.token == token)) rebuild();
            }
        };
    }

    /** 서버 내부 기능이 쓰는 구독(소유 플러그인 없음 — 플러그인이 꺼져도 남는다). */
    @SuppressWarnings("unchecked")
    public <P extends Packet> EventSubscription listenInternal(PacketType<P> type, EventPriority priority, PacketListener<P> listener) {
        return add(null, priority, (PacketListener<Packet>) (PacketListener<?>) listener, List.of(type));
    }

    /** 플러그인이 꺼질 때 그 플러그인의 리스너를 모두 뗀다. */
    public void unregisterAll(FurnacePlugin plugin) {
        synchronized (lock) {
            if (regs.removeIf(r -> r.plugin == plugin)) rebuild();
        }
    }

    private void rebuild() {
        List<Reg> sorted = new ArrayList<>(regs);
        sorted.sort(Comparator.comparing(Reg::priority).thenComparingLong(Reg::order));
        List<List<Reg>> out = new ArrayList<>(), in = new ArrayList<>();
        for (Reg r : sorted) {
            List<List<Reg>> table = r.type.direction() == PacketDirection.CLIENTBOUND ? out : in;
            for (int id : codec.ids(r.type)) {
                while (table.size() <= id) table.add(null);
                if (table.get(id) == null) table.set(id, new ArrayList<>());
                table.get(id).add(r);
            }
        }
        outbound = bake(out);
        inbound = bake(in);
    }

    private static Reg[][] bake(List<List<Reg>> table) {
        Reg[][] a = new Reg[table.size()][];
        for (int i = 0; i < a.length; i++) a[i] = table.get(i) == null ? null : table.get(i).toArray(new Reg[0]);
        return a;
    }

    // ------------------------------------------------------------------ 보내기·넣기

    @Override
    public void send(Player player, ClientboundPacket packet) { serverPlayer(player).send(encodeOutbound(packet, false)); }

    @Override
    public void sendSilently(Player player, ClientboundPacket packet) { serverPlayer(player).send(encodeOutbound(packet, true)); }

    @Override
    public void sendBundle(Player player, java.util.List<? extends ClientboundPacket> packets) { serverPlayer(player).sendBundle(encodeBundle(packets, false)); }

    @Override
    public void sendBundleSilently(Player player, java.util.List<? extends ClientboundPacket> packets) { serverPlayer(player).sendBundle(encodeBundle(packets, true)); }

    /** 번들 안 패킷을 모두 먼저 인코딩한다 — 하나라도 실패하면 아무것도 보내지 않는다. 리스너는 보낼 때(이벤트 루프) 하나씩 본다. */
    public java.util.List<RawPacket> encodeBundle(java.util.List<? extends ClientboundPacket> packets, boolean silent) {
        Objects.requireNonNull(packets, "packets");
        if (packets.size() > BUNDLE_MAX) throw new IllegalArgumentException("too many packets in the bundle: " + packets.size() + " > " + BUNDLE_MAX);
        java.util.List<RawPacket> out = new ArrayList<>(packets.size());
        for (ClientboundPacket p : packets) {
            Objects.requireNonNull(p, "packet");
            if (p.type() == org.domi.furnace.api.packet.PacketTypes.Clientbound.BUNDLE_DELIMITER) throw new IllegalArgumentException("the bundle delimiter is added by the server");
            out.add(encodeOutbound(p, silent));
        }
        return out;
    }

    /**
     * 서버 패킷 → API 패킷(호환 계층의 NMS ServerEntity.sendPairingData: 서버가 만든 스폰 묶음을 플러그인 소비자에게 NMS 패킷으로 넘길 때).
     * 패킷 리스너는 부르지 않는다. 읽을 수 없는 종류면 IllegalStateException.
     */
    public java.util.List<ClientboundPacket> toApi(java.util.List<? extends org.domi.furnace.server.net.protocol.Packet> packets) {
        java.util.List<ClientboundPacket> out = new ArrayList<>(packets.size());
        for (var packet : packets) {
            int id = packet.id();
            PacketType<?> type = codec.clientboundType(id);
            if (type == null || !codec.readable(type)) throw new IllegalStateException("cannot read clientbound packet " + id + " (" + type + ")");
            ByteBuf b = Unpooled.buffer();
            try {
                packet.write(b);
                out.add((ClientboundPacket) codec.decode(type, id, b));
            } finally {
                b.release();
            }
        }
        return out;
    }

    @Override
    public void broadcast(ClientboundPacket packet) {
        RawPacket raw = encodeOutbound(packet, false);
        for (org.domi.furnace.server.entity.Player p : host.core().players()) p.send(raw);
    }

    @Override
    public void receive(Player player, ServerboundPacket packet) { inject(player, packet, false); }

    @Override
    public void receiveSilently(Player player, ServerboundPacket packet) { inject(player, packet, true); }

    /** 서버 내부에서 보낼 때(변장 등): 버전 변환 계층으로 인코딩한 패킷. 플러그인 리스너는 거친다. */
    public RawPacket encode(ClientboundPacket packet) { return encodeOutbound(packet, false); }

    /** 접속 걸개(플러그인의 netty 처리기)를 이미 지난 패킷. 패킷 리스너는 거친다. */
    public RawPacket encodePastTap(ClientboundPacket packet) {
        RawPacket r = encodeOutbound(packet, false);
        return new RawPacket(r.id(), r.body(), r.source(), false, true);
    }

    /** {@link #encodePastTap} 의 번들판. */
    public java.util.List<RawPacket> encodeBundlePastTap(java.util.List<? extends ClientboundPacket> packets) {
        java.util.List<RawPacket> out = encodeBundle(packets, false);
        out.replaceAll(r -> new RawPacket(r.id(), r.body(), r.source(), false, true));
        return out;
    }

    private RawPacket encodeOutbound(ClientboundPacket packet, boolean silent) {
        Objects.requireNonNull(packet, "packet");
        if (packet.type().direction() != PacketDirection.CLIENTBOUND) throw new IllegalArgumentException("not a server-to-client packet: " + packet.type());
        if (packet.type() == org.domi.furnace.api.packet.PacketTypes.Clientbound.BUNDLE_DELIMITER) {   // 혼자 보내면 짝이 어긋나 클라이언트가 뒤 패킷을 묶음으로 쌓다 끊긴다
            throw new IllegalArgumentException("the bundle delimiter is added by the server - use sendBundle");
        }
        ByteBuf b = Unpooled.buffer();
        try {
            int id = codec.encode(packet, b);
            return new RawPacket(id, ByteBufUtil.getBytes(b), packet, silent);
        } finally {
            b.release();
        }
    }

    private void inject(Player player, ServerboundPacket packet, boolean silent) {
        Objects.requireNonNull(packet, "packet");
        if (packet.type().direction() != PacketDirection.SERVERBOUND) throw new IllegalArgumentException("not a client-to-server packet: " + packet.type());
        org.domi.furnace.server.entity.Player p = serverPlayer(player);
        ByteBuf body = Unpooled.buffer();
        ByteBuf frame;
        try {
            int id = codec.encode(packet, body);
            frame = Unpooled.buffer(body.readableBytes() + 5);
            Types.writeVarInt(frame, id);
            frame.writeBytes(body);
        } finally {
            body.release();
        }
        ConnectionHandler h = p.channel() != null ? p.channel().pipeline().get(ConnectionHandler.class) : null;   // 월드에 없는 플레이어는 연결이 없다
        if (h == null) {
            frame.release();
            return;
        }
        h.injectPlay(frame, silent);
    }

    private static org.domi.furnace.server.entity.Player serverPlayer(Player player) {
        Objects.requireNonNull(player, "player");
        if (player instanceof PlayerHandle ph) return ph.handle();
        throw new IllegalArgumentException("not a player of this server: " + player);
    }

    @Override
    public boolean isSupported(PacketType<?> type) { return codec.ids(type).length > 0; }

    @Override
    public Collection<PacketType<?>> supportedTypes(PacketDirection direction) {
        List<PacketType<?>> out = new ArrayList<>();
        for (PacketType<?> t : PacketTypes.all(direction)) if (isSupported(t)) out.add(t);
        return List.copyOf(out);
    }

    @Override
    public boolean isReadable(PacketType<?> type) { return isSupported(type) && codec.readable(java.util.Objects.requireNonNull(type, "type")); }

    @Override
    public java.util.List<org.domi.furnace.api.packet.PacketField<?>> fields(PacketType<?> type) { return codec.fields(java.util.Objects.requireNonNull(type, "type")); }

    @Override
    public int nextEntityId() { return host.core().world().entityIds().next(); }

    @Override
    public int protocolVersion() { return codec.protocolVersion(); }

    @Override
    public java.util.OptionalInt entityDataIndex(org.domi.furnace.api.entity.data.EntityDataKey<?> key) {
        return codec.entityDataIndex(java.util.Objects.requireNonNull(key, "key"));
    }

    @Override
    public boolean hasEntityData(String entityType, org.domi.furnace.api.entity.data.EntityDataKey<?> key) {
        return codec.hasEntityData(java.util.Objects.requireNonNull(entityType, "entityType"), java.util.Objects.requireNonNull(key, "key"));
    }

    // ------------------------------------------------------------------ 연결마다

    /** play 진입 때: 이 플레이어 연결에 가로채기 지점을 붙인다. */
    public void attach(org.domi.furnace.server.entity.Player p) {
        p.channel().attr(PacketTap.KEY).set(new Tap(p));
    }

    /** 이 접속에 걸개를 건다(하나뿐, null 이면 뗀다). play 에 들어가기 전이면 아무 일도 없다. 아무 스레드. */
    public void connectionTap(org.domi.furnace.server.entity.Player p, ConnectionTap tap) {
        if (p.channel().attr(PacketTap.KEY).get() instanceof Tap t) t.connection = tap;
    }

    /** 푼 패킷 하나. body 는 푸느라 쓴 본문(담아 둘 때는 null). */
    private record Decoded(org.domi.furnace.server.net.protocol.Packet packet, ClientboundPacket value, byte[] body) {}

    /**
     * 네트워크 스레드마다 최근에 푼 패킷. 엔티티 이동 하나는 보는 플레이어 수만큼 같은 객체로 나가므로 접속마다 다시 풀지 않는다.
     * {@link #PLAIN} 인 작은 레코드만 담는다(칸 수만큼만 붙들고 있는다). 푼 값은 바뀌지 않아 접속끼리 나눠도 된다 — 처리기가 만지는 shim 은 접속마다 새로 만든다.
     */
    private static final io.netty.util.concurrent.FastThreadLocal<Decoded[]> DECODED = new io.netty.util.concurrent.FastThreadLocal<>() {
        @Override
        protected Decoded[] initialValue() { return new Decoded[256]; }
    };

    /** 내용이 기본형뿐인 레코드라 만든 뒤 바뀌지 않는 패킷 클래스인가. */
    private static final ClassValue<Boolean> PLAIN = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            if (!type.isRecord()) return false;
            for (var c : type.getRecordComponents()) if (!c.getType().isPrimitive()) return false;
            return true;
        }
    };

    private final class Tap implements PacketTap {

        private final org.domi.furnace.server.entity.Player player;
        private PlayerHandle api;   // 이벤트 루프에서만
        /** 이 접속에만 걸린 걸개(플러그인의 netty 처리기). 없으면 null — 그때 드는 비용은 이 칸을 읽는 것뿐이다. */
        private volatile ConnectionTap connection;

        Tap(org.domi.furnace.server.entity.Player player) { this.player = player; }

        private PlayerHandle api() {
            PlayerHandle a = api;
            if (a == null) api = a = host.player(player);
            return a;
        }

        @Override
        public org.domi.furnace.server.net.protocol.Packet outbound(org.domi.furnace.server.net.protocol.Packet packet) {
            org.domi.furnace.server.net.protocol.Packet out = listeners(packet);
            ConnectionTap c = connection;
            if (c != null && out != null && !skipsTap(packet)) out = tapped(c, out);
            if (out != null && out != packet) packet.discard();   // 다른 것을 보낸다 — 원래 패킷이 든 본문(청크)은 여기서 놓는다. 버리면 부른 쪽이 놓는다
            return out;
        }

        @Override
        public boolean watches(org.domi.furnace.server.net.protocol.Packet packet) {
            if (connection != null) return true;
            Reg[][] table = outbound;
            int id = packet.id();
            return id >= 0 && id < table.length && table[id] != null;
        }

        /** 걸개를 거치지 않는 패킷: 조용히 보낸 것, 처리기를 이미 지난 것. */
        private static boolean skipsTap(org.domi.furnace.server.net.protocol.Packet original) {
            return original instanceof RawPacket r && (r.silent() || r.pastTap());
        }

        /** 걸개에 보일 값. 풀 수 없거나 보지 않는 종류면 null. */
        private Decoded tapValue(ConnectionTap c, org.domi.furnace.server.net.protocol.Packet p) {
            PacketType<?> type = codec.clientboundType(p.id());
            if (type == null || !codec.readable(type) || !c.wantsOutbound(type)) return null;
            if (p instanceof RawPacket r && r.source() instanceof ClientboundPacket src) return new Decoded(p, src, null);
            Decoded[] seen = PLAIN.get(p.getClass()) ? DECODED.get() : null;
            int slot = seen == null ? 0 : System.identityHashCode(p) & seen.length - 1;
            if (seen != null && seen[slot] instanceof Decoded d && d.packet == p) return d;
            try {
                byte[] body = bytesOf(p);
                ClientboundPacket value = (ClientboundPacket) codec.decode(type, p.id(), Unpooled.wrappedBuffer(body));
                if (seen != null) seen[slot] = new Decoded(p, value, null);
                return new Decoded(p, value, body);
            } catch (RuntimeException e) {
                log.debug("Decode failed ({}), sending it without showing it to the pipeline handlers: {}", type, e.toString());
                return null;
            }
        }

        private org.domi.furnace.server.net.protocol.Packet tapped(ConnectionTap c, org.domi.furnace.server.net.protocol.Packet p) {
            Decoded seen = tapValue(c, p);
            if (seen == null) return p;
            ClientboundPacket value = seen.value;
            ClientboundPacket out;
            try {
                out = c.outbound(value, seen.body);
            } catch (RuntimeException | Error e) {
                log.error(Lang.t("packet.listener-error", "netty", value.type()), e);
                return p;
            }
            if (out == value) return p;
            if (out == null) return null;
            try {
                return encodeOutbound(out, true);
            } catch (RuntimeException e) {
                log.warn(Lang.t("packet.encode-failed-send-original", out.type(), e.toString()));
                return p;
            }
        }

        @Override
        public boolean tapsBundles() { return connection != null; }

        @Override
        public List<org.domi.furnace.server.net.protocol.Packet> outboundBundle(List<org.domi.furnace.server.net.protocol.Packet> packets) {
            List<org.domi.furnace.server.net.protocol.Packet> sent = new ArrayList<>(packets.size());
            boolean skip = false;
            for (var p : packets) {
                skip |= skipsTap(p);   // 번들은 한 번에 만들어지므로 하나가 건너뛰면 모두 그렇다
                var q = listeners(p);
                if (q != p) p.discard();
                if (q != null) sent.add(q);
            }
            ConnectionTap c = connection;
            if (c == null || skip || sent.isEmpty()) return sent;
            List<ConnectionTap.Item> items = new ArrayList<>(sent.size());
            for (var p : sent) {
                Decoded seen = tapValue(c, p);
                items.add(new ConnectionTap.Item(p, seen == null ? null : seen.value));
            }
            List<org.domi.furnace.server.net.protocol.Packet> out;
            try {
                List<?> kept = c.outboundBundle(items);
                out = new ArrayList<>();
                if (kept != null) {
                    for (Object o : kept) out.add(o instanceof ConnectionTap.Item i ? i.packet() : encodeOutbound((ClientboundPacket) o, true));
                }
            } catch (RuntimeException | Error e) {
                log.error(Lang.t("packet.listener-error", "netty", "bundle"), e);
                return sent;
            }
            for (var p : sent) if (out.stream().noneMatch(o -> o == p)) p.discard();
            return out;
        }

        /** 패킷 본문 바이트(읽기 위치를 옮기거나 놓지 않는다). */
        private static byte[] bytesOf(org.domi.furnace.server.net.protocol.Packet packet) {
            // 청크 패킷의 write 는 본문을 놓는다 — 놓지 않고 복사해 읽는다. 손대지 않으면 원래 패킷(공유 압축 프레임 길)을 그대로,
            // 취소면 부른 쪽이 한 번만 놓는다(PR #399 검토 R2·S3: 예전엔 여기서 놓고 취소 때 또 놓아 IllegalReferenceCountException)
            if (packet instanceof org.domi.furnace.server.net.protocol.play.LevelChunkWithLight chunk) return ByteBufUtil.getBytes(chunk.body());
            if (packet instanceof RawPacket r) return r.body();
            ByteBuf b = Unpooled.buffer();
            try {
                packet.write(b);
                return ByteBufUtil.getBytes(b);
            } finally {
                b.release();
            }
        }

        /** 종류별 패킷 리스너를 거친다. 원래 패킷은 놓지 않는다({@link #outbound} 가 놓는다). */
        private org.domi.furnace.server.net.protocol.Packet listeners(org.domi.furnace.server.net.protocol.Packet packet) {
            RawPacket raw = packet instanceof RawPacket r ? r : null;
            if (raw != null && raw.silent()) return packet;
            int id = packet.id();
            Reg[][] table = outbound;
            Reg[] rs = id >= 0 && id < table.length ? table[id] : null;
            if (rs == null) return packet;
            PacketType<?> type = codec.clientboundType(id);
            if (type == null) return packet;
            Packet value;
            byte[] bytes = null;
            try {
                if (raw != null && raw.source() instanceof Packet src) {
                    value = src;
                } else if (codec.readable(type)) {
                    bytes = bytesOf(packet);
                    value = codec.decode(type, id, Unpooled.wrappedBuffer(bytes));
                } else {
                    value = unreadable(type);
                }
            } catch (RuntimeException e) {
                if (type.typed()) {
                    log.warn(Lang.t("packet.decode-failed", type, e.toString()));
                    return unchanged(packet, id, bytes, null);
                }
                log.debug("Generic decode failed ({}), passing it to the listener without content: {}", type, e.toString());
                value = unreadable(type);
            }
            EventImpl ev = fire(rs, type, value, raw != null);
            if (ev.cancelled) return null;   // 부른 쪽이 원래 패킷을 놓는다(discard)
            if (!ev.modified) return unchanged(packet, id, bytes, ev.readable ? value : null);
            try {
                return encodeOutbound((ClientboundPacket) ev.value, true);
            } catch (RuntimeException e) {
                log.warn(Lang.t("packet.encode-failed-send-original", type, e.toString()));
                return unchanged(packet, id, bytes, ev.readable ? value : null);
            }
        }

        /** 손대지 않은 원래 패킷: 이미 쓴 바이트가 있으면 그것(다시 쓰지 않게, 푼 값은 걸개가 다시 쓴다), 청크는 본문을 놓지 않았으므로 원래 패킷 그대로. */
        private static org.domi.furnace.server.net.protocol.Packet unchanged(org.domi.furnace.server.net.protocol.Packet packet, int id, byte[] bytes, Packet value) {
            if (packet instanceof org.domi.furnace.server.net.protocol.play.LevelChunkWithLight) return packet;
            return bytes != null ? new RawPacket(id, bytes, value, true) : packet;
        }

        @Override
        public ByteBuf inbound(int packetId, ByteBuf body, boolean pluginPacket) {
            ConnectionTap c = connection;
            if (c == null || pluginPacket) return inboundListeners(packetId, body, pluginPacket);   // 플러그인이 넣은 것은 처리기를 지난 뒤의 자리다
            PacketType<?> type = codec.serverboundType(packetId);
            if (type == null || !codec.readable(type) || !c.wantsInbound(type)) return inboundListeners(packetId, body, false);
            ServerboundPacket value, out;
            try {
                value = (ServerboundPacket) codec.decode(type, packetId, body.duplicate());
            } catch (RuntimeException e) {
                return inboundListeners(packetId, body, false);   // 잘못된 패킷 — 서버 본래 처리(바닐라처럼 끊기 등)에 맡긴다
            }
            try {
                out = c.inbound(value);
            } catch (RuntimeException | Error e) {
                log.error(Lang.t("packet.listener-error", "netty", type), e);
                out = value;
            }
            if (out == null) return null;
            if (out == value) return inboundListeners(packetId, body, false);
            ByteBuf frame;
            try {
                frame = frame(out);
            } catch (RuntimeException e) {
                log.warn(Lang.t("packet.encode-failed-handle-original", out.type(), e.toString()));
                return inboundListeners(packetId, body, false);
            }
            ByteBuf changed = frame.duplicate();
            ByteBuf r = null;
            try {
                r = inboundListeners(Types.readVarInt(changed), changed, false);
            } finally {
                if (r != changed) frame.release();
            }
            return r == changed ? frame : r;
        }

        /** [VarInt id][본문]. */
        private ByteBuf frame(Packet packet) {
            ByteBuf b = Unpooled.buffer();
            try {
                int id = codec.encode(packet, b);
                ByteBuf frame = Unpooled.buffer(b.readableBytes() + 5);
                Types.writeVarInt(frame, id);
                frame.writeBytes(b);
                return frame;
            } finally {
                b.release();
            }
        }

        /** 종류별 받는 패킷 리스너를 거친다(규약은 {@link PacketTap#inbound}). */
        private ByteBuf inboundListeners(int packetId, ByteBuf body, boolean pluginPacket) {
            Reg[][] table = inbound;
            Reg[] rs = packetId >= 0 && packetId < table.length ? table[packetId] : null;
            if (rs == null) return body;
            PacketType<?> type = codec.serverboundType(packetId);
            if (type == null) return body;
            Packet value;
            try {
                value = codec.readable(type) ? codec.decode(type, packetId, body.duplicate()) : unreadable(type);
            } catch (RuntimeException e) {
                if (type.typed()) return body;   // 잘못된 패킷 — 서버 본래 처리(바닐라처럼 끊기 등)에 맡긴다
                value = unreadable(type);        // 범용: 관찰·취소는 되게
            }
            EventImpl ev = fire(rs, type, value, pluginPacket);
            if (ev.cancelled) return null;
            if (!ev.modified) return body;
            try {
                return frame(ev.value);
            } catch (RuntimeException e) {
                log.warn(Lang.t("packet.encode-failed-handle-original", type, e.toString()));
                return body;
            }
        }

        private EventImpl fire(Reg[] rs, PacketType<?> type, Packet value, boolean plugin) {
            EventImpl ev = new EventImpl(codec, api(), type, value, plugin, value instanceof GenericPacket g ? g.readable() : true);
            for (Reg r : rs) {
                ev.monitor = r.priority == EventPriority.MONITOR;
                try {
                    r.fn.onPacket(ev);
                } catch (Throwable t) {
                    log.error(Lang.t("packet.listener-error", name(r.plugin), type), t);
                }
            }
            return ev;
        }
    }

    private static String name(FurnacePlugin p) {
        if (p == null) return "Furnace";
        try {
            return p.name();
        } catch (RuntimeException e) {   // 로더 밖에서 만든 플러그인(시험)
            return p.getClass().getSimpleName();
        }
    }

    @SuppressWarnings("unchecked")
    private static GenericPacket unreadable(PacketType<?> type) { return GenericPacket.unreadable((PacketType<GenericPacket>) type); }

    @SuppressWarnings("rawtypes")
    private static final class EventImpl implements PacketEvent {

        /** 구분자 하나만 빠지면 짝이 어긋나 클라이언트가 뒤 패킷을 묶음으로 쌓다가(4096개) 끊긴다. */
        private static final String BUNDLE_PAIR = "A bundle delimiter cannot be cancelled or replaced (the client disconnects when the pair is broken) - cancel the packets inside the bundle instead";

        private final Player player;
        private final PacketType<?> type;
        private final ProtocolCodec codec;
        private final boolean plugin, readable;
        Packet value;
        boolean cancelled, modified, monitor;

        EventImpl(ProtocolCodec codec, Player player, PacketType<?> type, Packet value, boolean plugin, boolean readable) {
            this.codec = codec;
            this.player = player;
            this.type = type;
            this.value = value;
            this.plugin = plugin;
            this.readable = readable;
        }

        @Override
        public Player player() { return player; }

        @Override
        public PacketType type() { return type; }

        @Override
        public Packet packet() { return value; }

        @Override
        public void setPacket(Packet packet) {
            if (monitor) throw new IllegalStateException("a MONITOR listener cannot change the packet");
            Objects.requireNonNull(packet, "packet");
            if (!readable) throw new UnsupportedOperationException("a packet whose content could not be read cannot be replaced: " + type);
            if (type == org.domi.furnace.api.packet.PacketTypes.Clientbound.BUNDLE_DELIMITER) throw new UnsupportedOperationException(BUNDLE_PAIR);
            if (packet.type() != type) throw new IllegalArgumentException("must be the same type: " + type + " ← " + packet.type());
            if (packet instanceof GenericPacket g && !g.readable()) throw new IllegalArgumentException("cannot be replaced by a packet without content: " + type);
            // 쓸 수 없는 값(빠진·모르는 필드, 범위 밖, 없는 이름)은 여기서 리스너에게 바로 알린다 — 나중에 실패하면 원래 패킷이 나가 버린다
            ByteBuf check = Unpooled.buffer();
            try {
                codec.encode(packet, check);
            } finally {
                check.release();
            }
            value = packet;
            modified = true;
        }

        @Override
        public boolean isCancelled() { return cancelled; }

        @Override
        public void setCancelled(boolean c) {
            if (monitor) throw new IllegalStateException("a MONITOR listener cannot cancel");
            if (c && type == org.domi.furnace.api.packet.PacketTypes.Clientbound.BUNDLE_DELIMITER) throw new UnsupportedOperationException(BUNDLE_PAIR);
            cancelled = c;
        }

        @Override
        public boolean isPluginPacket() { return plugin; }

        @Override
        public String toString() { return "PacketEvent[" + type + ", " + value + (cancelled ? ", cancelled" : "") + "]"; }
    }
}
