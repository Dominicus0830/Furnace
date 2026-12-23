package org.domi.furnace.compat.paper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.Event;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryType;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.inventory.InventorySnapshot;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.Location;
import org.domi.furnace.compat.paper.fixtures.Jars;
import org.domi.furnace.compat.paper.fixtures.RecorderPlugin;
import org.domi.furnace.test.FurnaceTestServer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * H4 묶음 D: 결과를 정하는 인벤토리 이벤트(제작·모루·마법 부여·양조·깔때기)와 닫힌 까닭이 Bukkit 처리기에 Paper 모양으로 닿고,
 * 처리기가 바꾼 값이 Furnace 이벤트로 돌아오는지 — 헤드리스 서버의 버스에 Furnace 이벤트를 직접 발행해 본다.
 */
class InventoryResultEventsTest {

    @TempDir
    Path tmp;

    @BeforeEach
    void reset() { RecorderPlugin.reset(); }

    private Path recorderJar() throws Exception {
        return Jars.bukkit(tmp.resolve("recorder.jar"), """
                name: Recorder
                version: '1'
                main: org.domi.furnace.compat.paper.fixtures.RecorderPlugin
                api-version: '1.21'
                """, Map.of("config.yml", "a: 1\n"), RecorderPlugin.class);
    }

    /** 위쪽 칸 top 개 + 플레이어 인벤토리 36칸인 빈 창. */
    static InventorySnapshot window(String key, int top) {
        return new InventorySnapshot(key, Collections.nCopies(top + 36, ItemStack.EMPTY));
    }

    private static InventorySnapshot window(String key, int top, Map<Integer, ItemStack> items) {
        List<ItemStack> l = new ArrayList<>(Collections.nCopies(top + 36, ItemStack.EMPTY));
        items.forEach(l::set);
        return new InventorySnapshot(key, l);
    }

    private static ItemStack item(String type, int n) { return ItemStack.of(type).withAmount(n); }

    @SuppressWarnings("unchecked")
    private static <E extends Event> List<E> seen(Class<E> type) {
        List<E> out = new ArrayList<>();
        for (Event e : RecorderPlugin.SEEN) if (type.isInstance(e)) out.add((E) e);
        return out;
    }

    private interface Body {
        void run(FurnaceTestServer server, Player p) throws Exception;
    }

