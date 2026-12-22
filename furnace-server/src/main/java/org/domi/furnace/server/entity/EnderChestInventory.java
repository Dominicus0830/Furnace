// 바닐라 PlayerEnderChestContainer 의 저장분: 플레이어마다 27칸. 어느 엔더 상자를 열든 같은 칸들을 본다(playerdata 의 EnderItems).
// 연결 스레드(저장)와 블록 region 스레드(메뉴 클릭)가 함께 쓰므로 메서드마다 잠근다.
package org.domi.furnace.server.entity;

import java.util.Arrays;

public final class EnderChestInventory {

    public static final int SIZE = 27;

    private final ItemStack[] items = new ItemStack[SIZE];

    /** 주인의 메뉴 잠금(주인의 클릭이 이 안에서 돈다 — 접속 준비가 인벤토리를 바꿔 끼우므로 그때그때 묻는다). 주인이 없으면 null. */
    private final java.util.function.Supplier<org.domi.furnace.server.menu.MenuLock> owner;

    public EnderChestInventory() { this(null); }

    public EnderChestInventory(java.util.function.Supplier<org.domi.furnace.server.menu.MenuLock> owner) {
        this.owner = owner;
        Arrays.fill(items, ItemStack.EMPTY);
    }

    /** 플러그인 창에서 온 읽기·쓰기면 그 클릭이 끝날 때까지 주인의 클릭을 막는다. 이 객체의 모니터를 잡기 전에 부른다. */
    private void touch() {
        if (owner != null && org.domi.furnace.server.menu.PluginWindowGate.inWhole()) owner.get().touch();
    }

    public ItemStack get(int i) {
        touch();
        synchronized (this) {
            return i >= 0 && i < SIZE ? items[i] : ItemStack.EMPTY;
        }
    }

    public void set(int i, ItemStack s) {
        touch();
        synchronized (this) {
            items[i] = s == null ? ItemStack.EMPTY : s;
        }
    }

    /** 칸이 아직 expected 와 같은 객체일 때만 바꾼다(ItemStack 은 불변이라 동일성이 바뀌었으면 칸이 바뀐 것). */
    public boolean replace(int i, ItemStack expected, ItemStack s) {
        touch();
        synchronized (this) {
            if (i < 0 || i >= SIZE || items[i] != expected) return false;
            items[i] = s == null ? ItemStack.EMPTY : s;
            return true;
        }
    }

    public ItemStack[] snapshot() {
        touch();
        synchronized (this) {
            return items.clone();
        }
    }

    public void load(ItemStack[] saved) {
        touch();
        synchronized (this) {
            for (int i = 0; i < SIZE; i++) items[i] = i < saved.length && saved[i] != null ? saved[i] : ItemStack.EMPTY;
        }
    }
}
