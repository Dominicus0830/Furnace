// 바닐라 PlayerEnderChestContainer 의 저장분: 플레이어마다 27칸. 어느 엔더 상자를 열든 같은 칸들을 본다(playerdata 의 EnderItems).
// 연결 스레드(저장)와 블록 region 스레드(메뉴 클릭)가 함께 쓰므로 메서드마다 잠근다. 클릭 하나는 통째로 click 안에서 돈다.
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

    /** 이 상자를 보는 창의 클릭 하나가 쥐는 잠금. 늘 이 객체의 모니터보다 먼저 잡고, 기다림에는 한도가 있다(클릭 안의 플러그인 코드가 서로 기다려도 풀린다). */
    private final java.util.concurrent.locks.ReentrantLock clicks = new java.util.concurrent.locks.ReentrantLock();

    /**
     * 창 클릭 하나를 다른 보는 사람의 클릭·플러그인의 쓰기와 겹치지 않게 돌린다.
     * @return 돌렸는가. 거짓이면 아무것도 바뀌지 않았다(부른 쪽이 창을 다시 보낸다)
     */
    public boolean click(Runnable body) {
        if (!lockClicks()) return false;
        try {
            body.run();
            return true;
        } finally {
            clicks.unlock();
        }
    }

    private boolean lockClicks() {
        if (clicks.tryLock()) return true;
        try {
            return clicks.tryLock(org.domi.furnace.server.menu.PluginWindowGate.CLICK_WAIT_MS, java.util.concurrent.TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** 칸 쓰기 하나: 진행 중인 클릭이 끝난 뒤에 쓴다. 한도까지 안 끝나면(처리기가 멈춰 있다) 그대로 쓴다 — 클릭은 처리기가 끝난 뒤 칸을 다시 읽는다. */
    private void write(Runnable body) {
        boolean held = lockClicks();
        try {
            synchronized (this) {
                body.run();
            }
        } finally {
            if (held) clicks.unlock();
        }
    }

    /** 플러그인 창에서 온 읽기·쓰기면 그 클릭이 끝날 때까지 주인의 클릭과 이 상자를 보는 창의 클릭을 막는다. 이 객체의 모니터를 잡기 전에 부른다. */
    private void touch() {
        if (owner == null || !org.domi.furnace.server.menu.PluginWindowGate.inWhole()) return;
        var menu = owner.get();
        menu.touch();
        org.domi.furnace.server.menu.MenuLock.acquire(clicks, menu.owner());
        clicks.unlock();
    }

    public ItemStack get(int i) {
        touch();
        synchronized (this) {
            return i >= 0 && i < SIZE ? items[i] : ItemStack.EMPTY;
        }
    }

    public void set(int i, ItemStack s) {
        touch();
        write(() -> items[i] = s == null ? ItemStack.EMPTY : s);
    }

    /** 칸이 아직 expected 와 같은 객체일 때만 바꾼다(ItemStack 은 불변이라 동일성이 바뀌었으면 칸이 바뀐 것). */
    public boolean replace(int i, ItemStack expected, ItemStack s) {
        touch();
        boolean[] done = new boolean[1];
        write(() -> {
            if (i < 0 || i >= SIZE || items[i] != expected) return;
            items[i] = s == null ? ItemStack.EMPTY : s;
            done[0] = true;
        });
        return done[0];
    }

    public ItemStack[] snapshot() {
        touch();
        synchronized (this) {
            return items.clone();
        }
    }

    public void load(ItemStack[] saved) {
        touch();
        write(() -> {
            for (int i = 0; i < SIZE; i++) items[i] = i < saved.length && saved[i] != null ? saved[i] : ItemStack.EMPTY;
        });
    }
}
