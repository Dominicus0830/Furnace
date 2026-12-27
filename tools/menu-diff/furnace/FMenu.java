package org.domi.furnace.server.menu;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.entity.*;
import org.domi.furnace.server.data.ResourceId;
import org.domi.furnace.server.entity.*;
import org.domi.furnace.server.item.*;
import org.domi.furnace.server.loot.LootRegistries;
import org.domi.furnace.server.map.*;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.recipe.*;
import org.domi.furnace.server.trade.*;
import org.domi.furnace.server.world.BlockEntityContainer;

/** Furnace 쪽 창. */
public class FMenu implements Script.Side {
    final RecipeManager recipes;
    final LootRegistries loot;
    PlayerInventory inv;
    P player;
    AbstractContainerMenu menu;

    FMenu(RecipeManager r, LootRegistries l) { recipes = r; loot = l; }

    /** ConnectionHandler.ServerMenus 와 같은 규칙의 플레이어. */
    class P extends CraftingMenuTest.Player {
        int level = 1000;

        P(PlayerInventory inv) { super(inv, FMenu.this.recipes); }

        @Override public boolean hasRecipe(ResourceId id) { return true; }
        @Override public EquipSlot equipmentSlotFor(ItemStack s) { return EquipSlots.forItem(ItemContext.name("minecraft:item", s.itemId())); }
        @Override public boolean hasBindingCurse(ItemStack s) { return ItemTools.enchantmentLevel(s, "minecraft:binding_curse") > 0; }
        @Override public ItemStack addToInventory(ItemStack s) { return inv.add(s, false, ItemStackCodecs.maxStackSize(s), ItemTools.damage(s) > 0); }
        @Override public void placeItemBackInInventory(ItemStack s) {
            if (s.isEmpty()) return;
            ItemStack left = inv.placeBack(s, null);
            if (!left.isEmpty()) drop(left, false);
        }
        @Override public int experienceLevel() { return level; }
        @Override public void giveExperienceLevels(int n) { level += n; }
        @Override public int enchantmentSeed() { return 12345; }
        @Override public void onEnchantmentPerformed(int n) { level -= n; }
        @Override public LootRegistries lootRegistries() { return loot; }
        @Override public org.domi.furnace.server.loot.Enchantment enchantment(String id) { return loot.enchantment(id); }
        @Override public boolean enchantmentsCompatible(String a, String b) {
            var x = enchantment(a);
            var y = enchantment(b);
            return x == null || y == null || org.domi.furnace.server.loot.Enchantment.areCompatible(x, y, loot);
        }
        @Override public boolean enchantmentSupports(String e, ItemStack s) { return enchantment(e) == null || enchantment(e).supports(ItemTools.itemName(s), loot); }
        @Override public int enchantmentMinCost(String e, int l) { return enchantment(e) == null ? 0 : enchantment(e).minCost(l); }
    }

    public static void main(String[] a) throws Exception {
        var side = new FMenu(TestRecipes.manager(), org.domi.furnace.server.loot.VanillaChestLootTest.vanillaLoot().registries());
        var sched = new org.domi.furnace.server.sched.FurnaceSchedulerImpl(50_000_000L, 1);
        Path tmp = Files.createTempDirectory("menu-diff");
        var core = org.domi.furnace.server.TestServers.core(tmp, sched);
        TestRecipes.manager();
        var err = new Throwable[1];
        core.world().submitAtChunk(new org.domi.furnace.server.world.ChunkPos(0, 0), r -> {
            org.domi.furnace.server.world.MenuBlockContext.runIn(r, () -> {
                try (var out = new PrintStream(new BufferedOutputStream(new FileOutputStream(a[0])), false, "UTF-8")) {
                    Script.run(side, out, a[1], Long.parseLong(a[2]), Integer.parseInt(a[3]), Integer.parseInt(a[4]));
                } catch (Throwable t) { err[0] = t; }
            });
            return null;
        }).get();
        if (err[0] != null) err[0].printStackTrace();
        Runtime.getRuntime().halt(err[0] == null ? 0 : 1);
    }

    static int mapA;

    static ItemStack stack(String item, int count, String tag) {
        ItemStack s = TestRecipes.item(item, count);
        return tag == null ? s : s.withTag((NbtCompound) Snbt.parse(tag.replace("map:A", "map:" + mapA).replace("map:B", "map:" + (mapA + 1))));
    }

    static final BlockAccess HERE = new BlockAccess() {
        @Override public boolean stillBlock() { return true; }
        @Override public long gameTime() { return 0; }
        @Override public void playSound(String s) {}
        @Override public MapInfo mapInfo(ItemStack map) {
            var m = MapStore.of(map);
            return m == null ? null : new MapInfo(m.locked(), m.scale());
        }
    };

    static int state(String n) { return org.domi.furnace.server.block.B.defaultState("minecraft:" + n); }

