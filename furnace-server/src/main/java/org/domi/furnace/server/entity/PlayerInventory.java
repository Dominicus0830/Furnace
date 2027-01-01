// 플레이어 인벤토리(창 칸 0..45 + 든 칸) — 플레이어가 가진다. region 스레드(아이템 줍기·쓰기)와 연결 스레드(클릭·저장)가
// 함께 쓰므로 메서드마다 잠근다. 클라이언트 동기(remote·stateId·커서)는 InventoryMenu(AbstractContainerMenu)가 맡는다.
// 창 칸: 0 제작 결과, 1..4 제작 칸, 5..8 머리·가슴·다리·발, 9..35 주, 36..44 핫바, 45 왼손.
package org.domi.furnace.server.entity;

import java.util.Arrays;

public final class PlayerInventory {

    public static final int SIZE = 46;

    /** 칸 잠금 자체 — 플레이어 메뉴 잠금({@link org.domi.furnace.server.menu.MenuLock})만 쓴다(MenuLockStaticTest). */
    public java.util.concurrent.locks.ReentrantLock slotLock() { return lock; }

    /** 이 인벤토리의 플레이어(R2 판정용). 붙기 전이면 null. */
    public Player owner() { return owner; }

    /** 플레이어가 이 인벤토리를 가질 때(Player 생성·접속 준비) 한 번. */
    public void owner(Player p) { this.owner = p; }

    /** 이 인벤토리의 메뉴 잠금(플레이어 메뉴 상태도 이 잠금이 지킨다). */
    public org.domi.furnace.server.menu.MenuLock menuLock() { return menuLock; }

    /** 메서드 하나의 잠금 — 메뉴 잠금과 같은 규칙({@link org.domi.furnace.server.menu.MenuLock#acquire}). */
    private void acquire() { org.domi.furnace.server.menu.MenuLock.acquire(lock, owner); }

    /**
     * 칸 잠금을 묶음으로 쥔다(읽기와 바꾸기 사이에 다른 쓰기가 끼지 않게). 메뉴 잠금과 같은 잠금·같은 규칙(쥔 잠금 기록·R2)이다 — 플러그인 코드를 부르지 않는
     * 짧은 묶음에 쓴다.
     */
    public org.domi.furnace.server.menu.MenuLock.Held holdSlots() { return menuLock.hold(); }


    /** 칸 잠금. 메서드마다 잡고, 플레이어 메뉴 잠금({@link org.domi.furnace.server.menu.MenuLock})도 이 잠금이다 — 메뉴 처리 묶음 동안 칸 읽기·쓰기가 끼지 않는다. */
    private final java.util.concurrent.locks.ReentrantLock lock = new java.util.concurrent.locks.ReentrantLock();
    private final org.domi.furnace.server.menu.MenuLock menuLock = new org.domi.furnace.server.menu.MenuLock(this);
    private volatile Player owner;

    private final ItemStack[] slots = new ItemStack[SIZE];
    private int selected;
    /** 칸이 바뀐 횟수(플러그인의 Inventory#getTimesChanged — 값이 달라졌는지 보는 용도). 잠금 안에서만 쓴다. */
    private volatile int changes;

    public int changes() { return changes; }

    public PlayerInventory() {
        Arrays.fill(slots, ItemStack.EMPTY);
    }

    /** Inventory 번호(0..8 핫바, 9..35 주, 36..39 발·다리·가슴·머리, 40 왼손) → 창 칸. */
    public static int windowSlot(int inventoryIndex) {
        if (inventoryIndex < 9) return 36 + inventoryIndex;
        if (inventoryIndex < 36) return inventoryIndex;
        if (inventoryIndex < 40) return 8 - (inventoryIndex - 36);
        return 45;
    }

    /** windowSlot 의 반대: 창 칸 → Inventory 번호. 제작 결과·제작 칸(0..4)처럼 인벤토리 번호가 없는 칸은 -1. */
    public static int inventoryIndex(int windowSlot) {
        if (windowSlot >= 36 && windowSlot < 45) return windowSlot - 36;
        if (windowSlot >= 9 && windowSlot < 36) return windowSlot;
        if (windowSlot >= 5 && windowSlot <= 8) return 36 + (8 - windowSlot);
        if (windowSlot == 45) return 40;
        return -1;
    }

