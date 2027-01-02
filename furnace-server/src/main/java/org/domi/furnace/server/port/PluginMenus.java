// 플러그인 창 다리의 서버 구현(docs/roadmap/plugin-menus-2026-12-19.md) — 손 다리 클래스(어댑터 경계 허용 목록에 이름으로).
package org.domi.furnace.server.port;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.internal.port.PluginMenuPort;
import org.domi.furnace.api.internal.port.PluginMenuPort.ListenerHook;
import org.domi.furnace.api.internal.port.PluginMenuPort.SyncHook;
import org.domi.furnace.api.internal.port.PortRefused;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.World;
import org.domi.furnace.server.menu.AbstractContainerMenu;
import org.domi.furnace.server.menu.AnvilMenu;
import org.domi.furnace.server.menu.ItemCombinerMenu;
import org.domi.furnace.server.menu.MenuListener;
import org.domi.furnace.server.menu.MenuPlayer;
import org.domi.furnace.server.menu.MenuSynchronizer;
import org.domi.furnace.server.plugin.ApiConvert;
import org.domi.furnace.server.plugin.PlayerHandle;

/**
 * {@link PluginMenuPort} 서버 구현. 짝(플러그인 모루)은 음수 열쇠로 등록부에 약한 참조로 둔다(호환 객체가 서버 창을 강하게 쥔다 — 플러그인이 버리면 같이 사라진다).
 * 창 찾기·스레드 규칙은 이식 줄과 같은 {@link PortGuards#onMenu}.
 */
public final class PluginMenus implements PluginMenuPort {

    /** 모루 블록 이름(서버가 연 모루의 블록 확인과 같다). */
    static final Set<String> ANVILS = Set.of("minecraft:anvil", "minecraft:chipped_anvil", "minecraft:damaged_anvil");

    private static final ConcurrentHashMap<Integer, WeakReference<AbstractContainerMenu>> BY_KEY = new ConcurrentHashMap<>();
    /** -1 은 "지금 열린 창" 이라 열쇠는 -2 부터 내려간다. */
    private static final AtomicInteger NEXT_KEY = new AtomicInteger(-1);

    public PluginMenus() {}

    /** 그 플레이어의 짝(열쇠가 음수일 때). 없거나 남의 것이면 null. */
    public static AbstractContainerMenu byKey(org.domi.furnace.server.entity.Player p, int key) {
        var ref = BY_KEY.get(key);
        var m = ref == null ? null : ref.get();
        return m != null && ownerOf(m) == p ? m : null;
    }

    private static org.domi.furnace.server.entity.Player ownerOf(AbstractContainerMenu m) {
        if (m instanceof HookedAnvilMenu h) return h.owner;
        if (m instanceof PluginDrivenMenu d) return d.owner;
        return null;
    }

    private static void sweep() {
        BY_KEY.values().removeIf(r -> r.get() == null);
    }

    private static org.domi.furnace.server.entity.Player serverPlayer(Player handle, String what) {
        if (!(handle instanceof PlayerHandle ph)) throw new PortRefused(what, "not a player of this Furnace server: " + handle);
        var p = ph.handle();
        if (p.isDetached() || p.inventoryHost() == null || p.inventoryHost().menuPlayer() == null) {
            throw new PortRefused(what, "the player is not connected: " + p.name());
        }
        return p;
    }

    @Override
    public Paired newAnvil(Player player, int containerId, World world, int[] pos, Hooks hooks) {
        String what = "AnvilMenu#<init>";
        var p = serverPlayer(player, what);
        var host = p.inventoryHost();
        var ph = (PlayerHandle) player;
        org.domi.furnace.server.world.World sw = world == null ? null : PortKinds.serverWorld(world, what);
        var playerWorld = ph.serverWorldNow();
        boolean sameWorld = sw != null && sw == playerWorld;
        int[] at = pos == null ? null : pos.clone();
        // 블록 접근: 플레이어 월드의 칸이면 서버가 연 모루와 같은 몸통. 매이지 않은 창의 모루 깎기는 그 칸 region 에 넘기고 기다리지 않는다(검토 3)
        org.domi.furnace.server.menu.BlockAccess blocks = at != null && sameWorld ? host.blockMenuAccess(at[0], at[1], at[2], ANVILS, false) : null;
        var access = new PluginBlockAccess(blocks, sameWorld ? sw : null, at);
        int key = NEXT_KEY.decrementAndGet();
        if ((key & 63) == 0) sweep();
        HookedAnvilMenu m;
        try (var held = p.menuLock().hold()) {
            m = new HookedAnvilMenu(p, key, containerId, p.inventoryMenu().inventoryContainer(), host.menuPlayer(), at, sameWorld, access, java.util.Objects.requireNonNull(hooks, "hooks"));
            m.titleKey = "container.repair";
        }
        BY_KEY.put(key, new WeakReference<>(m));
        return new Paired(key, m);
    }

