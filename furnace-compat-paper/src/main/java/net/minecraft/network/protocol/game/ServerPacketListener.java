package net.minecraft.network.protocol.game;

import net.minecraft.network.PacketListener;

/** 서버가 받는 쪽 처리자(바닐라): 처리 중 예외는 적기만 하고 연결을 끊지 않는다. */
public interface ServerPacketListener extends PacketListener {

    @Override
    default boolean shouldPropagateHandlingExceptions() { return false; }
}