    public ItemStack get(int windowSlot) {
        acquire();
        try {
            ItemStack s = windowSlot >= 0 && windowSlot < SIZE ? slots[windowSlot] : null;
            return s == null ? ItemStack.EMPTY : s;
        } finally {
            lock.unlock();
        }
    }

    public void set(int windowSlot, ItemStack stack) {
        acquire();
        try {
            slots[windowSlot] = stack == null ? ItemStack.EMPTY : stack;
            stored(windowSlot);
        } finally {
            lock.unlock();
        }
    }

    /**
     * was 를 줄이거나 닳게 한 now 를 그 칸에 놓는다 — 칸에 아직 그 스택이 있을 때만. 바닐라는 읽어 둔 스택 객체를 그 자리에서 고치므로, 그 사이 플러그인이
     * 이벤트에서 칸을 비우거나 다른 스택으로 바꿨으면 칸은 그대로다. 되돌려 쓰면 플러그인이 옮긴 스택이 둘이 된다.
     */
    public boolean update(int windowSlot, ItemStack was, ItemStack now) {
        acquire();
        try {
            ItemStack cur = get(windowSlot);
            return (cur == was || cur.equals(was)) && replace(windowSlot, cur, now);
        } finally {
            lock.unlock();
        }
    }

    /** 그 칸이 아직 expect 이면 now 로 바꾼다. */
    public boolean replace(int windowSlot, ItemStack expect, ItemStack now) {
        acquire();
        try {
            if (get(windowSlot) != expect) return false;
            slots[windowSlot] = now == null ? ItemStack.EMPTY : now;
            stored(windowSlot);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /**
     * 칸에 스택이 놓였다 — 이름·UUID 만 있는 머리면 스킨 확인을 시작한다(바닐라 PlayerHeadItem.verifyComponentsAfterLoad, 스택 생성 때 하는 일을 불변 스택이라
     * 놓이는 칸에서 한다). 조회는 조회 풀에서 돌고 칸 갱신도 거기서 {@link #updateSlots} 으로 들어오므로 이 잠금 안에서 부르는 것이 안전하다.
     */
    private void stored(int windowSlot) {
        changes++;
        ItemStack s = slots[windowSlot];
        if (!org.domi.furnace.server.item.ProfileFill.needsFill(s)) return;
        org.domi.furnace.server.item.ProfileFill.onStore(s, this::updateSlots);
    }

    /**
     * 모든 칸에 fn 을 적용한다: 칸의 지금 값을 fn 에 넘겨 null 이 아닌 값을 돌려주면 객체 동일성 비교-교환으로 쓴다(그새 바뀌었으면 다시 읽어 fn 을 다시 부른다).
     * 머리가 확인되는 동안 칸 사이로 옮겨지거나 다른 스택과 합쳐져도 같은 프로필을 든 칸이 모두 채워진다.
     */
    public void updateSlots(java.util.function.UnaryOperator<ItemStack> fn) {
        for (int ws = 0; ws < SIZE; ws++) {
            for (int attempt = 0; attempt < 16; attempt++) {
                ItemStack cur = get(ws);
                ItemStack next = fn.apply(cur);
                if (next == null || replace(ws, cur, next)) break;
            }
        }
    }

    public ItemStack[] snapshot() {
        acquire();
        try {
            return slots.clone();
        } finally {
            lock.unlock();
        }
    }

    public void load(ItemStack[] saved) {
        acquire();
        try {
            for (int i = 0; i < SIZE; i++) {
                slots[i] = i < saved.length && saved[i] != null ? saved[i] : ItemStack.EMPTY;
                stored(i);
            }
        } finally {
            lock.unlock();
        }
    }

    public void clear() {
        acquire();
        try {
            Arrays.fill(slots, ItemStack.EMPTY);
            changes++;
        } finally {
            lock.unlock();
        }
    }

    public int selected() {
        acquire();
        try {
            return selected;
        } finally {
            lock.unlock();
        }
    }

    public void setSelected(int hotbar) {
        acquire();
        try {
            selected = hotbar;
        } finally {
            lock.unlock();
        }
    }

    /** 든 칸(창 칸 36 + 선택). */
    public int heldWindowSlot() {
        acquire();
        try {
            return 36 + selected;
        } finally {
            lock.unlock();
        }
    }

    /** Inventory.getSuitableHotbarSlot: 지금 칸부터 돌며 빈 칸, 없으면 마법 부여 안 된 칸, 그것도 없으면 지금 칸. */
    public int suitableHotbarSlot() {
        acquire();
        try {
            for (int i = 0; i < 9; i++) {
                int s = (selected + i) % 9;
                if (slots[36 + s].isEmpty()) return s;
            }
            for (int i = 0; i < 9; i++) {
                int s = (selected + i) % 9;
                if (org.domi.furnace.server.item.EnchantTools.levels(slots[36 + s], org.domi.furnace.server.item.EnchantTools.ENCHANTMENTS).isEmpty()) return s;
            }
            return selected;
        } finally {
            lock.unlock();
        }
    }

    /** Inventory.pickSlot(inventoryIndex): 알맞은 핫바 칸을 고르고 그 칸과 inventoryIndex(0..35) 칸을 맞바꾼다. */
    public void pickSlot(int inventoryIndex) { pickSlot(inventoryIndex, suitableHotbarSlot()); }

    /** Paper pickSlot(slot, targetSlot): 올 핫바 칸까지 정한 판. */
    public void pickSlot(int inventoryIndex, int hotbar) {
        acquire();
        try {
            selected = hotbar;
            int a = 36 + selected, b = windowSlot(inventoryIndex);
            ItemStack t = slots[a];
            slots[a] = slots[b];
            slots[b] = t;
            changes++;
        } finally {
            lock.unlock();
        }
    }

    /** Inventory.placeItemBackInInventory: 닳은 것도 가리지 않고 칸마다 그 아이템의 최대 개수까지만 넣는다. 남은 스택을 돌려준다. */
    public ItemStack placeBack(ItemStack stack) { return add(stack, false, 99, false); }

    /**
     * Inventory.add(stack): 손상된 아이템은 빈 칸에만, 아니면 같은 아이템이 덜 찬 칸(든 칸 → 왼손 → 0..35) 다음 빈 칸(0..35)에 나눠 넣는다.
     * 무한 재료(크리에이티브)면 못 넣은 것도 다 넣은 셈. 남은 스택(다 넣었으면 EMPTY)을 돌려준다.
     */
    public ItemStack add(ItemStack stack, boolean infinite, int maxStack, boolean damaged) {
        // 부르는 쪽이 64 를 그대로 넘겨도 아이템의 최대 개수를 넘지 않는다
        maxStack = Math.min(maxStack, org.domi.furnace.server.item.ItemStackCodecs.maxStackSize(stack));
        acquire();
        try {
            if (stack.isEmpty()) return stack;
            if (damaged) {
                int free = freeSlot();
                if (free >= 0) {
                    slots[windowSlot(free)] = stack;
                    stored(windowSlot(free));
                    return ItemStack.EMPTY;
                }
                return infinite ? ItemStack.EMPTY : stack;
            }
            int start = stack.count();
            int left = start;
            int prev;
            do {
                prev = left;
                int slot = slotWithRemainingSpace(stack, maxStack);
                if (slot == -1) slot = freeSlot();
                if (slot == -1) break;
                int ws = windowSlot(slot);
                ItemStack cur = slots[ws];
                int have = cur.isEmpty() ? 0 : cur.count();
                int room = Math.min(maxStack, 99) - have;
                int put = Math.min(left, room);
                if (put <= 0) break;
                slots[ws] = new ItemStack(stack.itemId(), have + put, stack.patch());
                stored(ws);
                left -= put;
            } while (left > 0 && left < prev);
            if (left == start && infinite) return ItemStack.EMPTY;
            return left == 0 ? ItemStack.EMPTY : stack.withCount(left);
        } finally {
            lock.unlock();
        }
    }

    /**
     * CraftBukkit Inventory.canHold(stack): 이 스택 가운데 인벤토리(0..35, 왼손)에 들어갈 개수. 빈 칸이 하나라도 있으면 전부, 아니면 덜 찬 칸의 남은 자리 합.
     * 줍기 이벤트의 remaining(= 개수 - canHold)과 순서를 정하는 값이라 Inventory.add 가 실제로 넣는 양과 같지 않을 수 있다(바닐라 식 그대로).
     */
    public int canHold(ItemStack stack, int maxStack) {
        acquire();
        try {
            int remains = stack.count();
            for (int i = 0; i < 36; i++) {
                ItemStack cur = slots[windowSlot(i)];
                if (cur.isEmpty()) return stack.count();
                if (hasRemainingSpace(cur, stack, maxStack)) remains -= Math.min(maxStack, 99) - cur.count();
                if (remains <= 0) return stack.count();
            }
            ItemStack off = slots[45];
            if (hasRemainingSpace(off, stack, maxStack)) remains -= Math.min(maxStack, 99) - off.count();
            return remains <= 0 ? stack.count() : stack.count() - remains;
        } finally {
            lock.unlock();
        }
    }

    /** Inventory.getSlotWithRemainingSpace: 든 칸 → 왼손(40) → 0..35 의 첫 자리 있는 칸, 없으면 -1. */
    public int slotWithRemainingSpace(ItemStack stack, int maxStack) {
        acquire();
        try {
            if (hasRemainingSpace(slots[36 + selected], stack, maxStack)) return selected;
            if (hasRemainingSpace(slots[45], stack, maxStack)) return 40;
            for (int i = 0; i < 36; i++) if (hasRemainingSpace(slots[windowSlot(i)], stack, maxStack)) return i;
            return -1;
        } finally {
            lock.unlock();
        }
    }

    private static boolean hasRemainingSpace(ItemStack dest, ItemStack stack, int maxStack) {
        return !dest.isEmpty() && dest.itemId() == stack.itemId() && dest.patch().equals(stack.patch()) && maxStack > 1
                && dest.count() < Math.min(maxStack, 99);
    }

    /** Inventory.findSlotMatchingItem: 같은 아이템·컴포넌트가 든 0..35 칸(없으면 -1). */
    public int findSlotMatchingItem(ItemStack stack) {
        acquire();
        try {
            for (int i = 0; i < 36; i++) {
                ItemStack cur = slots[windowSlot(i)];
                if (!cur.isEmpty() && cur.sameItemSameComponents(stack)) return i;
            }
            return -1;
        } finally {
            lock.unlock();
        }
    }

    /** Inventory.addAndPickItem(Paper: 올 핫바 칸을 정한 판): 그 칸에 있던 것은 빈 칸이 있으면 옮기고, 없으면 덮어쓴다. */
    public void addAndPickItem(ItemStack stack, int hotbar) {
        acquire();
        try {
            selected = hotbar;
            int at = 36 + hotbar;
            if (!slots[at].isEmpty()) {
                int free = freeSlot();
                if (free != -1) slots[windowSlot(free)] = slots[at];
            }
            slots[at] = stack;
            changes++;
        } finally {
            lock.unlock();
        }
    }

    private int freeSlot() {
        for (int i = 0; i < 36; i++) if (slots[windowSlot(i)].isEmpty()) return i;
        return -1;
    }

    /** Inventory.contains(stack): 같은 아이템·컴포넌트가 어느 칸에든 있는가. */
    public boolean contains(ItemStack stack) {
        acquire();
        try {
            for (int ws = 5; ws < SIZE; ws++) {
                ItemStack cur = slots[ws];
                if (!cur.isEmpty() && cur.itemId() == stack.itemId() && cur.patch().equals(stack.patch())) return true;
            }
            return false;
        } finally {
            lock.unlock();
        }
    }
}