    public int open(String m) {
        inv = new PlayerInventory();
        player = new P(inv);
        var im = new InventoryMenu(inv, player);
        var ic = im.inventoryContainer();
        int[] at = {0, 100, 0};
        var pos = new Pos(0, 100, 0);
        menu = switch (m) {
            case "inventory" -> im;
            case "crafting" -> new CraftingMenu(1, ic, player, at, () -> true);
            case "chest" -> ChestMenu.threeRows(1, ic, new BlockEntityContainer(org.domi.furnace.server.world.ChestBlockEntity.empty(0, 100, 0)), at, player);
            case "shulker" -> new ShulkerBoxMenu(1, ic, new BlockEntityContainer(new ShulkerBoxBlockEntity(pos, state("shulker_box"))), at, player);
            case "hopper" -> new HopperMenu(1, ic, new BlockEntityContainer(new HopperBlockEntity(pos, state("hopper"))), at, player);
            case "dispenser" -> new DispenserMenu(1, ic, new BlockEntityContainer(new DispenserBlockEntity(pos, state("dispenser"))), at, player);
            case "furnace" -> new FurnaceMenu("minecraft:furnace", 1, ic, new BlockEntityContainer(FurnaceBlockEntity.furnace(pos, state("furnace"))), at, player);
            case "brewing" -> new BrewingStandMenu(1, ic, new BlockEntityContainer(new BrewingStandBlockEntity(pos, state("brewing_stand"))), at);
            case "anvil" -> new AnvilMenu(1, ic, player, at, HERE);
            case "grindstone" -> new GrindstoneMenu(1, ic, player, at, HERE);
            case "smithing" -> new SmithingMenu(1, ic, player, at, HERE);
            case "cartography" -> {
                mapA = MapStore.nextId();
                MapStore.nextId();
                for (int i = 0; i < 2; i++) MapStore.put(mapA + i, MapData.createFresh(0, 0, (byte) i, true, false, "minecraft:overworld"));
                yield new CartographyMenu(1, ic, player, at, HERE);
            }
            case "stonecutter" -> new StonecutterMenu(1, ic, player, at, HERE);
            case "loom" -> new LoomMenu(1, ic, player, at, HERE);
            case "enchantment" -> new EnchantmentMenu(1, ic, player, at, HERE);
            case "beacon" -> new BeaconMenu(1, ic, new BeaconBlockEntity(pos, state("beacon")), at, HERE);
            case "merchant" -> new MerchantMenu(1, ic, player, trader());
            case "donkey" -> {
                var level = new org.domi.furnace.server.block.BlockPlacementTest.TestLevel();
                var d = new Donkey(level, level.nextEntityId());
                d.setTamed(true);
                d.setChestFromSlot(stack("chest", 1, null));
                yield new HorseInventoryMenu(1, ic, d.inventoryContainer(), d, d.inventoryColumns(), player);
            }
            default -> throw new IllegalArgumentException(m);
        };
        return menu.slots.size();
    }

    Merchant trader() {
        var t = new MerchantMenuTest.Fake();
        t.offers.add(offer("emerald", 3, null, "bread", 2, 8));
        t.offers.add(offer("emerald", 5, "paper", "book", 1, 3));
        t.offers.add(offer("wheat", 20, null, "emerald", 1, 16));
        t.offers.add(offer("paper", 10, null, "ender_pearl", 5, 100));
        t.offers.add(offer("emerald", 1, "diamond_sword", "shield", 1, 100));
        t.setTradingPlayer(player);
        return t;
    }

    static MerchantOffer offer(String a, int n, String b, String result, int count, int uses) {
        return new MerchantOffer(new ItemCost("minecraft:" + a, n), b == null ? Optional.empty() : Optional.of(new ItemCost("minecraft:" + b, 1)),
                stack(result, count, null), 0, uses, true, 0, 0, 0, 1);
    }

    public void give(int i, String item, int n, String tag) { inv.set(PlayerInventory.windowSlot(i), stack(item, n, tag)); }
    public void put(int slot, String item, int n, String tag) { menu.getSlot(slot).set(stack(item, n, tag)); }

    public void click(int slot, int button, String type) {
        menu.clicked(slot, button, ClickType.valueOf(type), player);
        menu.broadcastChanges();
    }

    public void button(int id) { if (menu.clickMenuButton(player, id)) menu.broadcastChanges(); }
    public void rename(String n) { ((AnvilMenu) menu).setItemName(n); }

    public void trade(int i) {
        ((MerchantMenu) menu).setSelectionHint(i);
        ((MerchantMenu) menu).tryMoveItems(i);
    }

    public void beacon(String a, String b) { ((BeaconMenu) menu).updateEffects(a == null ? null : "minecraft:" + a, b == null ? null : "minecraft:" + b); }

    public void recipe(String id, boolean all) {
        var key = ResourceId.parse(id);
        var r = recipes.recipe(key);
        if (r != null) new ServerPlaceRecipe((RecipeBookMenu) menu, player, inv, (c, g) -> {}).recipeClicked(new RecipeManager.CraftingEntry(key, r), all);
        menu.broadcastChanges();
    }

    public void close() { menu.removed(player); }

    static String text(ItemStack s) {
        if (s.isEmpty()) return "-";
        return ItemContext.name("minecraft:item", s.itemId()).substring(10) + "*" + s.count() + s.tag();
    }

    public String dump() {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < menu.slots.size(); i++) if (menu.slots.get(i).hasItem()) b.append(i).append('=').append(text(menu.slots.get(i).getItem())).append(' ');
        if (!(menu instanceof InventoryMenu)) for (int i = 36; i < 41; i++) if (!player.inventoryItem(i).isEmpty()) b.append('i').append(i).append('=').append(text(player.inventoryItem(i))).append(' ');
        b.append("cur=").append(text(menu.getCarried()));
        for (ItemStack s : player.dropped) b.append(" drop=").append(text(s));
        player.dropped.clear();
        return b.append(" lvl=").append(player.level).toString();
    }
}
