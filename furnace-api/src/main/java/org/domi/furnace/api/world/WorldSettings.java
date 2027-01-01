// 월드 하나에 지금 적용되는 furnace.yml 게임 설정. 키는 "묶음.이름"(items.despawn-ticks)이고 목록은 keys() 가 준다.
package org.domi.furnace.api.world;

import java.util.Optional;
import java.util.Set;
import org.domi.furnace.api.plugin.FurnacePlugin;

/**
 * 모든 메서드는 아무 스레드에서 부를 수 있다. 읽기는 미리 풀어 둔 값을 가져오므로 가볍다.
 * type 은 그 키의 종류별 칸에 적는 이름이다(아이템·블록·엔티티 이름, minecraft: 는 생략 가능).
 * 모르는 키·종류와 범위를 벗어난 값은 IllegalArgumentException.
 *
 * <p>플러그인이 정한 값은 파일에 적히지 않고, 같은 자리에 적힌 furnace.yml 값을 이긴다(묶음을 꺼 두어도 남는다). 여러 플러그인이 같은 자리를 정하면
 * 나중에 정한 쪽이 이긴다. 플러그인이 꺼지면 그 플러그인이 정한 값은 모두 사라진다.
 */
public interface WorldSettings {

    /** 값 하나와 그것을 정한 곳. origin 은 운영자에게 보일 글(파일 줄, 플러그인 이름)이고 기본값이면 비어 있다. */
    record Setting(Object value, Optional<String> origin) {}

    /** 모든 키. 묶음 스위치("items.enabled")는 넣지 않지만 다른 메서드에는 쓸 수 있다. */
    Set<String> keys();

    /** 지금 값: Boolean·Integer(틱 포함)·Double·String·글자 목록(List). */
    Object get(String key);

    /** 그 종류의 지금 값. */
    Object get(String key, String type);

    default int getInt(String key) { return ((Number) get(key)).intValue(); }

    default double getDouble(String key) { return ((Number) get(key)).doubleValue(); }

    default boolean getBoolean(String key) { return (Boolean) get(key); }

    /** 값과 그것을 정한 곳. type 은 null 이면 종류를 묻지 않는 값. */
    Setting describe(String key, String type);

    /** 이 월드의 값을 정한다. 이미 적힌 종류별 값은 그대로 이긴다. */
    void set(FurnacePlugin owner, String key, Object value);

    /** 이 월드에서 그 종류의 값을 정한다. type 에 별표나 "#묶음"도 쓸 수 있다. */
    void set(FurnacePlugin owner, String key, String type, Object value);

    /** owner 가 이 월드에 정한 값을 없앤다. type 은 null 이면 종류를 묻지 않는 값. */
    void reset(FurnacePlugin owner, String key, String type);
}
