package net.minecraft.network.protocol;

import io.netty.util.AttributeKey;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import net.minecraft.network.PacketListener;

/** 묶음 패킷 처리 정보 shim(Mojang 이름, N3 1단계). 묶음을 안 쓰는 프로토콜은 {@link #EMPTY}. */
interface BundlerInfo {

    AttributeKey<BundlerInfo.Provider> BUNDLER_PROVIDER = AttributeKey.valueOf("bundler");
    int BUNDLE_SIZE_LIMIT = 4096;
    BundlerInfo EMPTY = new None();

    static <T extends PacketListener, P extends BundlePacket<T>> BundlerInfo createForPacket(Class<P> bundlePacketType, Function<Iterable<Packet<T>>, P> bundleFunction,
            BundleDelimiterPacket<T> splitter) {
        return new Bundles<>(bundlePacketType, bundleFunction, splitter);
    }

    /** 묶음 패킷이면 풀어서 넘긴다. */
    void unbundlePacket(Packet<?> packet, Consumer<Packet<?>> consumer);

    /** 묶음 구분 패킷이면 모으개를 준다, 아니면 null. */
    BundlerInfo.Bundler startPacketBundling(Packet<?> splitter);

    interface Bundler {
        /** 묶음이 끝나면 묶음 패킷, 아직이면 null. */
        Packet<?> addPacket(Packet<?> packet);
    }

    interface Provider {
        BundlerInfo getBundlerInfo(PacketFlow side);
    }

    /** 이름 있는 클래스 — 익명이면 {@code $1} 이 Paper 의 {@code $1} 과 겹쳐 그 몸통을 옮기지 못한다. */
    final class None implements BundlerInfo {
        @Override
        public void unbundlePacket(Packet<?> packet, Consumer<Packet<?>> consumer) { consumer.accept(packet); }

        @Override
        public BundlerInfo.Bundler startPacketBundling(Packet<?> splitter) { return null; }
    }

    final class Bundles<T extends PacketListener, P extends BundlePacket<T>> implements BundlerInfo {
        private final Class<P> type;
        private final Function<Iterable<Packet<T>>, P> factory;
        private final BundleDelimiterPacket<T> delimiter;

        Bundles(Class<P> type, Function<Iterable<Packet<T>>, P> factory, BundleDelimiterPacket<T> delimiter) {
            this.type = type;
            this.factory = factory;
            this.delimiter = delimiter;
        }

        @Override
        public void unbundlePacket(Packet<?> packet, Consumer<Packet<?>> consumer) {
            if (packet.getClass() != type) {
                consumer.accept(packet);
                return;
            }
            consumer.accept(delimiter);
            type.cast(packet).subPackets().forEach(consumer);
            consumer.accept(delimiter);
        }

        @Override
        public BundlerInfo.Bundler startPacketBundling(Packet<?> splitter) { return splitter == delimiter ? new Collecting<>(this) : null; }
    }

    final class Collecting<T extends PacketListener, P extends BundlePacket<T>> implements Bundler {
        private final Bundles<T, P> info;
        private final List<Packet<T>> packets = new ArrayList<>();

        Collecting(Bundles<T, P> info) { this.info = info; }

        @Override
        @SuppressWarnings("unchecked")
        public Packet<?> addPacket(Packet<?> packet) {
            if (packet == info.delimiter) return info.factory.apply(packets);
            if (packets.size() >= BUNDLE_SIZE_LIMIT) throw new IllegalStateException("Too many packets in a bundle");
            packets.add((Packet<T>) packet);
            return null;
        }
    }
}
