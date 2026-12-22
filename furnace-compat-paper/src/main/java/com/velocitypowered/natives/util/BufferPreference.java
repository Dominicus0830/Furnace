package com.velocitypowered.natives.util;

/** 압축기·암호기가 좋아하거나 꼭 필요로 하는 버퍼 종류. */
public enum BufferPreference {
    HEAP_REQUIRED,
    HEAP_PREFERRED,
    DIRECT_PREFERRED,
    DIRECT_REQUIRED
}