    private void withServer(Body body) throws Exception {
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).pluginJar(recorderJar()).start()) {
            var tp = server.join("Dana");
            server.tick(2);
            body.run(server, tp.player());
        }
    }

    @Test
    void craftItemEventReachesClickHandlersWithRecipeAndCraftingInventory() throws Exception {
        withServer((server, p) -> {
            var bus = server.api().events();
            var snap = window("minecraft:crafting", 10, Map.of(0, item("minecraft:oak_planks", 4), 1, item("minecraft:oak_log", 1)));
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("CraftItemEvent", e -> {
                var c = (org.bukkit.event.inventory.CraftItemEvent) e;
                log.add(((Keyed) c.getRecipe()).getKey() + "," + c.getRecipe().getResult().getType() + "," + c.getInventory().getResult().getType()
                        + "," + c.getInventory().getMatrix()[0].getType() + "," + c.getInventory().getMatrix().length + "," + c.getAction() + "," + c.getSlotType()
                        + "," + c.getView().getType());
                c.setCancelled(true);
            });
            var f = new org.domi.furnace.api.event.inventory.CraftItemEvent(p, snap, 0, 0, "pickup", ItemStack.EMPTY, "minecraft:oak_planks");
            bus.call(f);
            // Bukkit 에서 CraftItemEvent 는 InventoryClickEvent 처리기 목록으로 간다 — 클릭 처리기가 CraftItemEvent 를 받는다
            assertEquals(1, seen(org.bukkit.event.inventory.CraftItemEvent.class).size(), RecorderPlugin.SEEN.toString());
            assertEquals(List.of("minecraft:oak_planks,OAK_PLANKS,OAK_PLANKS,OAK_LOG,9,PICKUP_ALL,RESULT,WORKBENCH"), log);
            assertTrue(f.isCancelled(), "Bukkit 처리기의 취소가 Furnace 이벤트로 간다");

            // 결과 칸은 놓을 수 없다: 같은 아이템 커서는 합쳐 들어가면 PICKUP_ALL, 다른 아이템이면 NOTHING(CraftBukkit 규칙)
            RecorderPlugin.reset();
            List<InventoryAction> actions = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("CraftItemEvent", e -> actions.add(((org.bukkit.event.inventory.CraftItemEvent) e).getAction()));
            bus.call(new org.domi.furnace.api.event.inventory.CraftItemEvent(p, snap, 0, 0, "pickup", item("minecraft:oak_planks", 2), "minecraft:oak_planks"));
            bus.call(new org.domi.furnace.api.event.inventory.CraftItemEvent(p, snap, 0, 0, "pickup", item("minecraft:stone", 2), "minecraft:oak_planks"));
            bus.call(new org.domi.furnace.api.event.inventory.CraftItemEvent(p, snap, 0, 0, "quick_move", ItemStack.EMPTY, "minecraft:oak_planks"));
            assertEquals(List.of(InventoryAction.PICKUP_ALL, InventoryAction.NOTHING, InventoryAction.MOVE_TO_OTHER_INVENTORY), actions);

            // 레시피를 모르면 Paper 처럼 보통 InventoryClickEvent
            RecorderPlugin.reset();
            bus.call(new org.domi.furnace.api.event.inventory.CraftItemEvent(p, snap, 0, 0, "pickup", ItemStack.EMPTY, null));
            var clicks = seen(org.bukkit.event.inventory.InventoryClickEvent.class);
            assertEquals(1, clicks.size());
            assertFalse(clicks.get(0) instanceof org.bukkit.event.inventory.CraftItemEvent);
            assertTrue(clicks.get(0).getInventory() instanceof org.bukkit.inventory.CraftingInventory, "제작 창의 위쪽은 늘 CraftingInventory");
        });
    }

    @Test
    void prepareItemCraftResultIsWrittenBack() throws Exception {
        withServer((server, p) -> {
            var snap = window("minecraft:player", 5, Map.of(1, item("minecraft:oak_log", 1)));
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("PrepareItemCraftEvent", e -> {
                var c = (org.bukkit.event.inventory.PrepareItemCraftEvent) e;
                log.add(((Keyed) c.getRecipe()).getKey() + "," + c.isRepair() + "," + c.getInventory().getType() + "," + c.getInventory().getResult().getType()
                        + "," + c.getInventory().getMatrix().length);
                c.getInventory().setResult(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
                log.add("after=" + c.getInventory().getResult().getType());
                try {
                    c.getInventory().setMatrix(new org.bukkit.inventory.ItemStack[4]);
                    log.add("matrix=written");
                } catch (UnsupportedFeature u) {
                    log.add("matrix=unsupported");
                }
            });
            var f = new org.domi.furnace.api.event.inventory.PrepareItemCraftEvent(p, snap, "minecraft:oak_planks", item("minecraft:oak_planks", 4));
            server.api().events().call(f);
            assertEquals(List.of("minecraft:oak_planks,false,CRAFTING,OAK_PLANKS,4", "after=DIAMOND", "matrix=unsupported"), log);
            assertEquals(item("minecraft:diamond", 3), f.result(), "처리기가 둔 결과 칸이 Furnace 결과가 된다");

            log.clear();
            RecorderPlugin.ACTIONS.put("PrepareItemCraftEvent", e -> log.add("repair=" + ((org.bukkit.event.inventory.PrepareItemCraftEvent) e).isRepair()));
            var repair = new org.domi.furnace.api.event.inventory.PrepareItemCraftEvent(p, snap, "minecraft:repair_item", item("minecraft:wooden_sword", 1));
            server.api().events().call(repair);
            assertEquals(List.of("repair=true"), log);
            assertEquals(item("minecraft:wooden_sword", 1), repair.result(), "바꾸지 않으면 그대로");
        });
    }

    /** Server.craftItemResult(…, Player): Paper 처럼 PrepareItemCraftEvent 를 부르고(레시피가 없어도) 처리기가 둔 결과를 쓴다. */
    @Test
    void craftItemResultWithPlayerFiresPrepareItemCraftEvent() throws Exception {
        withServer((server, p) -> {
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("PrepareItemCraftEvent", e -> {
                var c = (org.bukkit.event.inventory.PrepareItemCraftEvent) e;
                log.add(c.getRecipe() + "," + c.isRepair() + "," + c.getInventory().getType() + "," + c.getInventory().getMatrix().length + ","
                        + c.getInventory().getMatrix()[0].getType() + "," + c.getView().getPlayer().getName());
                c.getInventory().setResult(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3));
            });
            var world = org.bukkit.Bukkit.getWorlds().get(0);
            var player = org.domi.furnace.compat.paper.Compat.player(p);
            var matrix = new org.bukkit.inventory.ItemStack[9];
            matrix[0] = new org.bukkit.inventory.ItemStack(Material.DIRT, 2);
            matrix[2] = new org.bukkit.inventory.ItemStack(Material.STICK);
            var result = org.bukkit.Bukkit.craftItemResult(matrix, world, (org.bukkit.entity.Player) player);
            assertEquals(1, log.size());
            assertTrue(log.get(0).startsWith("null,false,WORKBENCH,9,DIRT,"), log.get(0));
            assertEquals(new org.bukkit.inventory.ItemStack(Material.DIAMOND, 3), result.getResult());
            assertEquals(9, result.getResultingMatrix().length);
            // 맞는 레시피가 없으면 바닐라 getRemainingItemsFor 가 입력 칸 자신을 돌려줘서(같은 스택 객체) 1개짜리 칸만 비고 2개 칸은 그대로다 — Paper 바이트코드 그대로
            assertEquals(2, result.getResultingMatrix()[0].getAmount());
            assertTrue(result.getResultingMatrix()[2].getType().isAir());
            assertTrue(result.getResultingMatrix()[5].getType().isAir(), "빈 칸은 null 이 아니라 공기");
            assertEquals(2, matrix[0].getAmount(), "입력 배열은 건드리지 않는다");

            RecorderPlugin.ACTIONS.put("PrepareItemCraftEvent", e -> { });
            var none = org.bukkit.Bukkit.craftItemResult(matrix, world, (org.bukkit.entity.Player) player);
            assertTrue(none.getResult().getType().isAir());
            assertEquals(2, none.getResultingMatrix()[0].getAmount());
        });
    }

    @Test
    void prepareAnvilResultAndRepairCostAreWrittenBack() throws Exception {
        withServer((server, p) -> {
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("PrepareAnvilEvent", e -> {
                var a = (org.bukkit.event.inventory.PrepareAnvilEvent) e;
                var v = a.getView();
                log.add(a.getResult().getType() + "," + v.getRenameText() + "," + v.getRepairCost() + "," + v.getMaximumRepairCost() + ","
                        + a.getInventory().getFirstItem().getType() + "," + (v.getTopInventory() == a.getInventory()));
                a.setResult(null);
                v.setRepairCost(7);
                v.setMaximumRepairCost(99);
            });
            var snap = window("minecraft:anvil", 3, Map.of(0, item("minecraft:iron_sword", 1), 2, item("minecraft:iron_sword", 1)));
            var f = new org.domi.furnace.api.event.inventory.PrepareAnvilEvent(p, snap, item("minecraft:iron_sword", 1), 3, 40, "Blade");
            server.api().events().call(f);
            assertEquals(List.of("IRON_SWORD,Blade,3,40,IRON_SWORD,true"), log);
            assertTrue(f.result().isEmpty(), "setResult(null) 은 결과 칸을 비운다");
            assertEquals(7, f.repairCost());
            assertEquals(99, f.maximumRepairCost(), "setMaximumRepairCost 가 서버 이벤트로 돌아온다");
        });
    }

    @Test
    void prepareResultArrivesAsTheClassOfItsWindow() throws Exception {
        withServer((server, p) -> {
            List<String> log = new CopyOnWriteArrayList<>();
            java.util.function.Consumer<org.bukkit.event.Event> seen = e -> {
                var r = (org.bukkit.event.inventory.PrepareInventoryResultEvent) e;
                log.add(r.getClass().getSimpleName() + "," + r.getResult().getType());
                r.setResult(new org.bukkit.inventory.ItemStack(org.bukkit.Material.DIRT));
            };
            for (String n : List.of("PrepareGrindstoneEvent", "PrepareSmithingEvent", "PrepareResultEvent")) RecorderPlugin.ACTIONS.put(n, seen::accept);
            for (String[] w : new String[][] {{"minecraft:grindstone", "3"}, {"minecraft:smithing", "4"}, {"minecraft:stonecutter", "2"}}) {
                var f = new org.domi.furnace.api.event.inventory.PrepareResultEvent(p, window(w[0], Integer.parseInt(w[1]), Map.of()), item("minecraft:iron_sword", 1));
                server.api().events().call(f);
                assertEquals("minecraft:dirt", f.result().type(), w[0]);
            }
            assertEquals(List.of("PrepareGrindstoneEvent,IRON_SWORD", "PrepareSmithingEvent,IRON_SWORD", "PrepareResultEvent,IRON_SWORD"), log.stream().distinct().toList());
        });
    }

    @Test
    void enchantingOffersAndAppliedEnchantsAreWrittenBack() throws Exception {
        withServer((server, p) -> {
            var bp = new BlockPos(3, 64, 4);
            var snap = window("minecraft:enchantment", 2, Map.of(0, item("minecraft:diamond_sword", 1)));
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("PrepareItemEnchantEvent", e -> {
                var pe = (org.bukkit.event.enchantment.PrepareItemEnchantEvent) e;
                var o = pe.getOffers();
                log.add(o[0].getEnchantment().getKey() + ":" + o[0].getEnchantmentLevel() + ":" + o[0].getCost() + "," + o[1] + "," + o[2] + ","
                        + pe.getEnchantmentBonus() + "," + Arrays.toString(pe.getExpLevelCostsOffered()) + "," + (pe.getView().getOffers() == o) + ","
                        + pe.getEnchantBlock().getX() + "," + pe.getItem().getType());
                o[2] = new EnchantmentOffer(Enchantment.UNBREAKING, 2, 9);
            });
            var offers = new ArrayList<>(Arrays.asList(new org.domi.furnace.api.inventory.EnchantmentOffer("minecraft:sharpness", 1, 5),
                    new org.domi.furnace.api.inventory.EnchantmentOffer(null, 0, 8), null));
            var prep = new org.domi.furnace.api.event.inventory.PrepareItemEnchantEvent(p, snap, bp, item("minecraft:diamond_sword", 1), 15, offers);
            server.api().events().call(prep);
            assertEquals(List.of("minecraft:sharpness:1:5,null,null,15,[5, 0, 0],true,3,DIAMOND_SWORD"), log);
            assertEquals(new org.domi.furnace.api.inventory.EnchantmentOffer("minecraft:sharpness", 1, 5), prep.offers().get(0));
            assertEquals(new org.domi.furnace.api.inventory.EnchantmentOffer(null, 0, 8), prep.offers().get(1), "Bukkit 이 null 로 본 단서 없는 제안은 바꾸지 않는다");
            assertEquals(new org.domi.furnace.api.inventory.EnchantmentOffer("minecraft:unbreaking", 2, 9), prep.offers().get(2));

            log.clear();
            RecorderPlugin.ACTIONS.put("EnchantItemEvent", e -> {
                var ee = (org.bukkit.event.enchantment.EnchantItemEvent) e;
                log.add(ee.getEnchantmentHint().getKey() + ":" + ee.getLevelHint() + "," + ee.getEnchantsToAdd() + "," + ee.whichButton() + "," + ee.getExpLevelCost()
                        + "," + ee.getEnchanter().getName());
                try {
                    ee.setExpLevelCost(0);
                } catch (IllegalArgumentException ex) {
                    log.add(ex.getMessage());
                }
                ee.getEnchantsToAdd().put(Enchantment.UNBREAKING, 3);
                ee.setExpLevelCost(2);
            });
            Map<String, Integer> map = new LinkedHashMap<>();
            map.put("minecraft:sharpness", 1);
            map.put("custom:zap", 2);
            var ench = new org.domi.furnace.api.event.inventory.EnchantItemEvent(p, snap, bp, item("minecraft:diamond_sword", 1), 0, 1, map, "minecraft:sharpness", 1);
            server.api().events().call(ench);
            assertEquals(List.of("minecraft:sharpness:1,{Enchantment[minecraft:sharpness]=1},0,1,Dana", "The cost must be greater than 0!"), log);
            assertEquals(Map.of("minecraft:sharpness", 1, "custom:zap", 2, "minecraft:unbreaking", 3), ench.enchants(), "Bukkit 이 모르는 마법 부여는 남는다");
            assertEquals(2, ench.expLevelCost());
        });
    }

    @Test
    void brewResultsAndFuelAreWrittenBack() throws Exception {
        withServer((server, p) -> {
            String w = "minecraft:overworld";
            var bp = new BlockPos(5, 64, 6);
            var awkward = item("minecraft:potion", 1);
            var contents = new InventorySnapshot("minecraft:brewing_stand", List.of(awkward, awkward, ItemStack.EMPTY, item("minecraft:nether_wart", 2),
                    item("minecraft:blaze_powder", 1)));
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("BrewEvent", e -> {
                var b = (org.bukkit.event.inventory.BrewEvent) e;
                var c = b.getContents();
                var loc = c.getLocation();
                log.add(b.getResults().size() + "," + b.getResults().get(2).getType() + "," + c.getIngredient().getType() + "," + c.getFuel().getType() + ","
                        + c.getType() + "," + b.getFuelLevel() + "," + loc.getBlockX() + "/" + loc.getBlockY() + "/" + loc.getBlockZ() + "," + b.getBlock().getX());
                try {
                    c.setIngredient(null);
                    log.add("write=ok");
                } catch (UnsupportedFeature u) {
                    log.add("write=unsupported");
                }
                b.getResults().set(1, new org.bukkit.inventory.ItemStack(Material.DIAMOND));
            });
            var brew = new org.domi.furnace.api.event.inventory.BrewEvent(w, bp, contents, List.of(awkward, awkward, ItemStack.EMPTY), 9);
            server.api().events().call(brew);
            assertEquals(List.of("3,AIR,NETHER_WART,BLAZE_POWDER,BREWING,9,5/64/6,5", "write=unsupported"), log);
            assertEquals(List.of(awkward, item("minecraft:diamond", 1), ItemStack.EMPTY), brew.results());

            RecorderPlugin.ACTIONS.put("BrewingStandFuelEvent", e -> {
                var b = (org.bukkit.event.inventory.BrewingStandFuelEvent) e;
                b.setFuelPower(5);
                b.setConsuming(false);
            });
            var fuel = new org.domi.furnace.api.event.inventory.BrewingStandFuelEvent(w, bp, item("minecraft:blaze_powder", 1), 20);
            server.api().events().call(fuel);
            assertEquals(5, fuel.fuelPower());
            assertFalse(fuel.isConsuming());
        });
    }

    @Test
    void hopperMoveSeesBothContainersAndWritesTheItemBack() throws Exception {
        withServer((server, p) -> {
            String w = "minecraft:overworld";
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("InventoryMoveItemEvent", e -> {
                var m = (org.bukkit.event.inventory.InventoryMoveItemEvent) e;
                var src = m.getSource();
                var loc = src.getLocation();
                log.add(src.getType() + "," + src.getSize() + "," + src.getItem(0).getType() + "," + loc.getX() + "/" + loc.getY() + "/" + loc.getZ() + ","
                        + m.getDestination().getType() + "," + (m.getInitiator() == m.getDestination()) + "," + m.getItem().getType() + ","
                        + src.getHolder());
                try {
                    src.setItem(0, null);
                    log.add("write=ok");
                } catch (UnsupportedFeature u) {
                    log.add("write=unsupported");
                }
                m.setItem(new org.bukkit.inventory.ItemStack(Material.DIAMOND));
            });
            List<ItemStack> chest = new ArrayList<>(Collections.nCopies(27, ItemStack.EMPTY));
            chest.set(0, item("minecraft:stone", 3));
            var f = new org.domi.furnace.api.event.inventory.InventoryMoveItemEvent(new InventorySnapshot("minecraft:chest", chest), new Location(w, 1.5, 65.5, 2.5),
                    new InventorySnapshot("minecraft:hopper", Collections.nCopies(5, ItemStack.EMPTY)), new Location(w, 1.5, 64.5, 2.5),
                    item("minecraft:stone", 1), false);
            server.api().events().call(f);
            assertEquals(List.of("CHEST,27,STONE,1.0/65.0/2.0,HOPPER,true,STONE,null", "write=unsupported"), log);
            assertEquals(item("minecraft:diamond", 1), f.item());
            assertFalse(f.isCancelled());
        });
    }

    /**
     * T-033: 서버가 넘기는 게으른 스냅샷(LazyList)이면 Bukkit 용기 사본도 칸을 받을 때 복사하지 않는다 — 처리기가 읽은 칸만 변환된다.
     * 쓸 수 있는 칸에 쓰면 그때 사본을 만들어, 이벤트 스냅샷은 그대로다.
     */
    @Test
    void lazySnapshotsStayLazyThroughBukkitContainers() throws Exception {
        withServer((server, p) -> {
            String w = "minecraft:overworld";
            ItemStack[] chestSlots = new ItemStack[27];
            java.util.Arrays.fill(chestSlots, ItemStack.EMPTY);
            chestSlots[0] = item("minecraft:stone", 3);
            chestSlots[4] = item("minecraft:dirt", 2);
            var chest = org.domi.furnace.api.event.LazyList.of(chestSlots, s -> s);
            var hopper = org.domi.furnace.api.event.LazyList.of(Collections.nCopies(5, ItemStack.EMPTY).toArray(new ItemStack[0]), s -> s);
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("InventoryMoveItemEvent", e -> {
                var m = (org.bukkit.event.inventory.InventoryMoveItemEvent) e;
                log.add(m.getSource().getItem(0).getType() + "," + m.getSource().getSize() + "," + m.getDestination().getType());
            });
            var f = new org.domi.furnace.api.event.inventory.InventoryMoveItemEvent(new InventorySnapshot("minecraft:chest", chest), new Location(w, 1.5, 65.5, 2.5),
                    new InventorySnapshot("minecraft:hopper", hopper), new Location(w, 1.5, 64.5, 2.5), item("minecraft:stone", 1), false);
            server.api().events().call(f);
            assertEquals(List.of("STONE,27,HOPPER"), log);
            assertEquals(1, chest.resolvedCount(), "Bukkit 처리기가 읽은 칸 하나만 변환한다");
            assertEquals(0, hopper.resolvedCount());

            // 쓸 수 있는 칸: 처음 쓸 때 사본 — 이벤트 스냅샷은 바뀌지 않는다
            var inv = SnapshotInventory.of(InventoryType.CHEST, chest, 27, "minecraft:chest", i -> i == 4, null);
            inv.setItem(4, new org.bukkit.inventory.ItemStack(Material.DIAMOND, 5));
            assertEquals(Material.DIAMOND, inv.getItem(4).getType());
            assertEquals(5, inv.getItem(4).getAmount());
            assertEquals(Material.STONE, inv.getItem(0).getType());
            assertEquals(item("minecraft:dirt", 2), chest.get(4), "이벤트 스냅샷 원본은 그대로");
        });
    }

    @Test
    void closeReasonIsCarried() throws Exception {
        withServer((server, p) -> {
            server.api().events().call(new org.domi.furnace.api.event.inventory.InventoryCloseEvent(p, window("minecraft:generic_9x3", 27), null,
                    org.domi.furnace.api.event.inventory.InventoryCloseEvent.Reason.DEATH));
            var closes = seen(org.bukkit.event.inventory.InventoryCloseEvent.class);
            assertEquals(1, closes.size());
            assertEquals(org.bukkit.event.inventory.InventoryCloseEvent.Reason.DEATH, closes.get(0).getReason());
            assertEquals(InventoryType.CHEST, closes.get(0).getView().getType());
            assertNull(closes.get(0).getInventory().getLocation(), "블록을 모르는 창은 위치가 없다");
        });
    }

    @Test
    void resultSlotNumberKeyIsNothingWhenHotbarIsFull() {
        // Paper: 결과 칸은 아이템을 받을 수 없어(mayPlace=false) 단축 칸이 차 있으면 NOTHING, 비어 있으면 HOTBAR_SWAP
        var planks = item("minecraft:oak_planks", 4);
        assertEquals(InventoryAction.NOTHING, CompatInventories.resultAction("swap", 0, 0, planks, ItemStack.EMPTY, item("minecraft:stone", 1), false));
        assertEquals(InventoryAction.HOTBAR_SWAP, CompatInventories.resultAction("swap", 0, 0, planks, ItemStack.EMPTY, ItemStack.EMPTY, false));
    }

    @Test
    void smithItemEventReachesClickHandlersAndCancels() throws Exception {
        withServer((server, p) -> {
            var snap = window("minecraft:smithing", 4, Map.of(3, item("minecraft:netherite_sword", 1)));
            RecorderPlugin.ACTIONS.put("SmithItemEvent", e -> ((org.bukkit.event.inventory.SmithItemEvent) e).setCancelled(true));
            var f = new org.domi.furnace.api.event.inventory.SmithItemEvent(p, snap, 3, 0, "quick_move", ItemStack.EMPTY);
            server.api().events().call(f);
            var seen = seen(org.bukkit.event.inventory.SmithItemEvent.class);
            assertEquals(1, seen.size(), RecorderPlugin.SEEN.toString());
            assertEquals(InventoryAction.MOVE_TO_OTHER_INVENTORY, seen.get(0).getAction());
            assertTrue(f.isCancelled());
        });
    }

    @Test
    void furnaceExtractEventCarriesAmountAndWritesExperienceBack() throws Exception {
        withServer((server, p) -> {
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("FurnaceExtractEvent", e -> {
                var x = (org.bukkit.event.inventory.FurnaceExtractEvent) e;
                log.add(x.getPlayer().getName() + "," + x.getItemType() + "," + x.getItemAmount() + "," + x.getExpToDrop() + "," + x.getBlock().getY());
                x.setExpToDrop(9);
            });
            var f = new org.domi.furnace.api.event.inventory.FurnaceExtractEvent(p, p.world().name(), new org.domi.furnace.api.world.BlockPos(1, 2, 3),
                    item("minecraft:iron_ingot", 4), 4, 2);
            server.api().events().call(f);
            assertEquals(List.of("Dana,IRON_INGOT,4,2,2"), log);
            assertEquals(9, f.experience());
        });
    }

    @Test
    void inventoryCreativeEventCanReplaceAndDeny() throws Exception {
        withServer((server, p) -> {
            var snap = window("minecraft:player", 10);
            List<String> log = new CopyOnWriteArrayList<>();
            RecorderPlugin.ACTIONS.put("InventoryCreativeEvent", e -> {
                var c = (org.bukkit.event.inventory.InventoryCreativeEvent) e;
                log.add(c.getRawSlot() + "," + c.getSlotType() + "," + c.getCursor().getType() + "," + c.getClick());
                c.setCursor(new org.bukkit.inventory.ItemStack(Material.DIRT, 2));
                if (c.getRawSlot() < 0) c.setCancelled(true);
            });
            var placed = new org.domi.furnace.api.event.inventory.InventoryCreativeEvent(p, snap, 36, item("minecraft:stone", 1));
            server.api().events().call(placed);
            assertEquals(item("minecraft:dirt", 2), placed.item());
            assertFalse(placed.isCancelled());
            var dropped = new org.domi.furnace.api.event.inventory.InventoryCreativeEvent(p, snap, -1, item("minecraft:stone", 1));
            server.api().events().call(dropped);
            assertTrue(dropped.isCancelled());
            assertEquals(List.of("36,QUICKBAR,STONE,CREATIVE", "-999,OUTSIDE,STONE,CREATIVE"), log);
        });
    }
}
