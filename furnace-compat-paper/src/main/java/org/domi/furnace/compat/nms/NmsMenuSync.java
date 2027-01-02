package org.domi.furnace.compat.nms;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.inventory.ContainerSynchronizer;
import net.minecraft.world.item.ItemStack;
import org.domi.furnace.api.internal.port.PluginMenuPort;

/**
 * 창의 듣는 이·보내는 이(docs/compat/menu-listeners-and-sync-2026-12-23.md). 서버 창이 있으면 값의 주인은 서버 창이고 여기서는 플러그인 객체를 서버 값으로
 * 이어 줄 뿐이다. 아직 서버 창이 없는 플러그인 창은 이 객체가 Paper 의 {@code lastSlots}·{@code remoteSlots}·듣는 이 목록이다.
 */
public final class NmsMenuSync {

    private final List<ItemStack> lastSlots = new ArrayList<>();
    private final List<ItemStack> remoteSlots = new ArrayList<>();
    private final List<Integer> remoteData = new ArrayList<>();
    private ItemStack remoteCarried = ItemStack.EMPTY;
    private final List<ContainerListener> listeners = new ArrayList<>();
    private ContainerSynchronizer synchronizer;

    private static Object inner(AbstractContainerMenu menu, String what, Object a, Object b) {
        return NmsPluginMenus.port().menuInner(menu.furnacePortPlayer(), menu.furnacePortContainerId(), what, a, b);
    }

    /** 바닐라 {@code RemoteSlot#receive}: 클라이언트가 해시로 알려 준 값을 서버 창의 기억에 적는다. slot 이 -1 이면 커서. */
    public static void receiveRemote(AbstractContainerMenu menu, int slot, net.minecraft.network.HashedStack stack) {
        inner(menu, "receiveRemote", NmsHashedStacks.toFurnace(stack, "stack"), slot);
    }

    private static boolean server(AbstractContainerMenu menu) { return menu.furnacePortPlayer() != null; }

    private static ItemStack nms(org.domi.furnace.api.item.ItemStack s) {
        return s == null || s.isEmpty() ? ItemStack.EMPTY : ItemStack.fromFurnace(s, s.amount());
    }

    private void grow(AbstractContainerMenu menu) {
        while (lastSlots.size() < menu.slots.size()) {
            lastSlots.add(ItemStack.EMPTY);
            remoteSlots.add(ItemStack.EMPTY);
        }
        while (remoteData.size() < menu.furnaceDataSlots().size()) remoteData.add(0);
    }

    // ------------------------------------------------------------------ 듣는 이·보내는 이

    /** 서버 창에 넘기는 듣는 이. equals 는 플러그인 객체의 것(Paper 의 {@code List.contains}·{@code remove}). */
    private record Hook(AbstractContainerMenu menu, ContainerListener listener) implements PluginMenuPort.ListenerHook {
        @Override
        public void slotChanged(int slot, org.domi.furnace.api.item.ItemStack before, org.domi.furnace.api.item.ItemStack after) {
            listener.slotChanged(menu, slot, nms(before), nms(after));
        }

        @Override
        public void dataChanged(int id, int value) { listener.dataChanged(menu, id, value); }

        @Override
        public boolean equals(Object o) { return o instanceof Hook h && listener.equals(h.listener); }

        @Override
        public int hashCode() { return listener.hashCode(); }
    }

    private record SyncBridge(AbstractContainerMenu menu, ContainerSynchronizer sync) implements PluginMenuPort.SyncHook {
        @Override
        public void initial(org.domi.furnace.api.item.ItemStack[] items, org.domi.furnace.api.item.ItemStack carried, int[] data) {
            NonNullList<ItemStack> list = NonNullList.create();
            for (var s : items) list.add(nms(s));
            sync.sendInitialData(menu, list, nms(carried), data);
        }

        @Override
        public void slot(int slot, org.domi.furnace.api.item.ItemStack stack) { sync.sendSlotChange(menu, slot, nms(stack)); }

        @Override
        public void carried(org.domi.furnace.api.item.ItemStack stack) { sync.sendCarriedChange(menu, nms(stack)); }

        @Override
        public void data(int id, int value) { sync.sendDataChange(menu, id, value); }
    }

    public void addListener(AbstractContainerMenu menu, ContainerListener listener) {
        java.util.Objects.requireNonNull(listener, "listener");
        if (server(menu)) {
            inner(menu, "addListener", new Hook(menu, listener), null);
        } else if (!listeners.contains(listener)) {
            listeners.add(listener);
            menu.broadcastChanges();
        }
    }

    public void removeListener(AbstractContainerMenu menu, ContainerListener listener) {
        if (server(menu)) inner(menu, "removeListener", new Hook(menu, listener), null);
        else listeners.remove(listener);
    }

    public void setSynchronizer(AbstractContainerMenu menu, ContainerSynchronizer sync) {
        if (server(menu)) {
            inner(menu, "setSynchronizer", sync == null ? null : new SyncBridge(menu, sync), null);
        } else {
            synchronizer = sync;
            sendAllData(menu);
        }
    }

