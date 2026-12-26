package net.minecraft.network.protocol;

import net.minecraft.network.PacketListener;

/** 묶음 패킷(Mojang 이름) — 안의 패킷들을 클라이언트가 한 번에 처리한다. */
class BundlePacket {

    private final Iterable<Packet<T>> packets;

    protected BundlePacket(Iterable<Packet<T>> packets) { this.packets = packets; }

    public final Iterable<Packet<T>> subPackets() { return packets; }

    /** 바닐라처럼 아무것도 쓰지 않는다 — 파이프라인이 풀어서 안의 패킷을 쓴다. */
    @Override
    public final void write(net.minecraft.network.FriendlyByteBuf buf) {}
}
