// 아이템 내구도가 깎인 까닭. PlayerItemDamageEvent·EntityDamageItemEvent 의 cause().
package org.domi.furnace.api.event.entity;

public enum ItemDamageCause {
    /** 도구로 블록을 캠. */
    BLOCK_BREAK,
    /** 무기·도구로 개체를 때림. */
    ATTACK,
    /** 아이템 사용(괭이질·가위·부싯돌·낚싯대·솔 등). */
    ITEM_USE,
    /** 활·쇠뇌 발사. */
    RANGED_WEAPON,
    /** 방패로 막음. */
    SHIELD_BLOCK,
    /** 피해를 받아 방어구가 닳음. */
    ARMOR_HIT,
    /** 겉날개 활공. */
    ELYTRA_GLIDE,
    /** 마법부여 효과(가시·영혼 가속). */
    ENCHANTMENT,
    /** 플러그인이 API 로 깎음(Bukkit damageItemStack 등). */
    PLUGIN
}
