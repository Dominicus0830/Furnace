package com.velocitypowered.natives.util;

import com.velocitypowered.natives.Native;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;

/** 처리기에 맞는 버퍼를 고른다. */
public class MoreByteBufUtils {

    private MoreByteBufUtils() { throw new AssertionError(); }

    /** 그대로 쓸 수 있으면 참조를 하나 늘려 같은 버퍼를, 아니면 맞는 종류로 베낀 버퍼를 준다. 받은 쪽이 놓아야 한다. */
    public static ByteBuf ensureCompatible(ByteBufAllocator alloc, Native processor, ByteBuf buf) {
        if (isCompatible(processor, buf)) return buf.retain();
        ByteBuf copy = preferredBuffer(alloc, processor, buf.readableBytes());
        copy.writeBytes(buf);
        return copy;
    }

    private static boolean isCompatible(Native processor, ByteBuf buf) {
        return switch (processor.preferredBufferType()) {
            case HEAP_PREFERRED, DIRECT_PREFERRED -> true;
            case DIRECT_REQUIRED -> buf.hasMemoryAddress();
            case HEAP_REQUIRED -> buf.hasArray();
        };
    }

    public static ByteBuf preferredBuffer(ByteBufAllocator alloc, Native processor, int initialCapacity) {
        return switch (processor.preferredBufferType()) {
            case HEAP_REQUIRED, HEAP_PREFERRED -> alloc.heapBuffer(initialCapacity);
            case DIRECT_PREFERRED, DIRECT_REQUIRED -> alloc.directBuffer(initialCapacity);
        };
    }
}
