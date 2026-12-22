// 아이템 동작 등록(Furnace.server().itemBehaviors()). 키는 아이템 종류("minecraft:stick" — 그 종류 전부) 또는 사용자 아이템 키("myplugin:ruby_wand" —
// {@link #tag} 로 표시한 스택만). 한 스택에는 사용자 아이템 키 쪽이 먼저다. 플러그인이 꺼지면 그 플러그인이 건 동작은 떨어지고 바닐라로 돌아간다.
package org.domi.furnace.api.item;

import org.domi.furnace.api.plugin.FurnacePlugin;

/** 이름공간이 없는 키는 minecraft. 한 키에 하나 — 나중에 건 것이 이긴다. 아무 스레드. */
public interface ItemBehaviors {

    /** 사용자 아이템 키를 두는 영속 데이터 키(custom_data 의 PublicBukkitValues — Paper 와 같은 자리라 Furnace 밖에서도 남는다). */
    String CUSTOM_ITEM_KEY = "furnace:custom_item";

    void register(FurnacePlugin plugin, String key, ItemBehavior behavior);

    /** 이 플러그인이 건 동작이면 떼고 true. */
    boolean unregister(FurnacePlugin plugin, String key);

    /** 스택에 사용자 아이템 키를 단 사본. 겉모양(종류·이름·모델)은 그대로다. */
    default ItemStack tag(ItemStack stack, String key) {
        String k = key.indexOf(':') < 0 ? "minecraft:" + key : key;
        return stack.withPersistentData(c -> c.set(CUSTOM_ITEM_KEY, org.domi.furnace.api.persistence.PersistentDataType.STRING, k));
    }

    /** 스택의 사용자 아이템 키, 없으면 null. */
    default String keyOf(ItemStack stack) {
        return stack.persistentData().get(CUSTOM_ITEM_KEY, org.domi.furnace.api.persistence.PersistentDataType.STRING);
    }
}
