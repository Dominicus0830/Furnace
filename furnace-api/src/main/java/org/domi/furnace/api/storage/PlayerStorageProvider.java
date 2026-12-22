// 플레이어 저장 백엔드 공급자. 부트스트랩의 LifecycleEvents.STORAGE 에서 키로 등록하고, furnace.properties player-storage 가 키로 고른다.
package org.domi.furnace.api.storage;

import java.io.IOException;
import java.nio.file.Path;

@FunctionalInterface
public interface PlayerStorageProvider {

    /**
     * 서버 시작 때(첫 접속 전에) 한 번 불린다. mainWorldDirectory 는 바닐라라면 playerdata/·stats/·advancements/ 가 놓일 주 월드 폴더.
     * 서버는 멈출 때까지 돌려준 백엔드를 쥐고 마지막에 {@link PlayerStorage#close()} 를 부른다. 던지면 서버가 시작하지 않는다.
     */
    PlayerStorage open(Path mainWorldDirectory) throws IOException;
}
