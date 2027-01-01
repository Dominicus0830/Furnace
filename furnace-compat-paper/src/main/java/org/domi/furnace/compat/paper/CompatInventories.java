// Furnace 인벤토리 이벤트 → Bukkit 창(InventoryView)·클릭 종류·결과(InventoryAction)·끌어 나누기.
// 규칙은 CraftBukkit 의 창 클릭 처리(ServerGamePacketListenerImpl#handleContainerClick 의 ClickType·InventoryAction 고르기,
// AbstractContainerMenu 의 끌어 나누기)를 따른다. 칸이 그 아이템을 받을 수 있는지(mayPlace)는 Furnace 이벤트가 알리지 않아
// 비었거나 같은 아이템이면 받는 것으로 본다.
package org.domi.furnace.compat.paper;

import org.bukkit.craftbukkit.inventory.CraftInventoryAnvil;
import org.bukkit.craftbukkit.inventory.CraftInventoryBrewer;
import org.bukkit.craftbukkit.inventory.CraftInventoryCrafting;
import org.bukkit.craftbukkit.inventory.CraftInventoryEnchanting;
import org.bukkit.craftbukkit.inventory.CraftInventoryFurnace;
import org.bukkit.craftbukkit.inventory.CraftInventoryView;
import org.bukkit.craftbukkit.inventory.view.CraftAnvilView;
import org.bukkit.craftbukkit.inventory.view.CraftEnchantmentView;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.item.ItemStack;
import org.bukkit.craftbukkit.inventory.CraftInventoryCustom;

public final class CompatInventories {

    private CompatInventories() {}

    private static final int PLAYER_SLOTS = 36;

    // ------------------------------------------------------------------ 창

    /** 이벤트의 창. 플러그인 메뉴면 그 메뉴의 인벤토리를 위쪽에 둔다. */
    static CraftInventoryView view(org.domi.furnace.api.entity.Player fp, InventorySnapshot snap, org.domi.furnace.api.menu.Menu menu, ItemStack cursor) {
        return view(fp, snap, menu, cursor, Extras.NONE);
    }

    /** 창 종류별 위쪽 인벤토리가 이벤트에서 받는 값: 제작 레시피·결과 칸 쓰기, 모루 상태, 마법 부여 제안. */
    record Extras(EventInventories.CompatRecipe recipe, boolean resultWritable, ItemStack resultOverride, EventInventories.AnvilState anvil,
                  org.bukkit.enchantments.EnchantmentOffer[] offers, org.domi.furnace.api.inventory.Inventory live) {
        static final Extras NONE = new Extras(null, false, null, null, null, null);

        Extras(EventInventories.CompatRecipe recipe, boolean resultWritable, ItemStack resultOverride, EventInventories.AnvilState anvil,
               org.bukkit.enchantments.EnchantmentOffer[] offers) {
            this(recipe, resultWritable, resultOverride, anvil, offers, null);
        }

        /** 창이 붙기 전(InventoryOpenEvent)에 쓸 칸. */
        static Extras opening(org.domi.furnace.api.inventory.Inventory live) { return new Extras(null, false, null, null, null, live); }
    }

    static CraftInventoryView view(org.domi.furnace.api.entity.Player fp, InventorySnapshot snap, org.domi.furnace.api.menu.Menu menu, ItemStack cursor,
                                    Extras extras) {
        CraftPlayer p = (CraftPlayer) Compat.player(fp);
        CraftInventoryCustom own = CraftInventoryCustom.of(menu);
        if (own != null) return new CraftInventoryView(p, own, own.getType(), own.titleText(), cursor);
        InventoryType type = menu != null ? menuType(menu.type()) : type(snap.type(), snap.size());
        if (type == InventoryType.ENDER_CHEST) return enderView(p, cursor);
        int top = topSize(snap.type(), snap.size());
        java.util.List<ItemStack> contents = new java.util.ArrayList<>(snap.contents().subList(0, Math.min(top, snap.size())));
        if (extras.resultOverride() != null && !contents.isEmpty()) contents.set(0, extras.resultOverride());
        String title = menu != null ? Compat.legacy(menu.title()) : type.getDefaultTitle();
        return typedView(p, type, null, contents, top, snap.type(), title, cursor, menu != null ? Extras.NONE : extras, snap.merchant());
    }

