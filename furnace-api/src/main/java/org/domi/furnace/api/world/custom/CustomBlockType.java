// 등록된 사용자 블록 종류 하나(CustomBlocks#register 가 만든다).
package org.domi.furnace.api.world.custom;

import java.util.Objects;

/**
 * @param key 종류 키({@code <플러그인 namespace>:<name>}) — 청크에 저장되는 값
 * @param spec 바탕 상태·캐기·드롭 명세
 * @param behavior 종류의 동작(종류마다 하나)
 */
public record CustomBlockType(String key, CustomBlockSpec spec, CustomBlockBehavior behavior) {
    public CustomBlockType {
        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(spec, "spec");
        Objects.requireNonNull(behavior, "behavior");
    }

    /**
     * 이 블록을 놓는 아이템({@link CustomBlockSpec#item()} 에 사용자 아이템 키 {@code key} 를 단 것), 명세에 아이템이 없으면 null.
     * 이 아이템으로 블록 면을 오른쪽 클릭하면 서버가 바닐라 블록 아이템처럼 놓는다.
     */
    public org.domi.furnace.api.item.ItemStack item() {
        var i = spec.item();
        if (i == null) return null;
        return i.withPersistentData(c -> c.set(org.domi.furnace.api.item.ItemBehaviors.CUSTOM_ITEM_KEY,
                org.domi.furnace.api.persistence.PersistentDataType.STRING, key));
    }
}