    @Override
    public Paired newDriven(Player player, int containerId, String menuType, int[] slotContainers, int[] slotIndexes, int[] containerSizes, DrivenHooks hooks) {
        String what = "AbstractContainerMenu#<init>";
        var p = serverPlayer(player, what);
        if (slotContainers.length != slotIndexes.length) throw new IllegalArgumentException("slot tables differ in length");
        for (int i = 0; i < slotContainers.length; i++) {
            int c = slotContainers[i];
            if (c < 0 || c >= containerSizes.length) throw new IllegalArgumentException("slot " + i + " has no container " + c);
        }
        int key = NEXT_KEY.decrementAndGet();
        if ((key & 63) == 0) sweep();
        PluginDrivenMenu m;
        try (var held = p.menuLock().hold()) {
            m = new PluginDrivenMenu(p, key, containerId, menuType, slotContainers.clone(), slotIndexes.clone(), containerSizes.clone(),
                    java.util.Objects.requireNonNull(hooks, "hooks"));
        }
        BY_KEY.put(key, new WeakReference<>(m));
        return new Paired(key, m);
    }

    @Override
    public int stateId(Player owner, int id) { return on(owner, id, "AbstractContainerMenu#getStateId", AbstractContainerMenu::getStateId); }

    /** 플러그인 모루의 블록 접근: 매인 창(문맥 있음)은 서버 모루 몸통, 매이지 않은 창의 모루 깎기는 그 칸 region 에 넘긴다. */
    private record PluginBlockAccess(org.domi.furnace.server.menu.BlockAccess blocks, org.domi.furnace.server.world.World world, int[] at)
            implements org.domi.furnace.server.menu.BlockAccess {
        @Override public boolean stillBlock() { return blocks == null || blocks.stillBlock(); }

        @Override public long gameTime() { return blocks == null ? 0L : blocks.gameTime(); }

        @Override public void playSound(String sound) { if (blocks != null) blocks.playSound(sound); }

        @Override public void levelEvent(int type) { if (blocks != null) blocks.levelEvent(type); }

        @Override public int nextInt(int bound) { return blocks == null ? 0 : blocks.nextInt(bound); }

        @Override public float nextFloat() { return blocks == null ? 0.5F : blocks.nextFloat(); }

        @Override
        public void anvilUsed(boolean infiniteMaterials) {
            if (blocks == null) return;   // 자리 없는 접근(NULL)·다른 월드: Paper NULL.execute 처럼 아무것도 안 한다
            if (org.domi.furnace.server.world.MenuBlockContext.current() != null) {
                blocks.anvilUsed(infiniteMaterials);
                return;
            }
            world.runAt(at[0], at[2], region -> org.domi.furnace.server.world.MenuBlockContext.runIn(region, () -> blocks.anvilUsed(infiniteMaterials)));
        }
    }

    @Override
    public Object menuInner(Player owner, int id, String what, Object a, Object b) {
        return on(owner, id, what, m -> {
            if (MenuSyncOps.WHAT.contains(what)) return MenuSyncOps.run(owner, m, what, a, b);
            if (m instanceof org.domi.furnace.server.menu.LoomMenu loom) {
                switch (what) {
                    case "loomPatterns": return java.util.List.copyOf(loom.selectablePatterns());
                    case "loomPatternsFor": return java.util.List.copyOf(loom.getSelectablePatterns(ApiConvert.item((ItemStack) a)));
                    case "loomResult": loom.setupResultSlot((String) a); return null;
                    case "updateListener": loom.setUpdateListener((Runnable) a); return null;
                    default: break;
                }
            } else if (m instanceof org.domi.furnace.server.menu.StonecutterMenu cutter) {
                switch (what) {
                    case "updateListener": cutter.setUpdateListener((Runnable) a); return null;
                    case "recipeIds": return cutter.recipeIds();
                    default: break;
                }
            } else if (m instanceof org.domi.furnace.server.menu.MerchantMenu merchant && what.equals("payment")) {
                @SuppressWarnings("unchecked") var cost = (java.util.function.Predicate<ItemStack>) a;
                merchant.moveFromInventoryToPaymentSlot((Integer) b, s -> cost.test(PortKinds.itemOut(s)));
                return null;
            } else if (m instanceof org.domi.furnace.server.menu.EnchantmentMenu table && what.equals("enchantments")) {
                int[] at = (int[]) b;
                java.util.List<Object[]> out = new java.util.ArrayList<>();
                for (var e : table.getEnchantmentList(ApiConvert.item((ItemStack) a), at[0], at[1])) out.add(new Object[] {e.id(), e.level()});
                return out;
            }
            throw new PortRefused(what, "this window has no " + what + ": " + m);
        });
    }

