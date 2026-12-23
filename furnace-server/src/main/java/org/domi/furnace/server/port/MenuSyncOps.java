// 서버 창의 듣는 이·보내는 이·동기 상태를 플러그인 쪽에 여는 일(docs/compat/menu-listeners-and-sync-2026-12-23.md). PluginMenus.menuInner 가 창 잠금 안에서 부른다.
package org.domi.furnace.server.port;

import java.util.List;
import java.util.Set;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.internal.port.PluginMenuPort.ListenerHook;
import org.domi.furnace.api.internal.port.PluginMenuPort.SyncHook;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.menu.MenuListener;
import org.domi.furnace.server.menu.MenuSynchronizer;

final class MenuSyncOps {

    static final Set<String> WHAT = Set.of("addListener", "removeListener", "setSynchronizer", "lastMatches", "remoteMatches", "triggerSlot", "syncSlot",
            "syncData", "dataListeners", "syncCarried", "syncState", "setSyncState", "adoptSync", "setStateId", "transfer", "locked");

    private MenuSyncOps() {}

    private record Listener(ListenerHook hook) implements MenuListener {
        @Override
        public void slotChanged(AbstractContainerMenu menu, int slot, org.domi.furnace.server.entity.ItemStack stack) {
            slotChanged(menu, slot, stack, stack);
        }

        @Override
        public void slotChanged(AbstractContainerMenu menu, int slot, org.domi.furnace.server.entity.ItemStack before, org.domi.furnace.server.entity.ItemStack stack) {
            hook.slotChanged(slot, PortKinds.itemOut(before), PortKinds.itemOut(stack));
        }

        @Override
        public void dataChanged(AbstractContainerMenu menu, int id, int value) { hook.dataChanged(id, value); }
    }

    private record Sync(SyncHook hook) implements MenuSynchronizer {
        @Override
        public void sendInitialData(AbstractContainerMenu menu, List<org.domi.furnace.server.entity.ItemStack> items,
                                    org.domi.furnace.server.entity.ItemStack carried, int[] data) {
            ItemStack[] out = new ItemStack[items.size()];
            for (int i = 0; i < out.length; i++) out[i] = PortKinds.itemOut(items.get(i));
            hook.initial(out, PortKinds.itemOut(carried), data.clone());
        }

        @Override
        public void sendSlotChange(AbstractContainerMenu menu, int slot, org.domi.furnace.server.entity.ItemStack stack) { hook.slot(slot, PortKinds.itemOut(stack)); }

        @Override
        public void sendCarriedChange(AbstractContainerMenu menu, org.domi.furnace.server.entity.ItemStack stack) { hook.carried(PortKinds.itemOut(stack)); }

        @Override
        public void sendDataChange(AbstractContainerMenu menu, int id, int value) { hook.data(id, value); }
    }

    private static org.domi.furnace.server.entity.ItemStack in(Object stack, String what) { return PortKinds.item((ItemStack) stack, what); }

    static Object run(Player owner, AbstractContainerMenu m, String what, Object a, Object b) {
        switch (what) {
            case "addListener" -> m.addSlotListener(new Listener((ListenerHook) a));
            case "removeListener" -> m.removeSlotListener(new Listener((ListenerHook) a));
            case "setSynchronizer" -> m.setSynchronizer(a == null ? null : new Sync((SyncHook) a));
            case "lastMatches" -> { return m.lastMatches((Integer) b, in(a, what)); }
            case "remoteMatches" -> { return m.remoteMatches((Integer) b, in(a, what)); }
            case "triggerSlot" -> m.triggerSlotListeners((Integer) b, in(a, what));
            case "syncSlot" -> m.synchronizeSlotToRemote((Integer) b, in(a, what));
            case "syncData" -> m.synchronizeDataSlotToRemote((Integer) a, (Integer) b);
            case "dataListeners" -> m.updateDataSlotListeners((Integer) a, (Integer) b);
            case "syncCarried" -> m.synchronizeCarriedToRemote();
            case "syncState" -> {
                int i = (Integer) b;
                return new ItemStack[] {PortKinds.itemOut(m.lastSlot(i)), PortKinds.itemOut(m.remoteSlot(i))};
            }
            case "setSyncState" -> {
                ItemStack[] pair = (ItemStack[]) a;
                m.setSyncSlot((Integer) b, in(pair[0], what), in(pair[1], what));
            }
            case "adoptSync" -> {
                Object[] state = (Object[]) a;
                m.adoptSync((Integer) state[0], in(state[1], what), (int[]) state[2], (Boolean) state[3]);
            }
            case "setStateId" -> m.setStateId((Integer) a);
            case "transfer" -> PortGuards.onMenu(owner, (Integer) b, what, other -> {
                m.transferState(other);
                return null;
            });
            case "locked" -> ((Runnable) a).run();
            default -> throw new PortRefused(what, "unknown menu operation");
        }
        return null;
    }
}
