// 바닐라 AbstractContainerMenu 이식 — 서버 권위 컨테이너 클릭(doClick 7종)과 클라이언트 동기(remoteSlots·stateId·broadcastChanges).
// 바닐라 필드 대응: slots / lastSlots(리스너용) / remoteSlots(클라이언트가 아는 값) / carried / remoteCarried / quickcraft*.
// ItemStack 이 불변이라 바닐라가 스택을 그 자리에서 바꾸는 곳은 새 스택으로 다시 set 한다. 가방(bundle) 클릭 재정의는 tryItemClickBehaviourOverride.
package org.domi.furnace.server.menu;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.VanillaPort;

@VanillaPort("net.minecraft.world.inventory.AbstractContainerMenu")
public abstract class AbstractContainerMenu {

    public static final int SLOT_CLICKED_OUTSIDE = -999;
    public static final int QUICKCRAFT_HEADER_START = 0;
    public static final int QUICKCRAFT_HEADER_CONTINUE = 1;
    public static final int QUICKCRAFT_HEADER_END = 2;
    public static final int QUICKCRAFT_TYPE_CHARITABLE = 0;
    public static final int QUICKCRAFT_TYPE_GREEDY = 1;
    public static final int QUICKCRAFT_TYPE_CLONE = 2;

    public final int containerId;
    private final String menuType;   // minecraft:menu 레지스트리 이름(인벤토리 메뉴는 null)

    public final List<Slot> slots = new ArrayList<>();
    private final List<ItemStack> lastSlots = new ArrayList<>();
    private final List<ItemStack> remoteSlots = new ArrayList<>();
    /** RemoteSlot.Synchronized.remoteHash: 클라이언트가 클릭에서 해시로만 알려 준 칸(아니면 null — remoteSlots 의 값이 맞다). */
    private final List<org.domi.furnace.server.item.HashedStack> remoteHashes = new ArrayList<>();
    private final List<DataSlot> dataSlots = new ArrayList<>();
    private int[] remoteDataSlots = new int[0];
    private ItemStack carried = ItemStack.EMPTY;
    private ItemStack remoteCarried = ItemStack.EMPTY;
    private org.domi.furnace.server.item.HashedStack remoteCarriedHash;
    private int stateId;
    private int quickcraftType = -1;
    private int quickcraftStatus;
    private final Set<Slot> quickcraftSlots = new LinkedHashSet<>();
    private final List<MenuListener> containerListeners = new ArrayList<>();
    private MenuSynchronizer synchronizer;
    private boolean suppressRemoteUpdates;

    private volatile Object pluginOwner;

    /** 플러그인 Menu 가 연 창이면 그 세션(plugin.MenuSession), 아니면 null. */
    public Object pluginOwner() { return pluginOwner; }

    public void pluginOwner(Object owner) { this.pluginOwner = owner; }

    protected AbstractContainerMenu(String menuType, int containerId) {
        this.menuType = menuType;
        this.containerId = containerId;
    }

    public String menuType() {
        if (menuType == null) throw new UnsupportedOperationException("Unable to construct this menu by type");
        return menuType;
    }

    public static void checkContainerSize(Container c, int expected) {
        if (c.size() < expected) throw new IllegalArgumentException("Container size " + c.size() + " is smaller than expected " + expected);
    }

    /** 바닐라 isValidSlotIndex: -1(커서)·-999(창 밖)·칸 번호. */
    public boolean isValidSlotIndex(int slot) { return slot == -1 || slot == SLOT_CLICKED_OUTSIDE || slot < slots.size(); }

    protected Slot addSlot(Slot slot) {
        slot.index = slots.size();
        slots.add(slot);
        lastSlots.add(ItemStack.EMPTY);
        remoteSlots.add(ItemStack.EMPTY);
        remoteHashes.add(null);
        return slot;
    }

