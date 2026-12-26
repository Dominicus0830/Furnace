package org.domi.furnace.compat.nms;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Map;
import org.domi.furnace.api.internal.port.PluginMenuPort;
import org.domi.furnace.api.internal.port.PortBridges;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.AnvilMenu;

/**
 * 플러그인이 NMS 로 만든 창을 서버 창에 붙이는 호환 쪽(docs/roadmap/plugin-menus-2026-12-19.md): 짝 만들기, 재정의 비트, 갈고리(서버 → 플러그인 객체),
 * 창 필드 리다이렉트 대상, Bukkit 보기.
 */
public final class NmsPluginMenus {

    private NmsPluginMenus() {}

    public static PluginMenuPort port() { return PortBridges.get(PluginMenuPort.class); }

    // ------------------------------------------------------------------ 짝 만들기

    /** ItemCombinerMenu 플러그인 생성자 → 생성기 전용 생성자 표지(거울 재료) + 갈고리. 생성자가 끝나면 {@link #bind} 로 객체를 잇는다. */
    public static final class Pairing {
        private final NmsMenus.Mirror mirror;
        private final HooksImpl hooks;
        private final Object token;

        Pairing(NmsMenus.Mirror mirror, HooksImpl hooks, Object token) {
            this.mirror = mirror;
            this.hooks = hooks;
            this.token = token;
        }

        public ShimCtor tag() { return ShimCtor.carrying(mirror); }

        /** 생성자 끝: 서버 창의 갈고리가 이 객체를 부르게 하고 서버 창 객체를 이 객체에 묶는다. */
        public Object bind(AbstractContainerMenu menu) {
            hooks.menu = menu;
            hooks.overrides = overrides(menu.getClass());
            synchronized (BY_TOKEN) {
                BY_TOKEN.put(token, new java.lang.ref.WeakReference<>(menu));
            }
            return token;
        }
    }

    /** 서버 창 객체 → 그 짝 호환 객체(약한 참조 — 호환 객체가 서버 창을 강하게 쥔다). 서버 창은 equals 를 재정의하지 않는다(같은 객체만). */
    private static final Map<Object, java.lang.ref.WeakReference<AbstractContainerMenu>> BY_TOKEN = new java.util.WeakHashMap<>();

    /** 서버 창 객체(menuTokenNow)가 플러그인이 만든 창의 짝이면 그 호환 객체. */
    public static AbstractContainerMenu pairedFor(Object token) {
        if (token == null) return null;
        synchronized (BY_TOKEN) {
            var r = BY_TOKEN.get(token);
            return r == null ? null : r.get();
        }
    }

    /**
     * 플러그인 생성자 {@code new AnvilMenu(id, inventory, access)} 의 짝: 그 인벤토리 주인(접속한 플레이어)의 서버 창을 만든다. 모루만 — 다른 종류는
     * UnsupportedNmsCall. access 가 null 이면 자리 없음(Paper NULL).
     */
    public static Pairing pair(net.minecraft.world.inventory.MenuType<?> type, int containerId, net.minecraft.world.entity.player.Inventory inventory,
                               net.minecraft.world.inventory.ContainerLevelAccess access) {
        java.util.Objects.requireNonNull(inventory, "inventory");
        String key = type == null ? null : type.furnaceKey();
        if (!"minecraft:anvil".equals(key)) {
            throw new UnsupportedNmsCall("ItemCombinerMenu#<init>", "only an anvil window made by a plugin can be attached to a server window yet (" + key + ")");
        }
        if (!(inventory.player instanceof net.minecraft.server.level.ServerPlayer sp) || sp.furnaceDetached()) {
            throw new UnsupportedNmsCall("AnvilMenu#<init>", "the inventory does not belong to a connected player - a plugin-made anvil needs the player's connection");
        }
        var handle = sp.getBukkitEntity().furnaceHandle();
        org.domi.furnace.api.world.World world = null;
        int[] pos = null;
        if (access != null) {
            Object[] at = access.evaluate((level, bp) -> new Object[] {level, bp}).orElse(null);
            if (at != null && at[0] instanceof net.minecraft.world.level.Level lv && at[1] instanceof net.minecraft.core.BlockPos bp) {
                world = lv.getWorld().furnaceHandle();
                pos = new int[] {bp.getX(), bp.getY(), bp.getZ()};
            }
        }
        HooksImpl hooks = new HooksImpl(handle);
        var paired = port().newAnvil(handle, containerId, world, pos, hooks);
        var look = NmsChunks.bridge().menuLookNow(handle, paired.key());
        var live = new NmsMenus.Live(handle, paired.key(), look);
        return new Pairing(new NmsMenus.Mirror(live, inventory, look), hooks, paired.token());
    }

