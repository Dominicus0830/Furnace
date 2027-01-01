package com.destroystokyo.paper.io;

import java.util.WeakHashMap;

/** Paper SyncLoadFinder 의 상태 칸. 메서드는 Paper 몸통이 채운다. Furnace 는 동기 청크 읽기를 기록하지 않아 표가 비어 있다(Paper 도 기본은 꺼짐). */
public class SyncLoadFinder {

    public static final boolean ENABLED = Boolean.getBoolean("paper.debug-sync-loads");

    @SuppressWarnings("rawtypes")
    private static final WeakHashMap SYNC_LOADS = new WeakHashMap();
}
