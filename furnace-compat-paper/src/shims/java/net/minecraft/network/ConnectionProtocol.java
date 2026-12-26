package net.minecraft.network;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMaps;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.Object2IntMap;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.protocol.BundleDelimiterPacket;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.BundlerInfo;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import org.domi.furnace.api.packet.PacketDirection;
import org.domi.furnace.api.packet.schema.PacketDef;
import org.domi.furnace.api.packet.schema.PacketSchema;
import org.domi.furnace.api.packet.schema.ProtocolIds;
import org.domi.furnace.compat.nms.NmsPacketCodecs;

/**
 * 연결 단계와 그 단계의 패킷 번호표 shim(Mojang 이름). 상수(생성자 인자 포함)와 순서는 명세가 정한다. 번호는 furnace-api 의 번호 표
 * ({@link ProtocolIds})에서, 읽는 함수는 {@link NmsPacketCodecs} 에서 온다. 패킷 라이브러리가 리플렉션으로 {@code flows} 와 {@link PacketSet} 의 칸을 읽으므로
 * 이름과 형식이 바닐라와 같다.
 */
enum ConnectionProtocol implements BundlerInfo.Provider {

    public static final int NOT_REGISTERED = -1;

    private static final Map<Class<? extends Packet<?>>, ConnectionProtocol> PROTOCOL_BY_PACKET = new HashMap<>();

    static {
        for (ConnectionProtocol p : values()) {
            for (PacketSet<?> set : p.flows.values()) {
                set.listAllPackets(c -> {
                    ConnectionProtocol before = PROTOCOL_BY_PACKET.put(c, p);
                    if (before != null && before != p) {
                        throw new IllegalStateException("Packet " + c + " is already assigned to protocol " + before + " - can't reassign to " + p);
                    }
                });
            }
        }
    }

    private final int id;
    private final Map<PacketFlow, ? extends PacketSet<?>> flows;

    ConnectionProtocol(int id, String table) {
        this.id = id;
        Map<PacketFlow, PacketSet<?>> sets = new EnumMap<>(PacketFlow.class);
        for (PacketDirection d : PacketDirection.values()) {
            List<ProtocolIds.Entry> entries = ProtocolIds.current().entries(table, d);
            if (!entries.isEmpty()) sets.put(d == PacketDirection.CLIENTBOUND ? PacketFlow.CLIENTBOUND : PacketFlow.SERVERBOUND, packetSet(entries, d));
        }
        this.flows = sets;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static PacketSet<?> packetSet(List<ProtocolIds.Entry> entries, PacketDirection d) {
        PacketSet set = new PacketSet();
        for (ProtocolIds.Entry e : entries) {
            PacketDef def = PacketSchema.current().packet(e.holder(), d, e.wireName())
                    .orElseThrow(() -> new IllegalStateException("packet kind missing from the schema: " + e));
            if (e.wireName().equals("bundle_delimiter")) {
                set.withBundlePacket(net.minecraft.network.protocol.game.ClientboundBundlePacket.class,
                        (Function) l -> new net.minecraft.network.protocol.game.ClientboundBundlePacket((Iterable) l));
                continue;
            }
            try {
                set.addPacket(Class.forName(def.binaryName(), false, ConnectionProtocol.class.getClassLoader()), (Function<FriendlyByteBuf, Packet>) b -> NmsPacketCodecs.read(def, b));
            } catch (ClassNotFoundException x) {
                throw new IllegalStateException(x);
            }
        }
        return set;
    }

    public int getPacketId(PacketFlow side, Packet<?> packet) { return flows.get(side).getId(packet.getClass()); }

    @Override
    public BundlerInfo getBundlerInfo(PacketFlow side) { return flows.get(side).bundlerInfo(); }

    public Int2ObjectMap<Class<? extends Packet<?>>> getPacketsByIds(PacketFlow side) {
        PacketSet<?> set = flows.get(side);
        if (set == null) return Int2ObjectMaps.emptyMap();
        Int2ObjectMap<Class<? extends Packet<?>>> out = new Int2ObjectOpenHashMap<>();
        set.classToId.forEach((c, i) -> out.put(i.intValue(), c));
        return out;
    }

    public Packet<?> createPacket(PacketFlow side, int packetId, FriendlyByteBuf buf) { return flows.get(side).createPacket(packetId, buf); }

    public int getId() { return id; }

    public static ConnectionProtocol getById(int id) {
        for (ConnectionProtocol p : values()) if (p.id == id) return p;
        return null;
    }

    public static ConnectionProtocol getProtocolForPacket(Packet<?> handler) { return PROTOCOL_BY_PACKET.get(handler.getClass()); }

    /** 한 단계, 한 방향의 번호표. 등록 순서가 와이어 번호다. */
    static class PacketSet<T extends PacketListener> {

        final Object2IntMap<Class<? extends Packet<T>>> classToId = new Object2IntOpenHashMap<>();
        private final List<Function<FriendlyByteBuf, ? extends Packet<T>>> idToDeserializer = new ArrayList<>();
        private BundlerInfo bundlerInfo = BundlerInfo.EMPTY;
        private final Set<Class<? extends Packet<T>>> extraClasses = new HashSet<>();

        PacketSet() { classToId.defaultReturnValue(NOT_REGISTERED); }

        public <P extends Packet<T>> PacketSet<T> addPacket(Class<P> type, Function<FriendlyByteBuf, P> factory) {
            int before = classToId.put(type, idToDeserializer.size());
            if (before != NOT_REGISTERED) throw new IllegalArgumentException("Packet " + type + " is already registered to ID " + before);
            idToDeserializer.add(factory);
            return this;
        }

        @SuppressWarnings("unchecked")
        public <P extends BundlePacket<T>> PacketSet<T> withBundlePacket(Class<P> bundleType, Function<Iterable<Packet<T>>, P> bundler) {
            if (bundlerInfo != BundlerInfo.EMPTY) throw new IllegalStateException("Bundle packet already configured");
            BundleDelimiterPacket<T> delimiter = (BundleDelimiterPacket<T>) NmsPacketCodecs.delimiter();
            addPacket((Class<BundleDelimiterPacket<T>>) (Class<?>) BundleDelimiterPacket.class, b -> delimiter);
            bundlerInfo = BundlerInfo.createForPacket(bundleType, bundler, delimiter);
            extraClasses.add(bundleType);
            return this;
        }

        public int getId(Class<?> type) { return classToId.getInt(type); }

        public Packet<?> createPacket(int id, FriendlyByteBuf buf) {
            if (id < 0 || id >= idToDeserializer.size()) return null;
            Function<FriendlyByteBuf, ? extends Packet<T>> f = idToDeserializer.get(id);
            return f == null ? null : f.apply(buf);
        }

        public void listAllPackets(Consumer<Class<? extends Packet<?>>> consumer) {
            classToId.keySet().stream().filter(c -> !((Class<?>) c).equals(BundleDelimiterPacket.class)).forEach(consumer);
            extraClasses.forEach(consumer);
        }

        public BundlerInfo bundlerInfo() { return bundlerInfo; }
    }
}