    // ------------------------------------------------------------------ 재정의 비트

    /** 갈고리 멤버(이름 + 인자 형식 이름) → 비트. */
    private static final Map<String, Integer> HOOKS = Map.ofEntries(
            Map.entry("createResult()", PluginMenuPort.H_CREATE_RESULT),
            Map.entry("slotsChanged(net.minecraft.world.Container)", PluginMenuPort.H_SLOTS_CHANGED),
            Map.entry("removed(net.minecraft.world.entity.player.Player)", PluginMenuPort.H_REMOVED),
            Map.entry("clearContainer(net.minecraft.world.entity.player.Player,net.minecraft.world.Container)", PluginMenuPort.H_CLEAR_CONTAINER),
            Map.entry("stillValid(net.minecraft.world.entity.player.Player)", PluginMenuPort.H_STILL_VALID),
            Map.entry("mayPickup(net.minecraft.world.entity.player.Player,boolean)", PluginMenuPort.H_MAY_PICKUP),
            Map.entry("onTake(net.minecraft.world.entity.player.Player,net.minecraft.world.item.ItemStack)", PluginMenuPort.H_ON_TAKE),
            Map.entry("quickMoveStack(net.minecraft.world.entity.player.Player,int)", PluginMenuPort.H_QUICK_MOVE_STACK),
            Map.entry("setItemName(java.lang.String)", PluginMenuPort.H_SET_ITEM_NAME),
            Map.entry("clicked(int,int,net.minecraft.world.inventory.ClickType,net.minecraft.world.entity.player.Player)", PluginMenuPort.H_CLICKED),
            Map.entry("isValidBlock(net.minecraft.world.level.block.state.BlockState)", PluginMenuPort.H_IS_VALID_BLOCK),
            Map.entry("broadcastChanges()", PluginMenuPort.H_BROADCAST_CHANGES),
            Map.entry("canTakeItemForPickAll(net.minecraft.world.item.ItemStack,net.minecraft.world.inventory.Slot)", PluginMenuPort.H_CAN_TAKE_FOR_PICK_ALL),
            Map.entry("canDragTo(net.minecraft.world.inventory.Slot)", PluginMenuPort.H_CAN_DRAG_TO),
            Map.entry("clickMenuButton(net.minecraft.world.entity.player.Player,int)", PluginMenuPort.H_CLICK_MENU_BUTTON));

    /**
     * 서버가 부르지 않는 재정의(서버 창에 갈고리가 없는 멤버) — 서버가 그 자리를 자기 몸통으로 돌리므로 플러그인 재정의가 닿지 않는다. 호환 쪽에서만 가상 호출되는
     * 멤버(Bukkit 보기·제목)는 빈칸이 아니다.
     */
    private static final java.util.Set<String> COMPAT_SIDE = java.util.Set.of("getBukkitView()", "getType()", "getSlot(int)", "getItems()",
            "getCarried()", "setCarried(net.minecraft.world.item.ItemStack)", "getStateId()", "isValidSlotIndex(int)", "getCost()", "getResultSlot()",
            "moveItemStackTo(net.minecraft.world.item.ItemStack,int,int,boolean)", "moveItemStackTo(net.minecraft.world.item.ItemStack,int,int,boolean,boolean)",
            "addSlot(net.minecraft.world.inventory.Slot)", "transferTo(net.minecraft.world.inventory.AbstractContainerMenu,org.bukkit.craftbukkit.entity.CraftHumanEntity)");