    // ------------------------------------------------------------------ 창 찾기

    private static <T> T on(Player owner, int id, String what, Function<AbstractContainerMenu, T> task) {
        return PortGuards.onMenu(owner, id, what, task);
    }

    private static HookedAnvilMenu hooked(AbstractContainerMenu m) { return m instanceof HookedAnvilMenu h ? h : null; }

    private static ItemCombinerMenu combiner(AbstractContainerMenu m, String what) {
        if (m instanceof ItemCombinerMenu c) return c;
        throw new PortRefused(what, "the window is not an item combiner (anvil/smithing) window: " + m);
    }

    private static AnvilMenu anvil(AbstractContainerMenu m, String what) {
        if (m instanceof AnvilMenu a) return a;
        throw new PortRefused(what, "the window is not an anvil: " + m);
    }

    /** who(플러그인이 넘긴 플레이어)의 MenuPlayer — 창 주인이 아니면 그 플레이어 잠금을 이 줄 동안 쥔다(이식 줄 플레이어 인자와 같은 규칙). */
    private static MenuPlayer who(Player who, String what) {
        return PortGuards.menuPlayerArg(serverPlayer(java.util.Objects.requireNonNull(who, "player"), what), what);
    }

    private static <T> T withWho(Player owner, int id, String what, java.util.function.BiFunction<AbstractContainerMenu, MenuPlayer, T> task, Player whoHandle) {
        return on(owner, id, what, m -> {
            try (var scope = PortGuards.argScope()) {
                return task.apply(m, who(whoHandle, what));
            }
        });
    }

    // ------------------------------------------------------------------ 서버 몸통(super)

    @Override
    public void superCreateResult(Player owner, int id) {
        on(owner, id, "ItemCombinerMenu#createResult", m -> {
            var h = hooked(m);
            if (h != null) h.superCreateResult();
            else combiner(m, "ItemCombinerMenu#createResult").createResult();
            return null;
        });
    }

    @Override
    public void superSlotsChanged(Player owner, int id, int container) {
        on(owner, id, "AbstractContainerMenu#slotsChanged", m -> {
            var h = hooked(m);
            if (h == null) throw new PortRefused("AbstractContainerMenu#slotsChanged", "only a plugin-made window takes a container number");
            var c = h.container(container);
            if (c == null) throw new PortRefused("AbstractContainerMenu#slotsChanged", "not a container of this window");
            h.superSlotsChanged(c);
            return null;
        });
    }

    @Override
    public void superRemoved(Player owner, int id, Player who) {
        withWho(owner, id, "AbstractContainerMenu#removed", (m, mp) -> {
            var h = hooked(m);
            if (h != null) h.superRemoved(mp);
            else m.removed(mp);
            return null;
        }, who);
    }

    @Override
    public void superClearContainer(Player owner, int id, Player who, int container) {
        withWho(owner, id, "AbstractContainerMenu#clearContainer", (m, mp) -> {
            var h = hooked(m);
            var c = h == null ? null : h.container(container);
            if (c == null) throw new PortRefused("AbstractContainerMenu#clearContainer", "only the input or result container of a plugin-made window");
            h.superClearContainer(mp, c);
            return null;
        }, who);
    }

    @Override
    public boolean superStillValid(Player owner, int id, Player who) {
        return withWho(owner, id, "AbstractContainerMenu#stillValid", (m, mp) -> {
            var h = hooked(m);
            return h != null ? h.superStillValid(mp) : m.stillValid(mp);
        }, who);
    }

    @Override
    public boolean superMayPickup(Player owner, int id, Player who, boolean hasStack) {
        return withWho(owner, id, "ItemCombinerMenu#mayPickup", (m, mp) -> {
            var h = hooked(m);
            return h != null ? h.superMayPickup(mp, hasStack) : anvil(m, "AnvilMenu#mayPickup").mayPickup(mp, hasStack);
        }, who);
    }