    /** 종류에 맞는 위쪽 인벤토리(제작·모루·양조·마법 부여는 Bukkit 하위 인벤토리)와 창. live 는 지금 서버 창의 칸(없으면 null — contents 의 사본), contents 도 null 이면 내용을 모른다. */
    private static CraftInventoryView typedView(CraftPlayer p, InventoryType type, org.domi.furnace.api.inventory.Inventory live, java.util.List<ItemStack> contents, int top, String key, String title,
                                                 ItemStack cursor, Extras extras, org.domi.furnace.api.inventory.MerchantLink merchant) {
        java.util.function.IntPredicate writable = extras.resultWritable() ? i -> i == 0 : i -> false;
        // 제작 창의 2×2·3×3 사본처럼 내용을 아는 이벤트 창은, 사본에 못 쓰는 칸을 지금 창에 쓴다
        var cells = live != null ? live : SnapshotInventory.slots(key, contents, top, writable, extras.live() != null ? extras::live : () -> liveTop(p, key));
        var plain = new org.bukkit.craftbukkit.inventory.CraftInventory(cells, type, () -> null);   // 종류별 클래스가 없는 창 — Paper 처럼 CraftInventory 그대로
        switch (type) {
            case MERCHANT -> {
                if (merchant != null) return merchantView(p, cells, title, cursor, merchant);
                return new CraftInventoryView(p, plain, type, title, cursor);
            }
            case WORKBENCH, CRAFTING -> {
                return new CraftInventoryView(p, new CraftInventoryCrafting(cells, type, extras.recipe()), type, title, cursor);
            }
            case ANVIL -> {   // 같은 서버 창의 모루끼리 같다(Paper CraftInventory.equals — 플러그인이 NMS 로 만든 모루의 보기와도)
                return new CraftAnvilView(p, new CraftInventoryAnvil(cells, extras.anvil(), openWindow(p)), title, cursor);
            }
            case ENCHANTING -> {
                return new CraftEnchantmentView(p, new CraftInventoryEnchanting(cells), title, cursor, extras.offers());
            }
            case BREWING -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftBrewingStandView(p, new CraftInventoryBrewer(cells, () -> null), title, cursor);
            }
            case FURNACE, BLAST_FURNACE, SMOKER -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftFurnaceView(p,
                        new CraftInventoryFurnace(cells, type, BlockInventories.cookingKind(type), () -> null), type, title, cursor);
            }
            case BEACON -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftBeaconView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryBeacon(cells), title, cursor);
            }
            case LECTERN -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftLecternView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryLectern(cells), title, cursor);
            }
            case CRAFTER -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftCrafterView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryCrafter(cells), title, cursor);
            }
            case LOOM -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftLoomView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryLoom(cells), title, cursor);
            }
            case STONECUTTER -> {
                return new org.bukkit.craftbukkit.inventory.view.CraftStonecutterView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryStonecutter(cells), title, cursor);
            }
            case GRINDSTONE -> {
                return new CraftInventoryView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryGrindstone(cells), type, title, cursor);
            }
            case CARTOGRAPHY -> {
                return new CraftInventoryView(p, new org.bukkit.craftbukkit.inventory.CraftInventoryCartography(cells), type, title, cursor);
            }
            case SMITHING -> {
                return new CraftInventoryView(p, new org.bukkit.craftbukkit.inventory.CraftInventorySmithing(cells), type, title, cursor);
            }
            default -> {
                return new CraftInventoryView(p, plain, type, title, cursor);
            }
        }
    }

    /**
     * Server.craftItemResult 가 PrepareItemCraftEvent 에 넘기는 제작 창(Paper CraftingMenu 와 같게 3×3, 칸 0 이 결과). 결과 칸만 쓸 수 있다.
     * grid 는 9칸까지(모자라면 빈 칸), recipe 는 맞은 레시피(없으면 null).
     */
    public static CraftInventoryView craftingView(CraftPlayer p, java.util.List<ItemStack> grid, org.bukkit.inventory.Recipe recipe, ItemStack result) {
        java.util.List<ItemStack> contents = new java.util.ArrayList<>(10);
        contents.add(result == null ? ItemStack.EMPTY : result);
        for (int i = 0; i < 9; i++) contents.add(i < grid.size() ? grid.get(i) : ItemStack.EMPTY);
        var inv = new CraftInventoryCrafting(SnapshotInventory.slots("minecraft:crafting_table", contents, 10, i -> i == 0), InventoryType.WORKBENCH, recipe);
        return new CraftInventoryView(p, inv, InventoryType.WORKBENCH, InventoryType.WORKBENCH.getDefaultTitle(), null);
    }

    /** 월드 밖 플레이어의 인벤토리 창(제 제작 칸 다섯이 위쪽, 커서도 그 창의 것). */
    public static org.bukkit.inventory.InventoryView outsideView(net.minecraft.world.inventory.InventoryMenu menu, org.bukkit.craftbukkit.entity.CraftHumanEntity who) {
        var top = new CraftInventoryCrafting(new org.domi.furnace.compat.nms.NmsSlotInventory("minecraft:player", menu, 5), InventoryType.CRAFTING, null);
        return new CraftInventoryView(who, top, InventoryType.CRAFTING, InventoryType.CRAFTING.getDefaultTitle(), null) {
            @Override
            public org.bukkit.inventory.ItemStack getCursor() { return org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(menu.getCarried()); }

            @Override
            public void setCursor(org.bukkit.inventory.ItemStack item) { menu.setCarried(org.bukkit.craftbukkit.inventory.CraftItemStack.asNMSCopy(item)); }
        };
    }

    /** 지금 서버 창의 앞쪽 칸(플레이어 인벤토리 칸 앞까지)을 읽고 쓰는 핸들. 창을 볼 수 없으면(시험용 서버·끊긴 플레이어·그새 바뀐 창) null. */
    private static org.domi.furnace.api.inventory.Inventory liveTop(CraftPlayer p, String key) {
        try {
            var menu = org.domi.furnace.compat.nms.NmsEntityFields.containerMenu(p.getHandle());
            if (menu == null || (menu.containerId == 0) != key.equals("minecraft:player")) return null;
            int n = 0;
            while (n < menu.slots.size() && !(menu.slots.get(n).container instanceof net.minecraft.world.entity.player.Inventory)) n++;
            return n == 0 ? null : new org.domi.furnace.compat.nms.NmsSlotInventory(key, menu, n);
        } catch (RuntimeException unknown) {
            return null;
        }
    }

    /** 이벤트 밖(getOpenInventory): 지금 열린 화면. 플러그인 메뉴가 아니면 위쪽 칸은 서버 창의 지금 칸이다. */
    public static org.bukkit.inventory.InventoryView openView(CraftPlayer p) {
        var fp = p.furnaceHandle();
        // 플러그인이 NMS 로 만든 창(AnvilGUI 꼴)이 열려 있으면 Paper 처럼 그 창의 Bukkit 보기(containerMenu.getBukkitView())
        var made = org.domi.furnace.compat.nms.NmsPluginMenus.pairedFor(openWindow(p));
        if (made instanceof net.minecraft.world.inventory.AnvilMenu anvil) return anvil.getBukkitView();
        var own0 = drivenView(made);
        if (own0 != null) return own0;
        var menu = fp.currentMenu();
        CraftInventoryCustom own = CraftInventoryCustom.of(menu);
        if (own != null) return new CraftInventoryView(p, own, own.getType(), own.titleText(), null);
        if (menu != null) {
            InventoryType t = menuType(menu.type());
            var cells = liveTop(p, menu.type().key());   // Furnace 플러그인의 메뉴: 서버 창의 지금 칸(아직 안 열렸으면 내용을 모른다)
            var top = cells != null ? new org.bukkit.craftbukkit.inventory.CraftInventory(cells, t, () -> null) : SnapshotInventory.of(t, null, menu.size(), menu.type().key());
            return new CraftInventoryView(p, top, t, Compat.legacy(menu.title()), null);
        }
        String key = fp.openContainerType();
        if (key == null) key = "minecraft:player";
        InventoryType t = type(key, -1);
        if (t == InventoryType.ENDER_CHEST) return enderView(p, null);
        // 서버 창에 붙은 플러그인 창(Paper 생성자로 만든 ChestMenu 등)은 그 창의 칸 수 — 9칸 상자 창이 기본 27칸으로 보이지 않게
        int top = key.equals("minecraft:player") ? 5
                : made != null && made.furnaceDrivenLink() != null ? topSize(key, made.slots.size()) : t.getDefaultSize();
        String titleKey = fp.openContainerTitleKey();   // 블록 창: Paper 는 번역 키 제목을 그대로 낸다
        var custom = fp.openContainerTitle();           // MenuType#create 의 제목으로 열렸으면 그 글
        String title = custom != null ? Compat.legacy(custom) : titleKey != null ? titleKey : t.getDefaultTitle();
        var live = liveTop(p, key);
        return typedView(p, t, live, null, live != null ? live.size() : top, key, title, null, Extras.NONE, fp.openMerchantLink());
    }

    /** 엔더 상자 창: Paper 처럼 위쪽은 그 인벤토리 주인의 getEnderChest()(주인·종류를 보고 막는 플러그인이 있다). */
    private static CraftInventoryView enderView(CraftPlayer p, ItemStack cursor) {
        var owner = p.furnaceHandle().enderChestViewOwner();
        var shown = owner == null ? p : (org.bukkit.entity.Player) Compat.player(owner);
        return new CraftInventoryView(p, shown.getEnderChest(), InventoryType.ENDER_CHEST, InventoryType.ENDER_CHEST.getDefaultTitle(), cursor);
    }

    /** 거래 창: 상대 상인(주민·떠돌이 상인은 그 엔티티, 플러그인 상인은 만든 상인 객체)과 고른 거래·맞는 거래를 지금 값으로 읽는다. */
    public static org.bukkit.craftbukkit.inventory.view.CraftMerchantView merchantView(CraftPlayer p, org.domi.furnace.api.inventory.Inventory slots, String title,
            ItemStack cursor, org.domi.furnace.api.inventory.MerchantLink link) {
        java.util.function.Supplier<org.bukkit.inventory.Merchant> merchant = link.entity() != null
                ? () -> (org.bukkit.inventory.Merchant) Compat.entity(link.entity())
                : () -> org.bukkit.craftbukkit.inventory.CraftMerchantCustom.of(link.custom());
        java.util.function.Supplier<org.bukkit.inventory.InventoryHolder> holder = link.entity() != null
                ? () -> (org.bukkit.inventory.InventoryHolder) Compat.entity(link.entity()) : () -> null;
        return new org.bukkit.craftbukkit.inventory.view.CraftMerchantView(p,
                new org.bukkit.craftbukkit.inventory.CraftInventoryMerchant(slots, holder, merchant, link.selectedIndex(), link.activeIndex()), title, cursor);
    }

    /**
     * 이벤트의 창: 지금 서버 창이 플러그인이 AbstractContainerMenu 를 직접 상속해 만든 창이면 Paper 처럼 그 창의 {@code getBukkitView()}(CraftEventFactory 가
     * 이벤트에 넘기는 것), 아니면 made 가 만든 창.
     */
    static org.bukkit.inventory.InventoryView eventView(org.domi.furnace.api.entity.Player fp, java.util.function.Supplier<? extends org.bukkit.inventory.InventoryView> made) {
        var own = drivenView(org.domi.furnace.compat.nms.NmsPluginMenus.pairedFor(openWindow((CraftPlayer) Compat.player(fp))));
        return own != null ? own : made.get();
    }

    /** 서버 창에 붙은 플러그인 창(모루 짝 제외)의 Bukkit 보기. getBukkitView 를 재정의하지 않은 창(Paper 에서는 추상)은 null — 서버 창 보기로 대신한다. */
    private static org.bukkit.inventory.InventoryView drivenView(net.minecraft.world.inventory.AbstractContainerMenu menu) {
        if (menu == null || menu.furnaceDrivenLink() == null) return null;
        try {
            return menu.getBukkitView();
        } catch (org.domi.furnace.compat.nms.UnsupportedNmsCall notOverridden) {
            return null;
        }
    }

    /** 그 플레이어의 지금 서버 창 객체(같은 창 판정용 — 모르면 null). */
    private static Object openWindow(CraftPlayer p) {
        try {
            return org.domi.furnace.compat.nms.NmsChunks.bridge().menuTokenNow(p.furnaceHandle());
        } catch (RuntimeException unknown) {   // 시험용 서버(다리 없음)·끊긴 플레이어
            return null;
        }
    }

    /** 위쪽 칸 수: 플레이어 인벤토리 창은 2×2 제작(결과 포함 5), 나머지는 창 칸에서 플레이어 인벤토리 36 을 뺀 것. */
    static int topSize(String key, int total) {
        if (key.equals("minecraft:player")) return 5;
        return Math.max(0, total - PLAYER_SLOTS);
    }

    static InventoryType menuType(org.domi.furnace.api.menu.MenuType t) {
        return switch (t) {
            case DISPENSER -> InventoryType.DISPENSER;
            case HOPPER -> InventoryType.HOPPER;
            case SHULKER_BOX -> InventoryType.SHULKER_BOX;
            default -> InventoryType.CHEST;
        };
    }

    /** Furnace 창 종류 키(서버 메뉴 이름) → Bukkit 종류. 상자 모양(통·엔더 상자·당나귀 등)은 구별할 수 없어 CHEST. */
    static InventoryType type(String key, int total) {
        String k = key.startsWith("minecraft:") ? key.substring(10) : key;
        return switch (k) {
            case "player" -> InventoryType.CRAFTING;
            case "ender_chest" -> InventoryType.ENDER_CHEST;
            case "dispenser" -> InventoryType.DISPENSER;
            case "hopper" -> InventoryType.HOPPER;
            case "furnace" -> InventoryType.FURNACE;
            case "blast_furnace" -> InventoryType.BLAST_FURNACE;
            case "smoker" -> InventoryType.SMOKER;
            case "crafting" -> InventoryType.WORKBENCH;
            case "enchantment" -> InventoryType.ENCHANTING;
            case "brewing_stand" -> InventoryType.BREWING;
            case "merchant" -> InventoryType.MERCHANT;
            case "anvil" -> InventoryType.ANVIL;
            case "smithing" -> InventoryType.SMITHING;
            case "beacon" -> InventoryType.BEACON;
            case "shulker_box" -> InventoryType.SHULKER_BOX;
            case "lectern" -> InventoryType.LECTERN;
            case "loom" -> InventoryType.LOOM;
            case "cartography" -> InventoryType.CARTOGRAPHY;
            case "grindstone" -> InventoryType.GRINDSTONE;
            case "stonecutter" -> InventoryType.STONECUTTER;
            case "crafter" -> InventoryType.CRAFTER;
            default -> InventoryType.CHEST;
        };
    }

    // ------------------------------------------------------------------ 클릭

    /** 창 밖(-999). */
    static final int OUTSIDE = -999;

    static boolean isDrag(String clickType) { return clickType.equals("quick_craft"); }

    static ClickType click(String type, int slot, int button) {
        return switch (type) {
            // CraftBukkit 은 창 밖(-999)도 LEFT/RIGHT 다(WINDOW_BORDER_* 를 내는 곳이 없다) — 창 밖인지는 InventoryAction(DROP_*_CURSOR)으로 갈린다
            case "pickup" -> button == 0 ? ClickType.LEFT : button == 1 ? ClickType.RIGHT : ClickType.UNKNOWN;
            case "quick_move" -> button == 0 ? ClickType.SHIFT_LEFT : button == 1 ? ClickType.SHIFT_RIGHT : ClickType.UNKNOWN;
            case "swap" -> button >= 0 && button < 9 ? ClickType.NUMBER_KEY : button == 40 ? ClickType.SWAP_OFFHAND : ClickType.UNKNOWN;
            case "clone" -> button == 0 || button == 2 ? ClickType.MIDDLE : ClickType.UNKNOWN;
            // 칸이 아닌 곳(음수)의 버리기는 CraftBukkit 이 LEFT(버튼 1 이면 RIGHT)·NOTHING 으로 둔다
            case "throw" -> slot < 0 ? (button == 1 ? ClickType.RIGHT : ClickType.LEFT)
                    : button == 0 ? ClickType.DROP : button == 1 ? ClickType.CONTROL_DROP : ClickType.UNKNOWN;
            case "pickup_all" -> ClickType.DOUBLE_CLICK;
            default -> ClickType.UNKNOWN;
        };
    }

    /**
     * CraftBukkit 의 InventoryAction 고르기. current = 클릭한 칸(창 밖이면 EMPTY), cursor = 커서, hotbar = SWAP 의 그 핫바·왼손 칸 아이템,
     * creative = 창조 모드(CLONE 은 창조에서만 복제), cursorTypeInView = 창(위·아래)에 커서와 같은 종류가 있는가(PICKUP_ALL 만 쓴다).
     */
    static InventoryAction action(String type, int slot, int button, ItemStack current, ItemStack cursor, ItemStack hotbar, boolean creative,
            boolean cursorTypeInView) {
        switch (type) {
            case "pickup" -> {
                if (button != 0 && button != 1) return InventoryAction.UNKNOWN;
                if (slot == OUTSIDE) {
                    if (cursor.isEmpty()) return InventoryAction.NOTHING;
                    return button == 0 ? InventoryAction.DROP_ALL_CURSOR : InventoryAction.DROP_ONE_CURSOR;
                }
                if (slot < 0) return InventoryAction.NOTHING;
                if (current.isEmpty()) {
                    if (cursor.isEmpty()) return InventoryAction.NOTHING;
                    return button == 0 ? InventoryAction.PLACE_ALL : InventoryAction.PLACE_ONE;
                }
                if (cursor.isEmpty()) return button == 0 ? InventoryAction.PICKUP_ALL : InventoryAction.PICKUP_HALF;
                if (current.isSimilar(cursor)) {
                    int max = maxStack(current);
                    int toPlace = button == 0 ? cursor.amount() : 1;
                    toPlace = Math.min(toPlace, max - current.amount());
                    toPlace = Math.min(toPlace, 64 - current.amount());   // 칸 최대(사용자·바닐라 용기 64)
                    if (toPlace == 1) return InventoryAction.PLACE_ONE;
                    if (toPlace == cursor.amount()) return InventoryAction.PLACE_ALL;
                    if (toPlace < 0) return toPlace != -1 ? InventoryAction.PICKUP_SOME : InventoryAction.PICKUP_ONE;
                    if (toPlace != 0) return InventoryAction.PLACE_SOME;
                    return InventoryAction.NOTHING;
                }
                return cursor.amount() <= 64 ? InventoryAction.SWAP_WITH_CURSOR : InventoryAction.NOTHING;
            }
            case "quick_move" -> {
                if (slot < 0) return InventoryAction.NOTHING;
                return current.isEmpty() ? InventoryAction.NOTHING : InventoryAction.MOVE_TO_OTHER_INVENTORY;
            }
            case "swap" -> {
                if (slot < 0 || !(button >= 0 && button < 9 || button == 40)) return InventoryAction.NOTHING;
                if (!current.isEmpty() || !hotbar.isEmpty()) return InventoryAction.HOTBAR_SWAP;
                return InventoryAction.NOTHING;
            }
            case "clone" -> {
                if (button != 0 && button != 2) return InventoryAction.UNKNOWN;
                if (slot < 0 || current.isEmpty() || !cursor.isEmpty() || !creative) return InventoryAction.NOTHING;
                return InventoryAction.CLONE_STACK;
            }
            case "throw" -> {
                if (slot < 0 || current.isEmpty()) return InventoryAction.NOTHING;
                return button == 0 ? InventoryAction.DROP_ONE_SLOT : button == 1 ? InventoryAction.DROP_ALL_SLOT : InventoryAction.NOTHING;
            }
            case "pickup_all" -> {
                return slot >= 0 && !cursor.isEmpty() && cursorTypeInView ? InventoryAction.COLLECT_TO_CURSOR : InventoryAction.NOTHING;
            }
            default -> {
                return InventoryAction.UNKNOWN;
            }
        }
    }

    /**
     * 결과 칸(제작 결과 등 — 놓을 수 없는 칸)의 InventoryAction. CraftBukkit 은 커서를 든 PICKUP 에서 칸이 받지 못하면(mayPlace=false)
     * 같은 아이템이고 합쳐 한 묶음에 들어갈 때만 PICKUP_ALL, 아니면 NOTHING 이다. 그 밖의 클릭은 보통 규칙.
     */
    static InventoryAction resultAction(String type, int slot, int button, ItemStack current, ItemStack cursor, ItemStack hotbar, boolean creative) {
        if (type.equals("pickup") && (button == 0 || button == 1) && slot >= 0 && !current.isEmpty() && !cursor.isEmpty()) {
            return current.isSimilar(cursor) && current.amount() + cursor.amount() <= maxStack(cursor) ? InventoryAction.PICKUP_ALL : InventoryAction.NOTHING;
        }
        // Paper: 숫자키는 단축 칸이 차 있으면 결과 칸이 받을 수 없어(mayPlace=false) NOTHING
        if (type.equals("swap") && slot >= 0 && !hotbar.isEmpty()) return InventoryAction.NOTHING;
        return action(type, slot, button, current, cursor, hotbar, creative, false);
    }

    static int maxStack(ItemStack s) { return CompatItems.copyOf(s).getMaxStackSize(); }

    /** 창 칸 번호 → SWAP 의 핫바·왼손 칸이 창에서 몇 번인지(플레이어 인벤토리 창이면 36..44·45, 다른 창은 위쪽 뒤 27..35, 왼손은 창에 없다). */
    static int hotbarRaw(String key, int total, int button) {
        int top = topSize(key, total);
        if (button == 40) return key.equals("minecraft:player") ? 45 : -1;
        return key.equals("minecraft:player") ? 36 + button : top + 27 + button;
    }

    // ------------------------------------------------------------------ 끌어 나누기

    /** 플레이어마다 진행 중인 끌어 나누기(연결 스레드 한 줄이라 플레이어 안에서는 차례대로 온다). */
    private static final Map<UUID, Drag> DRAGS = new ConcurrentHashMap<>();

    private static final class Drag {
        final int kind;   // 0 고르게(왼쪽), 1 하나씩(오른쪽), 2 가득(가운데·창조)
        final Set<Integer> slots = new LinkedHashSet<>();

        Drag(int kind) { this.kind = kind; }
    }

    /** 끝난 끌어 나누기: 칸 → 놓인 뒤 아이템, 남은 커서. */
    record DragResult(int kind, Map<Integer, ItemStack> placed, ItemStack newCursor, ItemStack oldCursor) {}

    /**
     * quick_craft 한 단계를 기록한다(바닐라 AbstractContainerMenu#doClick 의 단계 규칙). 마지막 단계에서 둘 이상의 칸이 모였으면 그 결과,
     * 아니면 null(한 칸이면 서버가 Paper 처럼 그 칸 PICKUP 클릭으로 다시 처리해 InventoryClickEvent 가 난다).
     */
    static DragResult dragStep(UUID player, int slot, int button, InventorySnapshot snap, ItemStack cursor, boolean creative) {
        int stage = button & 3;
        int kind = (button >> 2) & 3;
        switch (stage) {
            case 0 -> {
                if (kind == 2 && !creative || kind > 2) DRAGS.remove(player);
                else DRAGS.put(player, new Drag(kind));
                return null;
            }
            case 1 -> {
                Drag d = DRAGS.get(player);
                if (d == null || slot < 0 || slot >= snap.size()) return null;
                ItemStack in = snap.get(slot);
                boolean fits = in.isEmpty() || in.isSimilar(cursor) && in.amount() <= maxStack(cursor);
                if (!cursor.isEmpty() && fits && (d.kind == 2 || cursor.amount() > d.slots.size())) d.slots.add(slot);
                return null;
            }
            case 2 -> {
                Drag d = DRAGS.remove(player);
                if (d == null || d.slots.size() < 2 || cursor.isEmpty()) return null;
                int max = maxStack(cursor);
                int count = cursor.amount();
                Map<Integer, ItemStack> placed = new LinkedHashMap<>();
                for (int s : d.slots) {
                    ItemStack in = snap.get(s);
                    int have = in.isEmpty() ? 0 : in.amount();
                    int place = switch (d.kind) {
                        case 0 -> cursor.amount() / d.slots.size();
                        case 1 -> 1;
                        default -> max;
                    };
                    int total = Math.min(place + have, max);
                    count -= total - have;
                    placed.put(s, cursor.withAmount(total));
                }
                return new DragResult(d.kind, placed, count > 0 ? cursor.withAmount(count) : ItemStack.EMPTY, cursor);
            }
            default -> {
                DRAGS.remove(player);
                return null;
            }
        }
    }
}
