// 시험용: 다른 패키지 시험이 PluginChunkStorage 의 읽기 재시도 기다림을 바꾼다.
package org.domi.furnace.server.world.anvil;

public final class PluginChunkStorageAccess {

    private PluginChunkStorageAccess() {}

    /** 재시도 기다림을 바꾸고 앞의 값을 돌려준다. */
    public static long[] retries(long[] backoffMs) {
        long[] prev = PluginChunkStorage.readRetryBackoffMs;
        PluginChunkStorage.readRetryBackoffMs = backoffMs;
        return prev;
    }
}