    @Override
    public void superOnTake(Player owner, int id, Player who, ItemStack stack) {
        withWho(owner, id, "ItemCombinerMenu#onTake", (m, mp) -> {
            var s = PortKinds.item(stack, "ItemCombinerMenu#onTake");
            var h = hooked(m);
            if (h != null) h.superOnTake(mp, s);
            else anvil(m, "AnvilMenu#onTake").onTake(mp, s);
            return null;
        }, who);
    }

    @Override
    public ItemStack superQuickMoveStack(Player owner, int id, Player who, int slot) {
        return withWho(owner, id, "AbstractContainerMenu#quickMoveStack", (m, mp) -> {
            if (slot < 0 || slot >= m.slots.size()) throw new IndexOutOfBoundsException("Index " + slot + " out of bounds for length " + m.slots.size());
            var h = hooked(m);
            return PortKinds.itemOut(h != null ? h.superQuickMoveStack(mp, slot) : m.quickMoveStack(mp, slot));
        }, who);
    }

    @Override
    public boolean superSetItemName(Player owner, int id, String name) {
        return on(owner, id, "AnvilMenu#setItemName", m -> {
            var h = hooked(m);
            return h != null ? h.superSetItemName(name) : anvil(m, "AnvilMenu#setItemName").setItemName(name);
        });
    }

    @Override
    public void superClicked(Player owner, int id, int slot, int button, String clickType, Player who) {
        var type = org.domi.furnace.server.menu.ClickType.valueOf(clickType);
        withWho(owner, id, "AbstractContainerMenu#clicked", (m, mp) -> {
            var h = hooked(m);
            if (h != null) h.superClicked(slot, button, type, mp);
            else m.clicked(slot, button, type, mp);
            return null;
        }, who);
    }

    @Override
    public boolean superIsValidBlock(Player owner, int id, int stateId) {
        return on(owner, id, "AnvilMenu#isValidBlock", m -> {
            anvil(m, "AnvilMenu#isValidBlock");
            String name = null;
            if (stateId >= 0) {
                var ph = (PlayerHandle) owner;
                var w = ph.serverWorldNow();
                name = w == null ? null : w.blockRegistry().nameOf(stateId);
            }
            var h = hooked(m);
            if (h != null) return h.superIsValidBlock(stateId, name);
            return name != null && ANVILS.contains(name);
        });
    }

    @Override
    public void superBroadcastChanges(Player owner, int id) {
        on(owner, id, "AbstractContainerMenu#broadcastChanges", m -> {
            var h = hooked(m);
            if (h != null) h.superBroadcastChanges();
            else m.broadcastChanges();
            return null;
        });
    }

    @Override
    public boolean superCanTakeItemForPickAll(Player owner, int id, ItemStack stack, int slot) {
        return on(owner, id, "AbstractContainerMenu#canTakeItemForPickAll", m -> {
            var s = PortKinds.item(stack, "AbstractContainerMenu#canTakeItemForPickAll");
            var sl = PortKinds.slot(m, slot, "AbstractContainerMenu#canTakeItemForPickAll");
            var h = hooked(m);
            return h != null ? h.superCanTakeItemForPickAll(s, sl) : m.canTakeItemForPickAll(s, sl);
        });
    }

    @Override
    public boolean superCanDragTo(Player owner, int id, int slot) {
        return on(owner, id, "AbstractContainerMenu#canDragTo", m -> {
            var sl = PortKinds.slot(m, slot, "AbstractContainerMenu#canDragTo");
            var h = hooked(m);
            return h != null ? h.superCanDragTo(sl) : m.canDragTo(sl);
        });
    }

    // ------------------------------------------------------------------ 필드

    @Override
    public int anvilInt(Player owner, int id, int field) {
        return on(owner, id, "AnvilMenu field", m -> {
            var a = anvil(m, "AnvilMenu field");
            return switch (field) {
                case ANVIL_COST -> a.cost();
                case ANVIL_REPAIR_ITEM_COUNT_COST -> a.repairItemCountCost();
                case ANVIL_MAXIMUM_REPAIR_COST -> a.maximumRepairCost();
                case ANVIL_BYPASS_LEVEL_RESTRICTION -> a.bypassEnchantmentLevelRestriction ? 1 : 0;
                default -> throw new IllegalArgumentException("anvil field " + field);
            };
        });
    }

