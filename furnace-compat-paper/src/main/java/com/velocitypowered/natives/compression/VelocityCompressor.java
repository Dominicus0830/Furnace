package com.velocitypowered.natives.compression;

import com.velocitypowered.natives.Disposable;
import com.velocitypowered.natives.Native;
import io.netty.buffer.ByteBuf;
import java.util.zip.DataFormatException;

/** zlib 압축기. 두 버퍼 모두 이어진 메모리 한 덩이여야 한다. */
public interface VelocityCompressor extends Disposable, Native {

    /** 풀린 크기를 아는 압축 자료를 푼다. 그 크기에서 끝나지 않으면 DataFormatException. */
    void inflate(ByteBuf source, ByteBuf destination, int uncompressedSize) throws DataFormatException;

    void deflate(ByteBuf source, ByteBuf destination) throws DataFormatException;
}
