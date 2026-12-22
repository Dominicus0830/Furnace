package com.velocitypowered.natives.encryption;

import com.velocitypowered.natives.Disposable;
import com.velocitypowered.natives.Native;
import io.netty.buffer.ByteBuf;

/** 연결 암호기. 버퍼의 읽을 자료를 그 자리에서 바꾼다. */
public interface VelocityCipher extends Disposable, Native {
    void process(ByteBuf source);
}
