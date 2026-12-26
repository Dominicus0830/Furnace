package net.minecraft.network.protocol;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketListener;

/** 묶음 경계 패킷(Mojang 이름). 와이어에서 묶음의 앞뒤에 붙는다 — 플러그인이 직접 보낼 일은 드물다. */
public class BundleDelimiterPacket<T extends PacketListener> implements Packet<T> {

    public BundleDelimiterPacket() {}

    @Override
    public final void write(FriendlyByteBuf buf) {}

    @Override
    public final void handle(T listener) { throw new AssertionError("This packet should be handled by pipeline"); }
}