    /** 서버 창에 붙었다: 가진 상태를 옮기고 듣는 이·보내는 이를 서버 창에 단다. */
    public void adopt(AbstractContainerMenu menu, int stateId, boolean suppressed) {
        grow(menu);
        int[] data = new int[remoteData.size()];
        for (int i = 0; i < data.length; i++) data[i] = remoteData.get(i);
        inner(menu, "adoptSync", new Object[] {stateId, remoteCarried.furnaceValue(), data, suppressed}, null);
        for (int i = 0; i < lastSlots.size(); i++) {
            inner(menu, "setSyncState", new org.domi.furnace.api.item.ItemStack[] {lastSlots.get(i).furnaceValue(), remoteSlots.get(i).furnaceValue()}, i);
        }
        for (ContainerListener l : List.copyOf(listeners)) inner(menu, "addListener", new Hook(menu, l), null);
        listeners.clear();
        if (synchronizer != null) inner(menu, "setSynchronizer", new SyncBridge(menu, synchronizer), null);
        synchronizer = null;
    }

    // ------------------------------------------------------------------ 알리기·보내기

    public void triggerSlot(AbstractContainerMenu menu, int slot, ItemStack stack, java.util.function.Supplier<ItemStack> copy) {
        if (server(menu)) {
            if (!(boolean) inner(menu, "lastMatches", stack.furnaceValue(), slot)) inner(menu, "triggerSlot", copy.get().furnaceValue(), slot);
            return;
        }
        grow(menu);
        ItemStack last = lastSlots.get(slot);
        if (!ItemStack.matches(last, stack)) {
            ItemStack now = copy.get();
            lastSlots.set(slot, now);
            for (ContainerListener l : listeners) l.slotChanged(menu, slot, last, now);
        }
    }

    public void syncSlot(AbstractContainerMenu menu, int slot, ItemStack stack, java.util.function.Supplier<ItemStack> copy, boolean suppressed) {
        if (server(menu)) {
            if (!(boolean) inner(menu, "remoteMatches", stack.furnaceValue(), slot)) inner(menu, "syncSlot", copy.get().furnaceValue(), slot);
            return;
        }
        if (suppressed) return;
        grow(menu);
        if (!ItemStack.matches(remoteSlots.get(slot), stack)) {
            ItemStack now = copy.get();
            remoteSlots.set(slot, now);
            if (synchronizer != null) synchronizer.sendSlotChange(menu, slot, now);
        }
    }

    public void dataListeners(AbstractContainerMenu menu, int id, int value) {
        if (server(menu)) inner(menu, "dataListeners", id, value);
        else for (ContainerListener l : listeners) l.dataChanged(menu, id, value);
    }

    public void syncData(AbstractContainerMenu menu, int id, int value, boolean suppressed) {
        if (server(menu)) {
            inner(menu, "syncData", id, value);
            return;
        }
        if (suppressed) return;
        grow(menu);
        if (remoteData.get(id) != value) {
            remoteData.set(id, value);
            if (synchronizer != null) synchronizer.sendDataChange(menu, id, value);
        }
    }

    public void syncCarried(AbstractContainerMenu menu, boolean suppressed) {
        if (server(menu)) {
            inner(menu, "syncCarried", null, null);
            return;
        }
        if (suppressed) return;
        ItemStack carried = menu.getCarried();
        if (!ItemStack.matches(carried, remoteCarried)) {
            remoteCarried = carried.copy();
            if (synchronizer != null) synchronizer.sendCarriedChange(menu, remoteCarried);
        }
    }

    /** Paper sendAllDataToRemote(서버 창이 없는 플러그인 창). */
    public void sendAllData(AbstractContainerMenu menu) {
        grow(menu);
        NonNullList<ItemStack> items = NonNullList.create();
        for (int i = 0; i < menu.slots.size(); i++) {
            ItemStack now = menu.slots.get(i).getItem().copy();
            remoteSlots.set(i, now);
            items.add(now);
        }
        remoteCarried = menu.getCarried().copy();
        int[] data = new int[menu.furnaceDataSlots().size()];
        for (int i = 0; i < data.length; i++) {
            data[i] = menu.furnaceDataSlots().get(i).get();
            remoteData.set(i, data[i]);
        }
        if (synchronizer != null) synchronizer.sendInitialData(menu, items, remoteCarried, data);
    }

    // ------------------------------------------------------------------ transferState

    /** Paper transferState: {@code from} 의 칸 가운데 컨테이너·번호가 같은 것의 마지막 값을 {@code to} 가 이어받는다. */
    public static void transfer(AbstractContainerMenu to, AbstractContainerMenu from) {
        if (server(to) && server(from)) {
            if (to.furnacePortPlayer() != from.furnacePortPlayer()) {
                throw new UnsupportedNmsCall("AbstractContainerMenu#transferState", "the two windows belong to different players");
            }
            inner(to, "transfer", null, from.furnacePortContainerId());
            return;
        }
        for (int i = 0; i < to.slots.size(); i++) {
            var slot = to.slots.get(i);
            for (int j = 0; j < from.slots.size(); j++) {
                var other = from.slots.get(j);
                if (other.container != slot.container || other.getContainerSlot() != slot.getContainerSlot()) continue;
                ItemStack[] pair;
                if (server(from)) {
                    var got = (org.domi.furnace.api.item.ItemStack[]) inner(from, "syncState", null, j);
                    pair = new ItemStack[] {nms(got[0]), nms(got[1])};
                } else {
                    NmsMenuSync s = from.furnaceSync();
                    s.grow(from);
                    pair = new ItemStack[] {s.lastSlots.get(j), s.remoteSlots.get(j)};
                }
                if (server(to)) {
                    inner(to, "setSyncState", new org.domi.furnace.api.item.ItemStack[] {pair[0].furnaceValue(), pair[1].furnaceValue()}, i);
                } else {
                    NmsMenuSync s = to.furnaceSync();
                    s.grow(to);
                    s.lastSlots.set(i, pair[0]);
                    s.remoteSlots.set(i, pair[1]);
                }
            }
        }
    }
}
