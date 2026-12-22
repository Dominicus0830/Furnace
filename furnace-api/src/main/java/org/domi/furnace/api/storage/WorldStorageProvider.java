// 월드 저장 백엔드 공급자. 부트스트랩의 LifecycleEvents.STORAGE 에서 키로 등록하고, 월드는 키로 고른다
// (WorldCreator.Builder#storage, furnace.properties world-storage.overworld|the_nether|the_end).
package org.domi.furnace.api.storage;

import java.io.IOException;

@FunctionalInterface
public interface WorldStorageProvider {

    /**
     * 이 키를 고른 월드(차원) 하나의 백엔드를 연다. 월드를 만들거나 불러올 때 그 월드의 첫 청크를 읽기 전에 한 번 불린다.
     * 서버는 월드가 사는 동안 돌려준 백엔드를 쥐고, 월드를 내리거나 서버가 멈출 때 {@link ChunkStorage#close()} 를 부른다.
     * 던지면 그 월드는 열리지 않는다(기본 차원이면 서버가 시작하지 않는다).
     */
    ChunkStorage open(WorldStorageContext context) throws IOException;
}