    @Override
    public void setAnvilInt(Player owner, int id, int field, int value) {
        on(owner, id, "AnvilMenu field", m -> {
            var a = anvil(m, "AnvilMenu field");
            switch (field) {
                case ANVIL_COST -> a.setCost(value);
                case ANVIL_REPAIR_ITEM_COUNT_COST -> a.setRepairItemCountCost(value);
                case ANVIL_MAXIMUM_REPAIR_COST -> a.setMaximumRepairCost(value);
                case ANVIL_BYPASS_LEVEL_RESTRICTION -> a.bypassEnchantmentLevelRestriction = value != 0;
                default -> throw new IllegalArgumentException("anvil field " + field);
            }
            return null;
        });
    }

    @Override
    public String anvilItemName(Player owner, int id) { return on(owner, id, "AnvilMenu#itemName", m -> anvil(m, "AnvilMenu#itemName").itemName()); }

    @Override
    public void setAnvilItemName(Player owner, int id, String name) {
        on(owner, id, "AnvilMenu#itemName", m -> {
            anvil(m, "AnvilMenu#itemName").setItemNameField(name);
            return null;
        });
    }

    @Override
    public boolean checkReachable(Player owner, int id) { return on(owner, id, "AbstractContainerMenu#checkReachable", m -> m.checkReachable); }

    @Override
    public void setCheckReachable(Player owner, int id, boolean value) {
        on(owner, id, "AbstractContainerMenu#checkReachable", m -> {
            m.checkReachable = value;
            return null;
        });
    }

    // ------------------------------------------------------------------ 붙이기

    @Override
    public void attach(Player owner, int id) {
        on(owner, id, "ServerPlayer#containerMenu", m -> {
            var p = ((PlayerHandle) owner).handle();
            var h = hooked(m);
            if (h != null) h.decideBinding();   // 블록 매임은 처음 붙일 때 한 번(검토 3)
            p.setContainerMenu(m);
            return null;
        });
    }

    @Override
    public void attachInventoryMenu(Player owner) {
        var p = serverPlayer(owner, "ServerPlayer#containerMenu");
        try (var held = p.menuLock().hold()) {
            p.setContainerMenu(p.inventoryMenu());
        }
    }

    @Override
    public void initMenu(Player owner, int id) {
        on(owner, id, "ServerPlayer#initMenu", m -> {
            ((PlayerHandle) owner).handle().inventoryHost().initMenu(m);
            return null;
        });
    }

    @Override
    public int keyOf(Object token) { return token instanceof HookedAnvilMenu h ? h.key : token instanceof PluginDrivenMenu d ? d.key : 0; }

    /** 서버 창의 듣는 이·보내는 이·동기 상태를 플러그인 쪽에 여는 일(docs/compat/menu-listeners-and-sync-2026-12-23.md). menuInner 가 창 잠금 안에서 부른다. */
    private static final class MenuSyncOps {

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

        /** {@code {item, count, added[{component, hash}], removed[이름]}} → 서버 해시 아이템. */
        private static org.domi.furnace.server.item.HashedStack hashed(java.util.Optional<?> value, String what) {
            if (value.isEmpty()) return org.domi.furnace.server.item.HashedStack.EMPTY;
            var s = (org.domi.furnace.api.packet.PacketStruct) value.get();
            Integer item = org.domi.furnace.server.item.ItemContext.id("minecraft:item", (String) s.get("item"));
            if (item == null) throw new PortRefused(what, "unknown item " + s.get("item"));
            java.util.Map<String, Integer> added = new java.util.HashMap<>();
            for (Object e : (List<?>) s.get("added")) {
                var p = (org.domi.furnace.api.packet.PacketStruct) e;
                added.put((String) p.get("component"), ((Number) p.get("hash")).intValue());
            }
            java.util.Set<String> removed = new java.util.HashSet<>();
            for (Object e : (Iterable<?>) s.get("removed")) removed.add((String) e);
            return new org.domi.furnace.server.item.HashedStack(item, ((Number) s.get("count")).intValue(), added, removed);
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
                case "receiveRemote" -> {
                    org.domi.furnace.server.item.HashedStack hashed = hashed((java.util.Optional<?>) a, what);
                    if ((Integer) b < 0) m.receiveRemoteCarried(hashed);
                    else m.receiveRemoteSlot((Integer) b, hashed);
                }
                case "locked" -> ((Runnable) a).run();
                default -> throw new PortRefused(what, "unknown menu operation");
            }
            return null;
        }
    }
}
