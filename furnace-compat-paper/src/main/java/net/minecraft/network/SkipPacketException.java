package net.minecraft.network;

import io.netty.handler.codec.EncoderException;

/** 바닐라: 못 쓴 패킷이 건너뛸 수 있는 것이라 접속을 끊지 않는다는 표시. */
public class SkipPacketException extends EncoderException {
    public SkipPacketException(Throwable cause) { super(cause); }
}
