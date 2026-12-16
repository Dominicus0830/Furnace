package org.bukkit.block;

/** Paper 1.21.1 Campfire: 모닥불 블록 상태(위에 올린 음식 4칸과 칸마다 굽는 진행). 값은 스냅숏의 것이고 {@link #update} 해야 블록에 실린다. */
public interface Campfire extends TileState {

    /** 올릴 수 있는 칸 수(4). */
    int getSize();

    /** 칸의 음식(비었으면 null). 돌려준 스택은 이 상태의 칸을 비추는 거울이다. */
    org.bukkit.inventory.ItemStack getItem(int index);

    void setItem(int index, org.bukkit.inventory.ItemStack item);

    int getCookTime(int index);

    void setCookTime(int index, int cookTime);

    int getCookTimeTotal(int index);

    void setCookTimeTotal(int index, int cookTimeTotal);

    /** 모든 칸의 굽기를 멈춘다. */
    void stopCooking();

    /** 모든 칸의 굽기를 다시 한다. */
    void startCooking();

    /** 칸의 굽기를 멈춘다(0~3). 부르기 전에 멈춰 있었으면 true. */
    boolean stopCooking(int index);

    /** 칸의 굽기를 다시 한다(0~3). 부르기 전에 멈춰 있었으면 true. */
    boolean startCooking(int index);

    boolean isCookingDisabled(int index);
}