    private static final ClassValue<Integer> OVERRIDES = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            int bits = 0;
            for (Class<?> c = type; c != null && !c.getName().startsWith("net.minecraft."); c = c.getSuperclass()) {
                for (Method m : c.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || Modifier.isPrivate(m.getModifiers()) || m.isSynthetic() || m.isBridge()) continue;
                    String sig = signature(m);
                    Integer bit = HOOKS.get(sig);
                    if (bit != null) bits |= bit;
                    else if (!COMPAT_SIDE.contains(sig) && overridesNms(c, m)) reportGap(c, sig);
                }
            }
            return bits;
        }
    };

    static int overrides(Class<?> type) { return OVERRIDES.get(type); }

    /**
     * 서버 창이 몰고 가는 창의 비트: 바닐라 창 클래스 그대로인 것도 Paper 가 그 클래스에 둔 닫기·버튼·칸 바뀜 몸통을 서버가 불러야 한다
     * (재료 칸 돌려주기 등). 빈칸 보고는 플러그인 클래스만 — {@link #overrides} 가 한다.
     */
    static int drivenOverrides(Class<?> type) { return OVERRIDES.get(type) | VANILLA_DECLARED.get(type); }

    private static final java.util.Set<String> VANILLA_HOOKS = java.util.Set.of("removed", "clickMenuButton", "canTakeItemForPickAll", "broadcastChanges", "slotsChanged");

    /** 버튼의 Paper 몸통이 아직 살아나지 않은 창(고른 것 이벤트 클래스가 막는다) — 켜면 눌렀을 때 던진다. */
    private static final java.util.Set<String> BUTTON_BODY_MISSING = java.util.Set.of("StonecutterMenu", "LoomMenu", "EnchantmentMenu");

    private static final ClassValue<Integer> VANILLA_DECLARED = new ClassValue<>() {
        @Override
        protected Integer computeValue(Class<?> type) {
            int bits = 0;
            for (Class<?> c = type; c != null && c != AbstractContainerMenu.class; c = c.getSuperclass()) {
                if (!c.getName().startsWith("net.minecraft.")) continue;
                for (Method m : c.getDeclaredMethods()) {
                    if (Modifier.isStatic(m.getModifiers()) || Modifier.isPrivate(m.getModifiers()) || m.isSynthetic() || m.isBridge()) continue;
                    if (m.getName().equals("clickMenuButton") && BUTTON_BODY_MISSING.contains(c.getSimpleName())) continue;
                    Integer bit = VANILLA_HOOKS.contains(m.getName()) ? HOOKS.get(signature(m)) : null;
                    if (bit != null) bits |= bit;
                }
            }
            return bits;
        }
    };

    private static String signature(Method m) {
        StringBuilder b = new StringBuilder(m.getName()).append('(');
        Class<?>[] ps = m.getParameterTypes();
        for (int i = 0; i < ps.length; i++) b.append(i == 0 ? "" : ",").append(ps[i].getName());
        return b.append(')').toString();
    }

    /** m 이 NMS 상위 클래스(net.minecraft 사슬)의 재정의 가능한 멤버를 덮는가. */
    private static boolean overridesNms(Class<?> owner, Method m) {
        for (Class<?> c = owner.getSuperclass(); c != null; c = c.getSuperclass()) {
            if (!c.getName().startsWith("net.minecraft.")) continue;
            try {
                Method base = c.getDeclaredMethod(m.getName(), m.getParameterTypes());
                int mod = base.getModifiers();
                return !Modifier.isPrivate(mod) && !Modifier.isStatic(mod) && !Modifier.isFinal(mod);
            } catch (NoSuchMethodException next) {
                // 더 위로
            }
        }
        return false;
    }

    private static void reportGap(Class<?> c, String sig) {
        var p = org.domi.furnace.compat.paper.PluginLoaders.of(c.getClassLoader());
        Class<?> nms = c;
        while (nms != null && !nms.getName().startsWith("net.minecraft.")) nms = nms.getSuperclass();
        String owner = nms == null ? "net/minecraft/world/inventory/AbstractContainerMenu" : nms.getName().replace('.', '/');
        NmsGaps.ignoredOverride(p == null ? "?" : p.name(), owner + "#" + sig);
    }

    // ------------------------------------------------------------------ 갈고리

    /** 서버 창 → 플러그인 객체. 인자는 NMS 형식으로 바꿔 가상 호출한다(재정의가 있으면 그 재정의, 없으면 손 shim 몸통 → 서버 몸통). */
    private static final class HooksImpl implements PluginMenuPort.Hooks {
        private final org.domi.furnace.api.entity.Player owner;
        volatile AbstractContainerMenu menu;
        volatile int overrides;

        HooksImpl(org.domi.furnace.api.entity.Player owner) { this.owner = owner; }

        @Override public int overrides() { return overrides; }

        private net.minecraft.world.inventory.AnvilMenu combiner() { return (net.minecraft.world.inventory.AnvilMenu) menu; }

        static net.minecraft.world.entity.player.Player nms(org.domi.furnace.api.entity.Player p) {
            if (p == null) return null;
            return ((org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(p)).getHandle();
        }

        static net.minecraft.world.item.ItemStack item(org.domi.furnace.api.item.ItemStack s) {
            return s == null || s.isEmpty() ? net.minecraft.world.item.ItemStack.EMPTY : net.minecraft.world.item.ItemStack.fromFurnace(s, s.amount());
        }

        static org.domi.furnace.api.item.ItemStack out(net.minecraft.world.item.ItemStack s) {
            return s == null ? org.domi.furnace.api.item.ItemStack.EMPTY : s.furnaceValue();
        }

        @Override public void createResult() { combiner().createResult(); }

        @Override public void slotsChanged(int container) { combiner().slotsChanged(combiner().furnaceContainer(container)); }

        @Override public void removed(org.domi.furnace.api.entity.Player who) { combiner().removed(nms(who)); }

        @Override public void clearContainer(org.domi.furnace.api.entity.Player who, int container) {
            combiner().furnaceHookClearContainer(nms(who), combiner().furnaceContainer(container));
        }

        @Override public boolean stillValid(org.domi.furnace.api.entity.Player who) { return combiner().stillValid(nms(who)); }

        @Override public boolean mayPickup(org.domi.furnace.api.entity.Player who, boolean hasStack) { return combiner().furnaceHookMayPickup(nms(who), hasStack); }

        @Override public void onTake(org.domi.furnace.api.entity.Player who, org.domi.furnace.api.item.ItemStack stack) { combiner().furnaceHookOnTake(nms(who), item(stack)); }

        @Override public org.domi.furnace.api.item.ItemStack quickMoveStack(org.domi.furnace.api.entity.Player who, int slot) { return out(combiner().quickMoveStack(nms(who), slot)); }

        @Override public boolean setItemName(String name) { return ((AnvilMenu) menu).setItemName(name); }

        @Override public void clicked(int slot, int button, String clickType, org.domi.furnace.api.entity.Player who) {
            combiner().clicked(slot, button, net.minecraft.world.inventory.ClickType.valueOf(clickType), nms(who));
        }

        @Override public boolean isValidBlock(int stateId) { return combiner().furnaceHookIsValidBlock(net.minecraft.world.level.block.Block.stateById(stateId)); }

        @Override public void broadcastChanges() { combiner().broadcastChanges(); }

        @Override public boolean canTakeItemForPickAll(org.domi.furnace.api.item.ItemStack stack, int slot) {
            return combiner().canTakeItemForPickAll(item(stack), menu.getSlot(slot));
        }

        @Override public boolean canDragTo(int slot) { return combiner().canDragTo(menu.getSlot(slot)); }
    }

    // ------------------------------------------------------------------ 창 필드(리다이렉트 대상)

    private static org.domi.furnace.api.entity.Player owner(AbstractContainerMenu m) { return m.furnacePortPlayer(); }

    /** CraftBukkit {@code checkReachable}: 서버 창(보기·짝)은 그 서버 창 값, 서버 창 없는 플러그인 창은 제 값. */
    public static boolean checkReachable(AbstractContainerMenu self) {
        var p = owner(self);
        return p == null ? self.furnaceCheckReachableRaw() : port().checkReachable(p, self.furnacePortContainerId());
    }

    public static void checkReachable(AbstractContainerMenu self, boolean value) {
        var p = owner(self);
        if (p == null) self.furnaceSetCheckReachableRaw(value);
        else port().setCheckReachable(p, self.furnacePortContainerId(), value);
    }

    private static int anvilInt(AnvilMenu self, int field) { return port().anvilInt(serverOwner(self, "AnvilMenu field"), self.furnacePortContainerId(), field); }

    private static void setAnvilInt(AnvilMenu self, int field, int value) {
        port().setAnvilInt(serverOwner(self, "AnvilMenu field"), self.furnacePortContainerId(), field, value);
    }

    private static org.domi.furnace.api.entity.Player serverOwner(AbstractContainerMenu self, String what) {
        var p = owner(self);
        if (p == null) throw new UnsupportedNmsCall(what, "this window is not a window of the server");
        return p;
    }

    public static String itemName(AnvilMenu self) { return port().anvilItemName(serverOwner(self, "AnvilMenu#itemName"), self.furnacePortContainerId()); }

    public static void itemName(AnvilMenu self, String value) { port().setAnvilItemName(serverOwner(self, "AnvilMenu#itemName"), self.furnacePortContainerId(), value); }

    public static int repairItemCountCost(AnvilMenu self) { return anvilInt(self, PluginMenuPort.ANVIL_REPAIR_ITEM_COUNT_COST); }

    public static void repairItemCountCost(AnvilMenu self, int value) { setAnvilInt(self, PluginMenuPort.ANVIL_REPAIR_ITEM_COUNT_COST, value); }

    public static int maximumRepairCost(AnvilMenu self) { return anvilInt(self, PluginMenuPort.ANVIL_MAXIMUM_REPAIR_COST); }

    public static void maximumRepairCost(AnvilMenu self, int value) { setAnvilInt(self, PluginMenuPort.ANVIL_MAXIMUM_REPAIR_COST, value); }

    public static boolean bypassEnchantmentLevelRestriction(AnvilMenu self) { return anvilInt(self, PluginMenuPort.ANVIL_BYPASS_LEVEL_RESTRICTION) != 0; }

    public static void bypassEnchantmentLevelRestriction(AnvilMenu self, boolean value) { setAnvilInt(self, PluginMenuPort.ANVIL_BYPASS_LEVEL_RESTRICTION, value ? 1 : 0); }

    /** Paper {@code final DataSlot cost}: 서버 비용 칸에 묶인 같은 객체(읽을 때마다 같은 것). */
    public static net.minecraft.world.inventory.DataSlot cost(AnvilMenu self) { return self.furnaceCostSlot(); }

    /** 비용 칸 보기(AnvilMenu 조각이 하나 만들어 든다). */
    public static net.minecraft.world.inventory.DataSlot newCostSlot(AnvilMenu self) {
        return new net.minecraft.world.inventory.DataSlot() {
            @Override public int get() { return anvilInt(self, PluginMenuPort.ANVIL_COST); }

            @Override public void set(int value) { setAnvilInt(self, PluginMenuPort.ANVIL_COST, value); }
        };
    }

    // ------------------------------------------------------------------ Bukkit 보기

    /** 짝 모루의 Bukkit 보기(늘 같은 객체): 위쪽은 칸 0~2 를 서버 창에서 바로 읽고 쓰는 인벤토리, 이름·비용은 서버 값. */
    public static org.bukkit.craftbukkit.inventory.CraftInventoryView anvilView(AnvilMenu self, Object token) {
        var player = (org.bukkit.craftbukkit.entity.CraftPlayer) org.domi.furnace.compat.paper.Compat.player(serverOwner(self, "AnvilMenu#getBukkitView"));
        var top = new org.domi.furnace.compat.paper.LiveAnvilInventory(self, token);
        String title = org.domi.furnace.compat.paper.Compat.legacy(net.minecraft.network.chat.Component.furnace(self.getTitle()));
        return new org.bukkit.craftbukkit.inventory.CraftInventoryView(player, top, org.bukkit.event.inventory.InventoryType.ANVIL, title);
    }

    // ------------------------------------------------------------------ 플러그인이 직접 만든 창(2단계, 설계 6장)

    /** 서버 창에 붙은 플러그인 창의 끈: 주인·서버 등록 열쇠·서버 창 객체(Bukkit 창 같음 판정·짝 찾기). */
    public record Driven(org.domi.furnace.api.entity.Player owner, int key, Object token) {}

    /**
     * 플러그인이 {@code AbstractContainerMenu} 를 직접 상속해 만든 창(서버 창 보기·모루 짝이 아님)을 그 플레이어의 서버 창으로 만든다 — {@code containerMenu} 쓰기·
     * {@code initMenu} 가 부른다. 칸 표(칸마다 컨테이너 번호·그 안 번호)는 지금 칸 목록으로 한 번 정한다(바닐라도 생성자에서 칸을 다 단다). 이미 붙었으면 그 끈.
     */
    public static Driven drive(net.minecraft.server.level.ServerPlayer sp, AbstractContainerMenu menu) {
        var handle = sp.getBukkitEntity().furnaceHandle();
        synchronized (menu.slots) {
            var have = menu.furnaceDrivenLink();
            if (have != null) {
                if (have.owner() != handle) throw new UnsupportedNmsCall("ServerPlayer#containerMenu", "the window belongs to another player");
                return have;
            }
            java.util.IdentityHashMap<net.minecraft.world.Container, Integer> numbers = new java.util.IdentityHashMap<>();
            java.util.List<net.minecraft.world.Container> containers = new java.util.ArrayList<>();
            int n = menu.slots.size();
            int[] slotContainers = new int[n], slotIndexes = new int[n];
            for (int i = 0; i < n; i++) {
                var slot = menu.slots.get(i);
                Integer no = numbers.get(slot.container);
                if (no == null) {
                    no = containers.size();
                    numbers.put(slot.container, no);
                    containers.add(slot.container);
                }
                slotContainers[i] = no;
                slotIndexes[i] = slot.getContainerSlot();
            }
            int[] sizes = new int[containers.size()];
            for (int i = 0; i < sizes.length; i++) sizes[i] = containers.get(i).getContainerSize();
            var hooks = new DrivenHooksImpl(menu, containers);
            PluginMenuPort.Paired paired;
            try {
                paired = port().newDriven(handle, menu.containerId, menu.furnaceMenuTypeKey(), slotContainers, slotIndexes, sizes, hooks);
            } catch (org.domi.furnace.api.internal.port.PortRefused e) {
                throw new UnsupportedNmsCall("ServerPlayer#containerMenu", e.getMessage());
            }
            var link = new Driven(handle, paired.key(), paired.token());
            synchronized (BY_TOKEN) {
                BY_TOKEN.put(paired.token(), new java.lang.ref.WeakReference<>(menu));
            }
            menu.furnaceBindDriven(link);
            return link;
        }
    }

    private static final Class<?>[] P_PLAYER = {net.minecraft.world.entity.player.Player.class};
    private static final Class<?>[] P_CONTAINER = {net.minecraft.world.Container.class};
    private static final Class<?>[] P_PLAYER_INT = {net.minecraft.world.entity.player.Player.class, int.class};
    private static final Class<?>[] P_ITEM_SLOT = {net.minecraft.world.item.ItemStack.class, net.minecraft.world.inventory.Slot.class};
    private static final Class<?>[] P_SLOT = {net.minecraft.world.inventory.Slot.class};

    /** (클래스, 이름) → 가장 아래 선언의 손잡이. 같은 이름의 갈고리 멤버는 인자 형식이 하나뿐이라 이름만 열쇠. */
    private static final ClassValue<java.util.concurrent.ConcurrentHashMap<String, java.lang.invoke.MethodHandle>> VIRTUAL = new ClassValue<>() {
        @Override
        protected java.util.concurrent.ConcurrentHashMap<String, java.lang.invoke.MethodHandle> computeValue(Class<?> type) {
            return new java.util.concurrent.ConcurrentHashMap<>();
        }
    };

    /**
     * 손 AbstractContainerMenu 에 선언할 수 없는 재정의 가능 멤버(바닐라 하위 창도 덮는 멤버 — 손에 두면 전체 껍데기 생성기가 하위 창의 Paper 재정의를 빼먹는다)의
     * 가상 호출. 갈고리는 플러그인이 덮었을 때만 오므로 가장 아래 선언(플러그인 재정의)을 찾아 부른다 — 그 안의 super 는 껍데기 몸통 → 이식 스텁 → 서버 몸통.
     */
    private static Object invoke(AbstractContainerMenu menu, String name, Class<?>[] params, Object... args) {
        var handle = VIRTUAL.get(menu.getClass()).computeIfAbsent(name, n -> {
            for (Class<?> c = menu.getClass(); c != null; c = c.getSuperclass()) {
                try {
                    Method m = c.getDeclaredMethod(n, params);
                    if (Modifier.isStatic(m.getModifiers()) || Modifier.isPrivate(m.getModifiers())) continue;
                    m.setAccessible(true);
                    return java.lang.invoke.MethodHandles.lookup().unreflect(m);
                } catch (NoSuchMethodException next) {
                    // 더 위로
                } catch (ReflectiveOperationException | RuntimeException e) {
                    throw new IllegalStateException("cannot call " + c.getName() + "#" + n, e);
                }
            }
            throw new UnsupportedNmsCall("AbstractContainerMenu#" + n, "no override found on " + menu.getClass().getName());
        });
        Object[] all = new Object[args.length + 1];
        all[0] = menu;
        System.arraycopy(args, 0, all, 1, args.length);
        try {
            return handle.invokeWithArguments(all);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }

    /** 서버 창 → 플러그인 창 객체. 칸·컨테이너는 그 객체의 가상 호출(재정의가 있으면 재정의, 없으면 호환 Slot·Container 의 바닐라 몸통). */
    private static final class DrivenHooksImpl implements PluginMenuPort.DrivenHooks {
        private final AbstractContainerMenu menu;
        private final java.util.List<net.minecraft.world.Container> containers;
        private final int overrides;

        DrivenHooksImpl(AbstractContainerMenu menu, java.util.List<net.minecraft.world.Container> containers) {
            this.menu = menu;
            this.containers = java.util.List.copyOf(containers);
            this.overrides = NmsPluginMenus.drivenOverrides(menu.getClass());
        }

        private static net.minecraft.world.entity.player.Player nms(org.domi.furnace.api.entity.Player p) { return HooksImpl.nms(p); }

        static net.minecraft.world.item.ItemStack item(org.domi.furnace.api.item.ItemStack s) { return HooksImpl.item(s); }

        static org.domi.furnace.api.item.ItemStack out(net.minecraft.world.item.ItemStack s) { return HooksImpl.out(s); }

        private net.minecraft.world.inventory.Slot slot(int i) { return menu.slots.get(i); }

        private net.minecraft.world.Container container(int no) { return containers.get(no); }

        @Override public int overrides() { return overrides; }

        @Override public int dataSlotCount() { return menu.furnaceDataSlots().size(); }

        @Override public int dataGet(int i) { return menu.furnaceDataSlots().get(i).get(); }

        @Override public void dataSet(int i, int value) { menu.furnaceDataSlots().get(i).set(value); }

        @Override public boolean stillValid(org.domi.furnace.api.entity.Player who) { return menu.stillValid(nms(who)); }

        @Override public org.domi.furnace.api.item.ItemStack quickMoveStack(org.domi.furnace.api.entity.Player who, int slot) { return out(menu.quickMoveStack(nms(who), slot)); }

        @Override public void clicked(int slot, int button, String clickType, org.domi.furnace.api.entity.Player who) {
            menu.clicked(slot, button, net.minecraft.world.inventory.ClickType.valueOf(clickType), nms(who));
        }

        @Override public void removed(org.domi.furnace.api.entity.Player who) { invoke(menu, "removed", P_PLAYER, nms(who)); }

        @Override public void slotsChanged(int container) { invoke(menu, "slotsChanged", P_CONTAINER, container(container)); }

        @Override public boolean clickMenuButton(org.domi.furnace.api.entity.Player who, int id) { return (boolean) invoke(menu, "clickMenuButton", P_PLAYER_INT, nms(who), id); }

        @Override public boolean canTakeItemForPickAll(org.domi.furnace.api.item.ItemStack stack, int slot) {
            return (boolean) invoke(menu, "canTakeItemForPickAll", P_ITEM_SLOT, item(stack), slot(slot));
        }

        @Override public boolean canDragTo(int slot) { return (boolean) invoke(menu, "canDragTo", P_SLOT, slot(slot)); }

        @Override public void broadcastChanges() { menu.broadcastChanges(); }

        @Override public org.domi.furnace.api.item.ItemStack slotItem(int slot) { return out(slot(slot).getItem()); }

        @Override public void slotSet(int slot, org.domi.furnace.api.item.ItemStack stack) { slot(slot).set(item(stack)); }

        @Override public void slotSetByPlayer(int slot, org.domi.furnace.api.item.ItemStack stack, org.domi.furnace.api.item.ItemStack old) {
            if (old == null) slot(slot).setByPlayer(item(stack));
            else slot(slot).setByPlayer(item(stack), item(old));
        }

        @Override public void slotSetCount(int slot, int count) { slot(slot).getItem().setCount(count); }

        @Override public void slotSetChanged(int slot) { slot(slot).setChanged(); }

        @Override public org.domi.furnace.api.item.ItemStack slotRemove(int slot, int amount) { return out(slot(slot).remove(amount)); }

        @Override public boolean slotMayPlace(int slot, org.domi.furnace.api.item.ItemStack stack) { return slot(slot).mayPlace(item(stack)); }

        @Override public boolean slotMayPickup(int slot, org.domi.furnace.api.entity.Player who) { return slot(slot).mayPickup(nms(who)); }

        @Override public boolean slotAllowModification(int slot, org.domi.furnace.api.entity.Player who) { return slot(slot).allowModification(nms(who)); }

        @Override public boolean slotIsActive(int slot) { return slot(slot).isActive(); }

        @Override public int slotMaxStackSize(int slot) { return slot(slot).getMaxStackSize(); }

        @Override public int slotMaxStackSize(int slot, org.domi.furnace.api.item.ItemStack stack) { return slot(slot).getMaxStackSize(item(stack)); }

        @Override public void slotOnTake(int slot, org.domi.furnace.api.entity.Player who, org.domi.furnace.api.item.ItemStack stack) {
            slot(slot).onTake(nms(who), item(stack));
        }

        @Override public org.domi.furnace.api.item.ItemStack slotTryRemove(int slot, int amount, int max, org.domi.furnace.api.entity.Player who) {
            return slot(slot).tryRemove(amount, max, nms(who)).map(DrivenHooksImpl::out).orElse(null);
        }

        @Override public org.domi.furnace.api.item.ItemStack slotSafeTake(int slot, int amount, int max, org.domi.furnace.api.entity.Player who) {
            return out(slot(slot).safeTake(amount, max, nms(who)));
        }

        @Override public org.domi.furnace.api.item.ItemStack slotSafeInsert(int slot, org.domi.furnace.api.item.ItemStack stack, int amount) {
            return out(slot(slot).safeInsert(item(stack), amount));
        }

        @Override public void slotOnQuickCraft(int slot, org.domi.furnace.api.item.ItemStack picked, org.domi.furnace.api.item.ItemStack original) {
            slot(slot).onQuickCraft(item(picked), item(original));
        }

        @Override public void slotOnSwapCraft(int slot, int count) { slot(slot).furnaceOnSwapCraft(count); }

        @Override public org.domi.furnace.api.item.ItemStack containerItem(int container, int index) { return out(container(container).getItem(index)); }

        @Override public void containerSet(int container, int index, org.domi.furnace.api.item.ItemStack stack) { container(container).setItem(index, item(stack)); }

        @Override public org.domi.furnace.api.item.ItemStack containerRemove(int container, int index, int amount) {
            return out(container(container).removeItem(index, amount));
        }

        @Override public org.domi.furnace.api.item.ItemStack containerRemoveNoUpdate(int container, int index) {
            return out(container(container).removeItemNoUpdate(index));
        }

        @Override public void containerChanged(int container) { container(container).setChanged(); }

        @Override public int containerMaxStackSize(int container) { return container(container).getMaxStackSize(); }

        @Override public boolean containerStillValid(int container, org.domi.furnace.api.entity.Player who) { return container(container).stillValid(nms(who)); }
    }
}
