// entity_type 태그(바닐라 데이터 생성기의 태그 표에서 읽는다).
package org.domi.furnace.server.entity;

import org.domi.furnace.server.item.ItemContext;

public final class EntityTypeTags {

    private EntityTypeTags() {}

    /** 그 태그에 든 종류 번호들(없으면 null). 데이터 팩이 바꾼 태그가 걸려 있으면 그것(`ItemContext.gameplayTags`). */
    public static int[] ids(String tag) { return ItemContext.gameplayTags().ids("minecraft:entity_type", tag); }

    public static java.util.Set<String> names() { return ItemContext.gameplayTags().tagsOf("minecraft:entity_type").keySet(); }
}
