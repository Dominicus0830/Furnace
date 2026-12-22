// 등록된 사용자 엔티티 종류 하나(CustomEntities#register 가 만든다).
package org.domi.furnace.api.entity.custom;

import java.util.Objects;
import java.util.function.Supplier;

/**
 * @param key 종류 키({@code <플러그인 namespace>:<name>}) — 엔티티 영속 데이터에 저장되는 값
 * @param base 서버·클라이언트가 보는 바닐라 바탕 종류 id({@code minecraft:…})
 * @param behavior 엔티티 하나마다 새 동작을 만드는 공장
 */
public record CustomEntityType(String key, String base, Supplier<? extends CustomEntityBehavior> behavior) {
    public CustomEntityType {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(base, "base");
        Objects.requireNonNull(behavior, "behavior");
    }
}
