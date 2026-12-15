package org.bukkit.inventory;

import org.bukkit.Keyed;
import org.bukkit.Material;

/**
 * 아이템 종류(Paper 1.21.1 ItemType). 호환 계층은 레지스트리 키·태그 API(RegistryKey.ITEM, ItemTypeKeys)가 쓰는 만큼만 둔다:
 * 키와 대응하는 {@link Material}. 상수(ItemType.STONE …)·아이템 속성 메서드는 없다 — 그 필드를 읽는 플러그인은 NoSuchFieldError 로 그 자리에서 멈춘다.
 */
public interface ItemType extends Keyed {

    /** 대응하는 재료. */
    Material asMaterial();
}