    /** addStandardInventorySlots: 주 인벤토리 27칸 다음 핫바 9칸. */
    protected void addStandardInventorySlots(Container inventory) {
        for (int i = 9; i < 36; i++) addSlot(new Slot(inventory, i));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i));
    }

    protected DataSlot addDataSlot(DataSlot data) {
        dataSlots.add(data);
        remoteDataSlots = Arrays.copyOf(remoteDataSlots, dataSlots.size());   // 바닐라 remoteDataSlots.add(0)
        return data;
    }

    /** 데이터 칸 {@code i} 의 지금 값(바닐라 창의 {@code ContainerData.get(i)} 를 읽는 getter 들이 쓴다). */
    protected final int dataValue(int i) { return dataSlots.get(i).get(); }

    /** 데이터 칸 {@code i} 에 값을 쓴다(바닐라 {@code ContainerData.set(i, v)}). */
    protected final void setDataValue(int i, int value) { dataSlots.get(i).set(value); }

    /** 이 메뉴가 블록에 매인 컨테이너면 그 블록 좌표 {x,y,z}, 아니면 null — 클릭을 그 블록의 region 에서 처리하고 블록이 사라지면 닫는다. */
    public int[] containerBlockPos() { return null; }

    public Slot getSlot(int index) { return slots.get(index); }

    public ItemStack getCarried() { return carried; }

    public void setCarried(ItemStack stack) { carried = stack == null ? ItemStack.EMPTY : stack; }

    /** CraftBukkit AbstractContainerMenu.checkReachable: false 면 stillValid 가 늘 참(플러그인이 force 로 연 블록 창 — 거리·블록을 보지 않는다). */
    public boolean checkReachable = true;

    /** 블록 창을 열 때 보낸 제목의 번역 키(container.crafting 등) — Paper 의 InventoryView#getTitle 이 그 키를 낸다. 모르면 null. */
    public String titleKey;

    /** 플러그인이 정한 제목으로 열렸으면 그 제목(Paper MenuType#create). 아니면 null. */
    public org.domi.furnace.api.text.Text titleText;

    /** CraftBukkit AbstractContainerMenu.broadcastCarriedItem: 지금 커서를 클라이언트가 안다고 적고 바로 보낸다(같아도 보낸다). */
    public void broadcastCarriedItem() {
        setRemoteCarried(carried);
        if (synchronizer != null) synchronizer.sendCarriedChange(this, remoteCarried);
    }

    public int getStateId() { return stateId; }

    /** 바닐라 {@code AbstractContainerMenu#setItem}: 그 칸에 스택을 놓고 상태 번호를 맞춘다. */
    public void setItem(int slot, int stateId, ItemStack stack) {
        getSlot(slot).set(stack);
        this.stateId = stateId;
    }

    /** Paper {@code initializeContents} 의 상태 번호. */
    public void setStateId(int state) { stateId = state; }

    public int incrementStateId() {
        stateId = stateId + 1 & 32767;
        return stateId;
    }

    // ------------------------------------------------------------------ 동기(리스너·클라이언트)

    public void addSlotListener(MenuListener listener) {
        if (!containerListeners.contains(listener)) {
            containerListeners.add(listener);
            broadcastChanges();
        }
    }

    public void setSynchronizer(MenuSynchronizer sync) {
        synchronizer = sync;
        sendAllDataToRemote();
    }

    public void removeSlotListener(MenuListener listener) { containerListeners.remove(listener); }

    /** sendAllDataToRemote: remote 를 지금 상태로 맞추고 전체 내용(새 상태 번호)을 보낸다. */
    public void sendAllDataToRemote() {
        int n = slots.size();
        List<ItemStack> items = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ItemStack s = slots.get(i).getItem();
            items.add(s);
            setRemoteSlot(i, s);
        }
        setRemoteCarried(carried);
        remoteDataSlots = new int[dataSlots.size()];
        for (int i = 0; i < remoteDataSlots.length; i++) remoteDataSlots[i] = dataSlots.get(i).get();
        if (synchronizer != null) synchronizer.sendInitialData(this, items, remoteCarried, remoteDataSlots);
    }

    public List<ItemStack> getItems() {
        List<ItemStack> out = new ArrayList<>(slots.size());
        for (Slot s : slots) out.add(s.getItem());
        return out;
    }

    /** broadcastChanges: 리스너에게 알리고, 클라이언트가 아는 것과 다른 칸·커서·데이터만 보낸다. */
    public void broadcastChanges() {
        for (int i = 0; i < slots.size(); i++) {
            ItemStack cur = slots.get(i).getItem();
            triggerSlotListeners(i, cur);
            synchronizeSlotToRemote(i, cur);
        }
        synchronizeCarriedToRemote();
        for (int i = 0; i < dataSlots.size(); i++) {
            DataSlot d = dataSlots.get(i);
            int v = d.get();
            if (d.checkAndClearUpdateFlag()) updateDataSlotListeners(i, v);
            synchronizeDataSlotToRemote(i, v);
        }
    }

    /** broadcastFullState: 리스너에게 모두 알리고 전체 내용을 다시 보낸다(상태 번호 불일치 때). */
    public void broadcastFullState() {
        for (int i = 0; i < slots.size(); i++) triggerSlotListeners(i, slots.get(i).getItem());
        for (int i = 0; i < dataSlots.size(); i++) {
            DataSlot d = dataSlots.get(i);
            int v = d.get();
            if (d.checkAndClearUpdateFlag()) updateDataSlotListeners(i, v);
        }
        sendAllDataToRemote();
    }

    public void updateDataSlotListeners(int id, int value) {
        for (MenuListener l : containerListeners) l.dataChanged(this, id, value);
    }

    public void triggerSlotListeners(int index, ItemStack cur) {
        ItemStack last = lastSlots.get(index);
        if (!Stacks.matches(last, cur)) {
            lastSlots.set(index, cur);
            for (MenuListener l : containerListeners) l.slotChanged(this, index, last, cur);
        }
    }

    public void synchronizeSlotToRemote(int index, ItemStack cur) {
        if (!suppressRemoteUpdates) {
            if (!remoteMatches(index, cur)) {
                setRemoteSlot(index, cur);
                if (synchronizer != null) synchronizer.sendSlotChange(this, index, cur);
            }
        }
    }

    public void synchronizeDataSlotToRemote(int id, int value) {
        if (!suppressRemoteUpdates) {
            int remote = remoteDataSlots[id];
            if (remote != value) {
                remoteDataSlots[id] = value;
                if (synchronizer != null) synchronizer.sendDataChange(this, id, value);
            }
        }
    }

    public void synchronizeCarriedToRemote() {
        if (!suppressRemoteUpdates) {
            if (!remoteCarriedMatches(carried)) {
                setRemoteCarried(carried);
                if (synchronizer != null) synchronizer.sendCarriedChange(this, remoteCarried);
            }
        }
    }

    /** 동기기가 있으면 칸 하나를 바로 보낸다(제작 결과처럼 서버가 직접 알리는 변경 — 상태 번호는 동기기가 올린다). */
    public void sendSlotChange(int slot, ItemStack stack) {
        if (synchronizer != null) synchronizer.sendSlotChange(this, slot, stack);
    }

    /** 클라이언트가 이미 아는 값(클릭 보고·크리에이티브 칸)을 remote 로 받아들인다 — 되돌려 보내지 않는다. */
    public void setRemoteSlot(int index, ItemStack stack) {
        remoteSlots.set(index, stack);
        remoteHashes.set(index, null);
    }

    /** setRemoteSlotUnsafe: 클릭이 알려 준 칸(해시만). 없는 칸 번호는 버린다. */
    public void receiveRemoteSlot(int index, org.domi.furnace.server.item.HashedStack stack) {
        if (index >= 0 && index < remoteSlots.size()) remoteHashes.set(index, stack);
    }

    public void setRemoteCarried(ItemStack stack) {
        remoteCarried = stack;
        remoteCarriedHash = null;
    }

    /** setRemoteCarried(HashedStack): 클릭이 알려 준 커서(해시만). */
    public void receiveRemoteCarried(org.domi.furnace.server.item.HashedStack stack) { remoteCarriedHash = stack; }

    private boolean remoteCarriedMatches(ItemStack stack) {
        if (remoteCarriedHash == null) return Stacks.matches(remoteCarried, stack);
        if (!remoteCarriedHash.matches(stack)) return false;
        setRemoteCarried(stack);   // 한 번 맞으면 그 값을 적어 두고 다음부터는 값끼리 견준다
        return true;
    }

    public void suppressRemoteUpdates() { suppressRemoteUpdates = true; }

    public void resumeRemoteUpdates() { suppressRemoteUpdates = false; }

    public void setData(int id, int value) { dataSlots.get(id).set(value); }

    // ------------------------------------------------------------------ 클릭

    /** 서버 클릭 처리 진입점(바닐라 clicked). */
    public void clicked(int slotIndex, int button, ClickType type, MenuPlayer player) {
        doClick(slotIndex, button, type, player);
    }

    public static int getQuickcraftType(int button) { return button >> 2 & 3; }

    public static int getQuickcraftHeader(int button) { return button & 3; }

    public static int getQuickcraftMask(int header, int type) { return header & 3 | (type & 3) << 2; }

    public static boolean isValidQuickcraftType(int type, MenuPlayer player) {
        if (type == 0) return true;
        return type == 1 || type == 2 && player.isCreative();
    }

    public void resetQuickCraft() {
        quickcraftStatus = 0;
        quickcraftSlots.clear();
    }

    /**
     * 이 QUICK_CRAFT 클릭(button)이 끝 단계이고 모인 칸이 하나뿐이라 바닐라가 그 칸 PICKUP 으로 바꿔 처리할 것이면 그 칸 번호, 아니면 -1.
     * Paper 는 그 클릭을 PICKUP 클릭으로 처음부터 다시 처리해 플러그인 InventoryClickEvent 를 낸다(1.21.1 drag 수정) — 서버가 같은 일을 하려고 읽는다.
     */
    public int singleSlotQuickCraftEnd(int button) {
        if (quickcraftStatus != 1 || getQuickcraftHeader(button) != 2 || carried.isEmpty() || quickcraftSlots.size() != 1) return -1;
        return quickcraftSlots.iterator().next().index;
    }

    /** 진행 중인 끌어 나누기의 종류(0 고르게, 1 하나씩, 2 가득). */
    public int quickcraftType() { return quickcraftType; }

    /** 진행 중인 끌어 나누기를 버린다(바닐라 resetQuickCraft). */
    public void abortQuickCraft() { resetQuickCraft(); }

    public static boolean canItemQuickReplace(Slot slot, ItemStack stack, boolean ignoreSize) {
        boolean empty = slot == null || !slot.hasItem();
        if (!empty && Stacks.isSameItemSameComponents(stack, slot.getItem())) {
            return slot.getItem().count() + (ignoreSize ? 0 : stack.count()) <= Stacks.maxStack(stack);
        }
        return empty;
    }

    public static int getQuickCraftPlaceCount(Set<Slot> slots, int type, ItemStack stack) {
        return switch (type) {
            case 0 -> (int) Math.floor((float) stack.count() / slots.size());
            case 1 -> 1;
            case 2 -> Stacks.maxStack(stack);
            default -> stack.count();
        };
    }

    public boolean canDragTo(Slot slot) { return true; }

    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return true; }

    private void doClick(int slotIndex, int button, ClickType clickType, MenuPlayer player) {
        if (clickType == ClickType.QUICK_CRAFT) {
            int prevStatus = quickcraftStatus;
            quickcraftStatus = getQuickcraftHeader(button);
            if ((prevStatus != 1 || quickcraftStatus != 2) && prevStatus != quickcraftStatus) {
                resetQuickCraft();
            } else if (carried.isEmpty()) {
                resetQuickCraft();
            } else if (quickcraftStatus == 0) {
                quickcraftType = getQuickcraftType(button);
                if (isValidQuickcraftType(quickcraftType, player)) {
                    quickcraftStatus = 1;
                    quickcraftSlots.clear();
                } else {
                    resetQuickCraft();
                }
            } else if (quickcraftStatus == 1) {
                Slot slot = slots.get(slotIndex);
                ItemStack c = carried;
                if (canItemQuickReplace(slot, c, true) && slot.mayPlace(c)
                        && (quickcraftType == 2 || c.count() > quickcraftSlots.size()) && canDragTo(slot)) {
                    quickcraftSlots.add(slot);
                }
            } else if (quickcraftStatus == 2) {
                if (!quickcraftSlots.isEmpty()) {
                    if (quickcraftSlots.size() == 1) {
                        int only = quickcraftSlots.iterator().next().index;
                        resetQuickCraft();
                        doClick(only, quickcraftType, ClickType.PICKUP, player);
                        return;
                    }
                    ItemStack source = carried;
                    if (source.isEmpty()) {
                        resetQuickCraft();
                        return;
                    }
                    int remaining = carried.count();
                    for (Slot s : quickcraftSlots) {
                        ItemStack c = carried;
                        if (s != null && canItemQuickReplace(s, c, true) && s.mayPlace(c)
                                && (quickcraftType == 2 || c.count() >= quickcraftSlots.size()) && canDragTo(s)) {
                            int existing = s.hasItem() ? s.getItem().count() : 0;
                            int limit = Math.min(Stacks.maxStack(source), s.getMaxStackSize(source));
                            int place = Math.min(getQuickCraftPlaceCount(quickcraftSlots, quickcraftType, source) + existing, limit);
                            remaining -= place - existing;
                            s.setByPlayer(source.withCount(place));
                        }
                    }
                    setCarried(source.withCount(remaining));
                }
                resetQuickCraft();
            } else {
                resetQuickCraft();
            }
        } else if (quickcraftStatus != 0) {
            resetQuickCraft();
        } else if ((clickType == ClickType.PICKUP || clickType == ClickType.QUICK_MOVE) && (button == 0 || button == 1)) {
            boolean primary = button == 0;
            if (slotIndex == SLOT_CLICKED_OUTSIDE) {
                if (!carried.isEmpty()) {
                    if (primary) {
                        player.drop(carried, true);
                        setCarried(ItemStack.EMPTY);
                    } else {
                        player.drop(carried.withCount(1), true);
                        setCarried(carried.withCount(carried.count() - 1));
                    }
                }
            } else if (clickType == ClickType.QUICK_MOVE) {
                if (slotIndex < 0) return;
                Slot slot = slots.get(slotIndex);
                if (!slot.mayPickup(player)) return;
                ItemStack moved = quickMoveStack(player, slotIndex);
                while (!moved.isEmpty() && Stacks.isSameItem(slot.getItem(), moved)) {
                    moved = quickMoveStack(player, slotIndex);
                }
            } else {
                if (slotIndex < 0) return;
                Slot slot = slots.get(slotIndex);
                ItemStack slotItem = slot.getItem();
                ItemStack held = carried;
                if (!tryItemClickBehaviourOverride(player, primary, slot, slotItem, held)
                        && !allowsPickupAllOverride(player, primary, slot, slotItem, held)) {
                    if (slotItem.isEmpty()) {
                        if (!held.isEmpty()) {
                            int n = primary ? held.count() : 1;
                            setCarried(slot.safeInsert(held, n));
                        }
                    } else if (slot.mayPickup(player)) {
                        if (held.isEmpty()) {
                            int n = primary ? slotItem.count() : (slotItem.count() + 1) / 2;
                            Optional<ItemStack> taken = slot.tryRemove(n, Integer.MAX_VALUE, player);
                            taken.ifPresent(s -> {
                                setCarried(s);
                                slot.onTake(player, s);
                                if (slot.takeVoided() && getCarried() == s) setCarried(ItemStack.EMPTY);
                            });
                        } else if (slot.mayPlace(held)) {
                            if (Stacks.isSameItemSameComponents(slotItem, held)) {
                                int n = primary ? held.count() : 1;
                                setCarried(slot.safeInsert(held, n));
                            } else if (held.count() <= slot.getMaxStackSize(held)) {
                                setCarried(slotItem);
                                slot.setByPlayer(held);
                            }
                        } else if (Stacks.isSameItemSameComponents(slotItem, held)) {
                            Optional<ItemStack> taken = slot.tryRemove(slotItem.count(), Stacks.maxStack(held) - held.count(), player);
                            taken.ifPresent(s -> {
                                ItemStack grown = held.withCount(held.count() + s.count());
                                setCarried(grown);
                                slot.onTake(player, s);
                                if (slot.takeVoided() && getCarried() == grown) setCarried(held);
                            });
                        }
                    }
                }
                slot.setChanged();
            }
        } else if (clickType == ClickType.SWAP && (button >= 0 && button < 9 || button == 40)) {
            ItemStack invItem = player.inventoryItem(button);
            Slot slot = slots.get(slotIndex);
            ItemStack slotItem = slot.getItem();
            if (!invItem.isEmpty() || !slotItem.isEmpty()) {
                if (invItem.isEmpty()) {
                    if (slot.mayPickup(player)) {
                        slotItem = slot.swapTaken(slotItem);
                        player.setInventoryItem(button, slotItem);
                        slot.onSwapCraft(slotItem.count());
                        slot.setByPlayer(ItemStack.EMPTY);
                        slot.onTake(player, slotItem);
                        if (slot.takeVoided() && player.inventoryItem(button) == slotItem) player.setInventoryItem(button, ItemStack.EMPTY);
                    }
                } else if (slotItem.isEmpty()) {
                    if (slot.mayPlace(invItem)) {
                        int max = slot.getMaxStackSize(invItem);
                        if (invItem.count() > max) {
                            player.setInventoryItem(button, invItem.withCount(invItem.count() - max));
                            slot.setByPlayer(invItem.withCount(max));
                        } else {
                            player.setInventoryItem(button, ItemStack.EMPTY);
                            slot.setByPlayer(invItem);
                        }
                    }
                } else if (slot.mayPickup(player) && slot.mayPlace(invItem)) {
                    int max = slot.getMaxStackSize(invItem);
                    if (invItem.count() > max) {
                        player.setInventoryItem(button, invItem.withCount(invItem.count() - max));
                        // 누른 칸이 그 번호의 칸 자신이면 바닐라에서는 둘이 같은 객체라 나눈 만큼 이미 줄어 있다 — 그래서 줄인 뒤에 다시 읽는다
                        ItemStack out = slot.getItem();
                        slot.setByPlayer(invItem.withCount(max));
                        slot.onTake(player, out);
                        ItemStack left = player.addToInventory(out);
                        if (!left.isEmpty()) player.drop(left, true);
                    } else {
                        player.setInventoryItem(button, slotItem);
                        slot.setByPlayer(invItem);
                        slot.onTake(player, slotItem);
                    }
                }
            }
        } else if (clickType == ClickType.CLONE && player.isCreative() && carried.isEmpty() && slotIndex >= 0) {
            Slot slot = slots.get(slotIndex);
            if (slot.hasItem()) {
                ItemStack s = slot.getItem();
                setCarried(s.withCount(Stacks.maxStack(s)));
            }
        } else if (clickType == ClickType.THROW && carried.isEmpty() && slotIndex >= 0) {
            Slot slot = slots.get(slotIndex);
            int n = button == 0 ? 1 : slot.getItem().count();
            ItemStack taken = slot.safeTake(n, Integer.MAX_VALUE, player);
            player.drop(taken, true);
            // 묶음 던지기: 결과 칸처럼 꺼낼 때마다 다시 채워지는 칸은 같은 아이템이 나오는 동안 계속 던진다
            while (button == 1 && !taken.isEmpty() && Stacks.isSameItem(slot.getItem(), taken)) {
                taken = slot.safeTake(n, Integer.MAX_VALUE, player);
                player.drop(taken, true);
            }
        } else if (clickType == ClickType.PICKUP_ALL && slotIndex >= 0) {
            Slot slot = slots.get(slotIndex);
            ItemStack held = carried;
            if (!held.isEmpty() && (!slot.hasItem() || !slot.mayPickup(player))) {
                int start = button == 0 ? 0 : slots.size() - 1;
                int step = button == 0 ? 1 : -1;
                for (int pass = 0; pass < 2; pass++) {
                    for (int i = start; i >= 0 && i < slots.size() && held.count() < Stacks.maxStack(held); i += step) {
                        Slot s = slots.get(i);
                        if (s.hasItem() && canItemQuickReplace(s, held, true) && s.mayPickup(player) && canTakeItemForPickAll(held, s)) {
                            ItemStack si = s.getItem();
                            if (pass != 0 || si.count() != Stacks.maxStack(si)) {
                                ItemStack taken = s.safeTake(si.count(), Stacks.maxStack(held) - held.count(), player);
                                held = held.withCount(held.count() + taken.count());
                                setCarried(held);
                            }
                        }
                    }
                }
            }
        }
    }

    /**
     * tryItemClickBehaviourOverride: 든 아이템이 가방이면 overrideStackedOnOther(가방으로 칸을 왼쪽 클릭하면 담고, 빈 칸을 오른쪽 클릭하면 꺼낸다), 거기서
     * 처리하지 않았고 칸의 아이템이 가방이면 overrideOtherStackedOnMe(다른 걸 든 채 왼쪽 클릭하면 담고, 빈손으로 오른쪽 클릭하면 꺼낸다).
     * 가방은 스택을 제자리에서 바꾸므로 여기서는 새 스택을 칸·커서에 다시 둔다.
     */
    private boolean tryItemClickBehaviourOverride(MenuPlayer player, boolean primary, Slot slot, ItemStack slotItem, ItemStack held) {
        if (BundleContents.isBundle(held)) {   // BundleItem.overrideStackedOnOther
            BundleContents c = BundleContents.of(held);
            if (c != null && primary != slotItem.isEmpty()) {
                if (primary) {
                    player.playBundleSound(c.tryTransfer(slot, player) > 0 ? BUNDLE_INSERT : BUNDLE_INSERT_FAIL);
                } else {
                    ItemStack one = c.removeOne();
                    if (one != null) {
                        ItemStack left = slot.safeInsert(one);
                        if (!left.isEmpty()) c.tryInsert(left);
                        else player.playBundleSound(BUNDLE_REMOVE_ONE);
                    }
                }
                setCarried(c.applyTo(held));
                bundleChanged();
                return true;
            }
        }
        if (BundleContents.isBundle(slotItem)) {   // overrideOtherStackedOnMe
            if (primary != held.isEmpty()) {
                BundleContents c = BundleContents.of(slotItem);
                if (c == null) return false;
                ItemStack newCarried = held;
                boolean allowed = slot.allowModification(player);
                if (primary) {
                    int n = allowed ? c.tryInsert(held) : 0;
                    player.playBundleSound(n > 0 ? BUNDLE_INSERT : BUNDLE_INSERT_FAIL);
                    if (n > 0) newCarried = held.withCount(held.count() - n);
                } else if (allowed) {
                    ItemStack one = c.removeOne();
                    if (one != null) {
                        player.playBundleSound(BUNDLE_REMOVE_ONE);
                        newCarried = one;
                    }
                }
                slot.set(c.applyTo(slotItem));
                setCarried(newCarried);
                bundleChanged();
                return true;
            }
            selectBundleItem(slot, slotItem, BundleContents.NONE);
        }
        return false;
    }

    private static final String BUNDLE_INSERT = "minecraft:item.bundle.insert", BUNDLE_INSERT_FAIL = "minecraft:item.bundle.insert_fail",
            BUNDLE_REMOVE_ONE = "minecraft:item.bundle.remove_one";

    /** BundleItem.broadcastChangesOnContainerMenu: 열린 창에 slotsChanged(플레이어 인벤토리) — 제작 결과 등이 다시 계산된다. */
    private void bundleChanged() { slotsChanged(null); }

    private static void selectBundleItem(Slot slot, ItemStack bundle, int index) {
        ItemStack now = BundleContents.toggleSelected(bundle, index);
        if (now != bundle) slot.set(now);
    }

    /** setSelectedBundleItemIndex(bundle_item_selected 패킷): 그 칸의 가방에서 고른 칸을 바꾼다. */
    public void setSelectedBundleItemIndex(int slotIndex, int selected) {
        if (slotIndex < 0 || slotIndex >= slots.size()) return;
        Slot slot = slots.get(slotIndex);
        selectBundleItem(slot, slot.getItem(), selected);
    }

    /** 전체 줍기(더블 클릭) 재정의 자리 — 해당 아이템이 없어 항상 거짓. */
    private boolean allowsPickupAllOverride(MenuPlayer player, boolean primary, Slot slot, ItemStack slotItem, ItemStack held) { return false; }

    // ------------------------------------------------------------------ 빠른 이동

    /** shift-클릭: 옮기고 남은(원래 칸에 있던) 스택을 돌려준다. 옮길 게 없으면 EMPTY. */
    public abstract ItemStack quickMoveStack(MenuPlayer player, int slotIndex);

    /** moveItemStackTo 의 결과: 뭔가 옮겼는가와 남은 스택. */
    public record Moved(boolean changed, ItemStack remaining) { }

    /** moveItemStackTo: stack 을 [start, end) 칸에 합치고(같은 아이템) 빈 칸에 넣는다. reverse 면 끝에서부터. */
    protected Moved moveItemStackTo(ItemStack stack, int start, int end, boolean reverse) {
        boolean changed = false;
        int i = reverse ? end - 1 : start;
        if (Stacks.isStackable(stack)) {
            while (!stack.isEmpty() && (reverse ? i >= start : i < end)) {
                Slot s = slots.get(i);
                ItemStack target = s.getItem();
                if (!target.isEmpty() && Stacks.isSameItemSameComponents(stack, target)) {
                    int sum = target.count() + stack.count();
                    int max = s.getMaxStackSize(target);
                    if (sum <= max) {
                        stack = ItemStack.EMPTY;
                        s.setCountInPlace(target.withCount(sum));
                        changed = true;
                    } else if (target.count() < max) {
                        stack = stack.withCount(stack.count() - (max - target.count()));
                        s.setCountInPlace(target.withCount(max));
                        changed = true;
                    }
                }
                i += reverse ? -1 : 1;
            }
        }
        if (!stack.isEmpty()) {
            i = reverse ? end - 1 : start;
            while (reverse ? i >= start : i < end) {
                Slot s = slots.get(i);
                ItemStack target = s.getItem();
                if (target.isEmpty() && s.mayPlace(stack)) {
                    int max = s.getMaxStackSize(stack);
                    int n = Math.min(stack.count(), max);
                    s.setByPlayer(stack.withCount(n));
                    stack = stack.withCount(stack.count() - n);
                    changed = true;
                    break;
                }
                i += reverse ? -1 : 1;
            }
        }
        return new Moved(changed, stack);
    }

    /** moveItemStackTo 가 하나라도 옮길 수 있는가(칸은 그대로 둔다 — Paper 의 isCheck). */
    protected boolean hasRoomFor(ItemStack stack, int start, int end) {
        for (int i = start; i < end; i++) {
            Slot s = slots.get(i);
            ItemStack target = s.getItem();
            if (target.isEmpty() ? s.mayPlace(stack)
                    : Stacks.isStackable(stack) && Stacks.isSameItemSameComponents(stack, target) && target.count() < Stacks.maxStack(stack)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ 열기·닫기

    /** 바닐라 clickMenuButton — container_button_click 을 처리했는가(서버가 상태를 바꿨으면 true → broadcastChanges). */
    public boolean clickMenuButton(MenuPlayer player, int id) { return false; }

    /**
     * 이 창에서 하는 일 하나(클릭)를 돌린다. 칸이 이 플레이어의 메뉴 잠금·블록 region 만으로 지켜지는 창은 바로 돌리고, 플러그인이 만든 창은 칸 뒤의 다른 플레이어·
     * 다른 보는 사람과 겹치지 않게 돌린다({@link PluginWindowGate#whole}). 부르는 쪽은 메뉴 잠금을 body 안에서 잡는다.
     * @return 돌렸는가. 거짓이면 아무것도 바뀌지 않았고 다음 틱에 전체 내용을 다시 보낸다
     */
    public boolean runWhole(Runnable body) {
        body.run();
        return true;
    }

    /**
     * 메뉴 잠금(과 블록 region) 안에서 클릭 하나를 돌린다. 메뉴 잠금만으로 지켜지지 않는 칸(엔더 상자)은 그 칸들의 다른 쓰기와 겹치지 않게 돌린다.
     * @return 돌렸는가. 거짓이면 아무것도 바뀌지 않았다 — 부른 쪽이 전체 내용을 다시 보낸다
     */
    public boolean runClick(Runnable body) {
        body.run();
        return true;
    }

    /** 이 창을 닫는 일(닫기 이벤트·removed)을 돌린다. 플러그인이 만든 창은 다른 플러그인 창의 클릭과 겹치지 않게({@link PluginWindowGate#beside}). */
    public void runClosing(Runnable body) { body.run(); }

    public abstract boolean stillValid(MenuPlayer player);

    /**
     * stillValid 가 거짓이라 창을 닫을 때의 까닭. 창이 매인 엔티티(상자 수레·말·상인)가 지워졌으면 Paper 는 UNLOADED
     * (ServerLevel 의 엔티티 제거 훅이 보는 사람을 닫는다), 그 밖(멀어짐·블록 사라짐·거래 끝)은 CANT_USE.
     */
    public org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason invalidCloseReason() { return org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.CANT_USE; }

    protected static org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason reasonForEntity(org.domi.furnace.server.entity.Entity e) {
        return e != null && e.isRemoved() ? org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.UNLOADED : org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.CANT_USE;
    }

    /** 메뉴가 닫힐 때(removed): 커서에 든 것을 인벤토리로 돌려주거나(죽었으면 던진다) 비운다. */
    public void removed(MenuPlayer player) {
        ItemStack held = carried;
        if (!held.isEmpty()) {
            if (!player.isDeadOrDying() && !player.hasDisconnected()) player.placeItemBackInInventory(held);
            else player.drop(held, false);
            setCarried(ItemStack.EMPTY);
        }
    }

    /** clearContainer: 컨테이너 내용을 인벤토리로 돌려주거나(죽었거나 끊겼으면 던진다). */
    protected void clearContainer(MenuPlayer player, Container container) {
        boolean gone = player.isDeadOrDying() || player.hasDisconnected();
        for (int i = 0; i < container.size(); i++) {
            ItemStack s = container.removeNoUpdate(i);
            if (gone) player.drop(s, false);
            else player.placeItemBackInInventory(s);
        }
    }

    /** slotsChanged: 컨테이너가 바뀌었다(제작 격자 등이 재정의). */
    /** 결과 칸이 정해진 뒤 플러그인 PrepareResultEvent(Paper callPrepareResultEvent). */
    protected final void firePrepareResult(MenuPlayer player, Slot result) {
        ItemStack changed = player.prepareResult(this, result.getItem());
        if (changed == null) return;
        result.container.set(result.containerIndex(), changed);   // 칸이 아니라 컨테이너에 바로 — 칸으로 쓰면 slotsChanged 가 다시 돈다
        broadcastChanges();
    }

    public void slotsChanged(Container container) { broadcastChanges(); }

    // ------------------------------------------------------------------ 플러그인이 보는 동기 상태(docs/compat/menu-listeners-and-sync-2026-12-23.md)

    /** 듣는 이에게 마지막으로 알린 값·클라이언트가 안다고 여기는 값과 같은가. */
    public boolean lastMatches(int index, ItemStack stack) { return Stacks.matches(lastSlots.get(index), stack); }

    /** RemoteSlot.matches: 클라이언트가 안다고 여기는 값과 같은가. 해시로만 알던 칸이 맞으면 그 값을 적어 둔다. */
    public boolean remoteMatches(int index, ItemStack stack) {
        var hash = remoteHashes.get(index);
        if (hash == null) return Stacks.matches(remoteSlots.get(index), stack);
        if (!hash.matches(stack)) return false;
        setRemoteSlot(index, stack);
        return true;
    }

    public ItemStack lastSlot(int index) { return lastSlots.get(index); }

    public ItemStack remoteSlot(int index) { return remoteSlots.get(index); }

    /** 다른 창에서 이어받은 값(알리지 않는다). */
    public void setSyncSlot(int index, ItemStack last, ItemStack remote) {
        lastSlots.set(index, last);
        setRemoteSlot(index, remote);
    }

    /** 서버 창에 붙기 전 플러그인 창이 가졌던 상태를 옮긴다. */
    public void adoptSync(int state, ItemStack remoteCarriedStack, int[] remoteData, boolean suppressed) {
        stateId = state;
        setRemoteCarried(remoteCarriedStack);
        for (int i = 0; i < remoteData.length && i < remoteDataSlots.length; i++) remoteDataSlots[i] = remoteData[i];
        suppressRemoteUpdates = suppressed;
    }

    /** transferState: 다른 메뉴가 닫히며 같은 컨테이너·번호를 가진 칸의 동기 상태를 이어받는다. */
    public void transferState(AbstractContainerMenu other) {
        record Key(Container c, int idx) { }
        java.util.Map<Key, Integer> index = new java.util.HashMap<>();
        for (int i = 0; i < other.slots.size(); i++) {
            Slot s = other.slots.get(i);
            index.put(new Key(s.container, s.containerIndex()), i);
        }
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            Integer j = index.get(new Key(s.container, s.containerIndex()));
            if (j != null) {
                lastSlots.set(i, other.lastSlots.get(j));
                remoteSlots.set(i, other.remoteSlots.get(j));
                remoteHashes.set(i, other.remoteHashes.get(j));
            }
        }
    }

    /** 컨테이너 안의 번호로 이 메뉴의 칸 번호를 찾는다(없으면 -1). */
    public int findSlot(Container container, int containerIndex) {
        for (int i = 0; i < slots.size(); i++) {
            Slot s = slots.get(i);
            if (s.container == container && s.containerIndex() == containerIndex) return i;
        }
        return -1;
    }

    @Override
    public String toString() { return getClass().getSimpleName() + "#" + containerId + Arrays.toString(new int[]{slots.size()}); }
}
