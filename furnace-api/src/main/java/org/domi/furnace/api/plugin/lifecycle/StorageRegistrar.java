// 저장 백엔드 등록기(LifecycleEvents.STORAGE). 키로 등록해 두면 월드가 키로 고른다.
package org.domi.furnace.api.plugin.lifecycle;

import org.domi.furnace.api.storage.PlayerStorageProvider;
import org.domi.furnace.api.storage.WorldStorageProvider;

public interface StorageRegistrar {

    /**
     * 월드 저장 백엔드 공급자를 등록한다. 키는 "namespace:path" 이고 namespace 는 이 플러그인의 namespace 여야 한다(없으면 자동으로 붙는다).
     * 핫 리로드로 다시 불리면 같은 키의 공급자를 새 것으로 바꾼다(이미 열린 월드는 연 백엔드를 계속 쓴다).
     *
     * @return 전체 키
     * @throws IllegalArgumentException 키 형식·namespace 가 틀렸거나 다른 플러그인이 이미 쓰는 키일 때
     */
    String worldStorage(String key, WorldStorageProvider provider);

    /**
     * 플레이어 데이터(playerdata·stats·advancements) 저장 백엔드 공급자를 등록한다. 키 규칙은 {@link #worldStorage} 와 같다.
     * furnace.properties 의 {@code player-storage} 가 키로 고른다(서버에 하나). 고르지 않으면 바닐라 파일.
     *
     * @return 전체 키
     */
    String playerStorage(String key, PlayerStorageProvider provider);
}
