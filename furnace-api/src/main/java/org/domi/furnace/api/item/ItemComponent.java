// 아이템에 붙는 값의 키. 버전에 매이지 않는 이름(minecraft:custom_name)과 API 값 종류를 묶은 것이다.
// 값은 마인크래프트 버전과 무관한 API 타입이다.
// 버전별 저장 꼴과의 변환은 서버가 맡는다(그래서 같은 코드가 이후 버전 서버에서도 돈다).
// 상수는 ItemComponents. 목록에 없는 것은 raw(키) 로 태그의 맨 위 키 하나를 SNBT 문자열 그대로 다룬다.
package org.domi.furnace.api.item;

import java.util.Objects;

public final class ItemComponent<T> {

    private final String id;
    private final Class<?> valueType;
    private final boolean raw;

    ItemComponent(String id, Class<?> valueType) { this(id, valueType, false); }

    private ItemComponent(String id, Class<?> valueType, boolean raw) {
        this.id = raw || id.indexOf(':') >= 0 ? id : "minecraft:" + id;
        this.valueType = Objects.requireNonNull(valueType, "valueType");
        this.raw = raw;
    }

    /** 태그의 맨 위 키({@code CustomModelData}) 하나를 SNBT 문자열 그대로 읽고 쓰는 키. */
    public static ItemComponent<String> raw(String id) {
        return new ItemComponent<>(Objects.requireNonNull(id, "id"), String.class, true);
    }

    /** "minecraft:custom_name" 꼴(raw 면 태그 키 그대로). */
    public String id() { return id; }

    /** raw(id) 로 만든 SNBT 문자열 키인가. */
    public boolean isRaw() { return raw; }

    /** 값의 자바 타입(목록이면 List.class). */
    public Class<?> valueType() { return valueType; }

    @Override
    public boolean equals(Object o) { return o instanceof ItemComponent<?> c && c.id.equals(id) && c.valueType == valueType && c.raw == raw; }

    @Override
    public int hashCode() { return id.hashCode(); }

    @Override
    public String toString() { return "ItemComponent[" + id + "]"; }
}
