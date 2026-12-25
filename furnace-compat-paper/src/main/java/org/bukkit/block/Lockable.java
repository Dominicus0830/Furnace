package org.bukkit.block;

/**
 * Paper 1.21.3 Lockable: 잠긴 블록은 잠금 조건(1.21.2~ 아이템 술어)에 맞는 아이템을 주 손에 든 플레이어만 연다(관전자는 늘 연다).
 * 블록 상태에서 바꾼 열쇠는 {@link BlockState#update} 때 블록에 실린다.
 */
public interface Lockable {

    /** 잠겨 있는가(이름이 아닌 조건으로 잠겨도 참). */
    boolean isLocked();

    /** 잠금 조건이 요구하는 아이템 이름(잠기지 않았거나 이름을 안 보는 조건이면 빈 문자열). */
    String getLock();

    /** 이 이름을 단 아이템만 열 수 있게 잠근다. null·빈 문자열이면 잠금을 푼다. */
    void setLock(String key);

    /** 이 아이템과 같은 종류이고 같은 덧붙인 구성 요소를 가진 아이템만 열 수 있게 잠근다. null 이면 잠금을 푼다. */
    void setLockItem(org.bukkit.inventory.ItemStack key);
}
