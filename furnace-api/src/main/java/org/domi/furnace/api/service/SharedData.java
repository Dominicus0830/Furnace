// 플러그인끼리 값을 함께 읽는 저장소. 인터페이스를 맞춰야 하는 ServiceRegistry 와 달리 키와 값만 있으면 된다.
package org.domi.furnace.api.service;

import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import org.domi.furnace.api.plugin.FurnacePlugin;

/**
 * 키는 "이름공간:이름". 읽기는 누구나, 쓰기·지우기는 그 키를 처음 넣은 플러그인만 한다. 플러그인이 꺼지면 그 플러그인의 키는 모두
 * 지워진다. 서버를 끄면 사라진다(저장하지 않는다). 아무 스레드에서나 쓸 수 있다.
 *
 * <p>다른 플러그인은 내 클래스를 못 볼 수 있으므로 값은 JDK·Furnace API 타입(글자, 수, 불변 목록·맵, AtomicLong 등)으로 둔다.
 */
public interface SharedData {

    /** 값을 넣거나 바꾼다. 다른 플러그인의 키면 IllegalStateException. */
    void put(FurnacePlugin plugin, String key, Object value);

    /** 지금 값(없으면 null)을 바꿔 넣는다 — 한 번에 일어난다. 함수가 null 을 돌려주면 지운다. 다른 플러그인의 키면 IllegalStateException. */
    void update(FurnacePlugin plugin, String key, UnaryOperator<Object> change);

    Optional<Object> get(String key);

    /** 값이 그 타입일 때만. */
    default <T> Optional<T> get(String key, Class<T> type) { return get(key).filter(type::isInstance).map(type::cast); }

    /** 자기 키를 지운다. 없거나 남의 키면 false. */
    boolean remove(FurnacePlugin plugin, String key);

    /** 지금 있는 키 전부(복사본). */
    Set<String> keys();

    /** 그 키를 넣은 플러그인 이름. */
    Optional<String> owner(String key);
}
