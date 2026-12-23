// 결과를 정하는 인벤토리 이벤트의 Bukkit 다리(H4 묶음 D): 제작 준비, 모루 준비, 마법 부여 제안·부여, 양조·양조 연료, 깔때기 옮기기.
// 규칙은 Mappings 와 같다 — 처리기가 바꾼 값은 Furnace 이벤트에 되쓰고(바뀌었을 때만), 전달 직전에는 앞선 Furnace 처리기의 값을 Bukkit 쪽에 맞춘다.
// Furnace 이벤트가 알리지 않는 값은 지어내지 않는다(UnsupportedFeature 또는 정직한 기본값).
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.enchantments.EnchantmentOffer;
import org.bukkit.event.inventory.InventoryType;
import org.domi.furnace.api.item.ItemStack;
import org.domi.furnace.api.world.BlockPos;

final class InventoryResultMappings {

    private InventoryResultMappings() {}

    /** 서버 레시피 표에서 키로 찾아 Bukkit 레시피로 바꾼다(시험은 레시피 데이터가 없는 서버라 바꿔 끼운다). */
    static java.util.function.Function<String, org.bukkit.inventory.Recipe> recipeLookup =
            id -> Compat.furnace().recipes().get(id).map(r -> CompatRecipes.toBukkit(id, r)).orElse(null);

    private static org.bukkit.inventory.Recipe bukkitRecipe(String id) { return recipeLookup.apply(id); }

    private static ItemStack furnace(org.bukkit.inventory.ItemStack b) { return CompatItems.toFurnace(b); }

    /** 빈 것은 null(Paper 의 인벤토리 읽기처럼). */
    private static org.bukkit.inventory.ItemStack bukkitOrNull(ItemStack f) { return f == null || f.isEmpty() ? null : CompatItems.copyOf(f); }

    /** 플레이어가 있는 월드의 블록. */
    private static org.bukkit.block.Block block(org.domi.furnace.api.entity.Player p, BlockPos pos) {
        return pos == null ? null : Compat.block(p.location().world(), pos);
    }

    static void register() {
        registerCraft();
        registerAnvil();
        registerAnvilDamaged();
        registerEnchant();
        registerBrew();
        registerMove();
        registerHopperSearch();
        registerPickup();
        registerCrafter();
    }

    // ------------------------------------------------------------------ 제작

    private static void registerCraft() {
        // Paper callPreCraftEvent: 결과 칸에 새 결과를 둔 CraftingInventory 로 부르고, 처리기 뒤 결과 칸 값을 쓴다
        EventBridge.reg(org.domi.furnace.api.event.inventory.PrepareItemCraftEvent.class, org.bukkit.event.inventory.PrepareItemCraftEvent.class,
                f -> {
                    var recipe = EventInventories.CompatRecipe.of(f.recipe(), f.result());
                    org.bukkit.craftbukkit.inventory.CraftInventoryView view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null,
                            new CompatInventories.Extras(recipe, true, f.result(), null, null));
                    if (!(view.getTopInventory() instanceof org.bukkit.craftbukkit.inventory.CraftInventoryCrafting c)) return null;   // 제작 창이 아니면(있을 수 없다) 건너뛴다
                    return new org.bukkit.event.inventory.PrepareItemCraftEvent(c, view, "minecraft:repair_item".equals(f.recipe()));
                },
                (f, b) -> {
                    ItemStack now = ((org.bukkit.craftbukkit.inventory.CraftInventoryCrafting) b.getInventory()).readSlot(0);
                    if (!now.equals(f.result())) f.setResult(now);
                }, (f, b) -> {
                    var c = (org.bukkit.craftbukkit.inventory.CraftInventoryCrafting) b.getInventory();
                    if (!c.readSlot(0).equals(f.result())) c.setResult(bukkitOrNull(f.result()));
                });
    }

    // Paper CrafterCraftEvent: 결과는 바꿀 수 있고 취소하면 만들지 않는다. 조합법을 Bukkit 것으로 못 바꾸면 건너뛴다
    private static void registerCrafter() {
        EventBridge.reg(org.domi.furnace.api.event.block.CrafterCraftEvent.class, org.bukkit.event.block.CrafterCraftEvent.class,
                f -> bukkitRecipe(f.recipeKey()) instanceof org.bukkit.inventory.CraftingRecipe recipe
                        ? new org.bukkit.event.block.CrafterCraftEvent(Compat.block(f.world(), f.pos()), recipe, CompatItems.copyOf(f.result())) : null,
                (f, b) -> { if (!furnace(b.getResult()).equals(f.result())) f.setResult(furnace(b.getResult())); },
                (f, b) -> { if (!furnace(b.getResult()).equals(f.result())) b.setResult(CompatItems.copyOf(f.result())); });
    }

    // ------------------------------------------------------------------ 모루

    private static EventInventories.AnvilState anvilState(org.bukkit.event.inventory.PrepareInventoryResultEvent b) {
        return ((org.bukkit.craftbukkit.inventory.CraftInventoryAnvil) b.getInventory()).furnaceState();
    }

    private static void registerAnvil() {
        // 숫돌·대장장이·석재 절단기·베틀·지도 제작대: 창 종류에 따라 Paper 가 만드는 이벤트 클래스를 고른다
        EventBridge.reg(org.domi.furnace.api.event.inventory.PrepareResultEvent.class, org.bukkit.event.inventory.PrepareInventoryResultEvent.class,
                f -> {
                    org.bukkit.inventory.InventoryView view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null,
                            new CompatInventories.Extras(null, false, null, null, null));
                    var result = bukkitOrNull(f.result());
                    var top = view.getTopInventory();
                    if (top.getType() == org.bukkit.event.inventory.InventoryType.GRINDSTONE) return new org.bukkit.event.inventory.PrepareGrindstoneEvent(view, result);
                    if (top.getType() == org.bukkit.event.inventory.InventoryType.SMITHING) return new org.bukkit.event.inventory.PrepareSmithingEvent(view, result);
                    return new com.destroystokyo.paper.event.inventory.PrepareResultEvent(view, result);
                },
                (f, b) -> {
                    ItemStack r = furnace(b.getResult());
                    if (!r.equals(f.result())) f.setResult(r);
                }, (f, b) -> {
                    if (!furnace(b.getResult()).equals(f.result())) b.setResult(bukkitOrNull(f.result()));
                });
        // Paper: PrepareAnvilEvent 는 PrepareInventoryResultEvent 의 처리기 목록을 쓴다. 결과는 이벤트 값, 비용은 AnvilView 값
        EventBridge.reg(org.domi.furnace.api.event.inventory.PrepareAnvilEvent.class, org.bukkit.event.inventory.PrepareInventoryResultEvent.class,
                f -> {
                    var st = new EventInventories.AnvilState(f.renameText(), f.repairCost(), f.maximumRepairCost());
                    org.bukkit.craftbukkit.inventory.CraftInventoryView view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null,
                            new CompatInventories.Extras(null, false, null, st, null));
                    if (!(view instanceof org.bukkit.craftbukkit.inventory.view.CraftAnvilView av)) return null;
                    return new org.bukkit.event.inventory.PrepareAnvilEvent(av, bukkitOrNull(f.result()));
                },
                (f, b) -> {
                    ItemStack r = furnace(b.getResult());
                    if (!r.equals(f.result())) f.setResult(r);
                    int cost = anvilState(b).repairCost;
                    if (cost != f.repairCost()) f.setRepairCost(cost);
                    int max = anvilState(b).maximumRepairCost;
                    if (max != f.maximumRepairCost()) f.setMaximumRepairCost(max);
                }, (f, b) -> {
                    if (!furnace(b.getResult()).equals(f.result())) b.setResult(bukkitOrNull(f.result()));
                    var st = anvilState(b);
                    if (st.repairCost != f.repairCost()) st.repairCost = f.repairCost();
                    if (st.maximumRepairCost != f.maximumRepairCost()) st.maximumRepairCost = f.maximumRepairCost();
                });
    }

    /** Paper AnvilDamagedEvent: 손상 뒤 모양을 되돌려 쓴다(취소는 다리가 알아서). */
    private static void registerAnvilDamaged() {
        EventBridge.reg(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.class, com.destroystokyo.paper.event.block.AnvilDamagedEvent.class,
                f -> {
                    var view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null);
                    org.bukkit.block.data.BlockData data = switch (f.damageState()) {
                        case FULL -> org.bukkit.Material.ANVIL.createBlockData();
                        case CHIPPED -> org.bukkit.Material.CHIPPED_ANVIL.createBlockData();
                        case DAMAGED -> org.bukkit.Material.DAMAGED_ANVIL.createBlockData();
                        case BROKEN -> null;
                    };
                    return new com.destroystokyo.paper.event.block.AnvilDamagedEvent(view, data);
                },
                (f, b) -> f.setDamageState(org.domi.furnace.api.event.inventory.AnvilDamagedEvent.DamageState.valueOf(b.getDamageState().name())),
                (f, b) -> b.setDamageState(com.destroystokyo.paper.event.block.AnvilDamagedEvent.DamageState.valueOf(f.damageState().name())));
    }

    // ------------------------------------------------------------------ 마법 부여

    private static EnchantmentOffer bukkitOffer(org.domi.furnace.api.inventory.EnchantmentOffer o) {
        if (o == null || o.enchantment() == null) return null;   // CraftBukkit: 단서가 없는 칸은 null
        Enchantment e = Enchantment.fromKey(o.enchantment());
        return e == null ? null : new EnchantmentOffer(e, o.level(), o.cost());
    }

    private static org.domi.furnace.api.inventory.EnchantmentOffer furnaceOffer(EnchantmentOffer b) {
        return b == null ? null : new org.domi.furnace.api.inventory.EnchantmentOffer(b.getEnchantment().getKey().toString(), b.getEnchantmentLevel(), b.getCost());
    }

    /** Furnace 마법 부여 맵 → Bukkit(Bukkit 이 모르는 키 — 데이터 팩 마법 부여 — 는 빠진다). */
    private static Map<Enchantment, Integer> bukkitEnchants(Map<String, Integer> m) {
        Map<Enchantment, Integer> out = new LinkedHashMap<>();
        for (var e : m.entrySet()) {
            Enchantment en = Enchantment.fromKey(e.getKey());
            if (en != null) out.put(en, e.getValue());
        }
        return out;
    }

    private static void registerEnchant() {
        EventBridge.reg(org.domi.furnace.api.event.inventory.PrepareItemEnchantEvent.class, org.bukkit.event.enchantment.PrepareItemEnchantEvent.class,
                f -> {
                    EnchantmentOffer[] offers = new EnchantmentOffer[3];
                    for (int i = 0; i < 3 && i < f.offers().size(); i++) offers[i] = bukkitOffer(f.offers().get(i));
                    org.bukkit.craftbukkit.inventory.CraftInventoryView view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null,
                            new CompatInventories.Extras(null, false, null, null, offers));
                    if (!(view instanceof org.bukkit.craftbukkit.inventory.view.CraftEnchantmentView ev)) return null;
                    return new org.bukkit.event.enchantment.PrepareItemEnchantEvent(Compat.player(f.player()), ev, block(f.player(), f.table()),
                            CompatItems.copyOf(f.item()), offers, f.bookshelves());
                },
                (f, b) -> {   // 바뀐 칸만 되쓴다 — 단서 없이 비용만 있던 Furnace 제안(Bukkit 에서 null)을 건드리지 않게
                    var offers = b.getOffers();
                    for (int i = 0; i < 3 && i < f.offers().size(); i++) {
                        if (!Objects.equals(offers[i], bukkitOffer(f.offers().get(i)))) f.offers().set(i, furnaceOffer(offers[i]));
                    }
                }, (f, b) -> {
                    var offers = b.getOffers();
                    for (int i = 0; i < 3 && i < f.offers().size(); i++) {
                        var want = bukkitOffer(f.offers().get(i));
                        if (!Objects.equals(offers[i], want)) offers[i] = want;
                    }
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.EnchantItemEvent.class, org.bukkit.event.enchantment.EnchantItemEvent.class,
                f -> {
                    org.bukkit.craftbukkit.inventory.CraftInventoryView view = CompatInventories.view(f.player(), f.inventory(), f.menu(), null);
                    Enchantment hint = f.enchantmentHint() == null ? null : Enchantment.fromKey(f.enchantmentHint());
                    return new org.bukkit.event.enchantment.EnchantItemEvent(Compat.player(f.player()), view, block(f.player(), f.table()),
                            CompatItems.copyOf(f.item()), f.expLevelCost(), bukkitEnchants(f.enchants()), hint, hint == null ? -1 : f.levelHint(),
                            f.whichButton());
                },
                (f, b) -> {
                    if (b.getExpLevelCost() != f.expLevelCost()) f.setExpLevelCost(b.getExpLevelCost());
                    var now = b.getEnchantsToAdd();
                    if (!now.equals(bukkitEnchants(f.enchants()))) {
                        // Bukkit 이 모르는 키(데이터 팩 마법 부여)는 남기고, 아는 키는 처리기의 맵으로 바꾼다
                        f.enchants().keySet().removeIf(k -> Enchantment.fromKey(k) != null);
                        for (var e : now.entrySet()) f.enchants().put(e.getKey().getKey().toString(), e.getValue());
                    }
                }, (f, b) -> {
                    if (b.getExpLevelCost() != f.expLevelCost() && f.expLevelCost() > 0) b.setExpLevelCost(f.expLevelCost());
                    var want = bukkitEnchants(f.enchants());
                    if (!b.getEnchantsToAdd().equals(want)) {
                        b.getEnchantsToAdd().clear();
                        b.getEnchantsToAdd().putAll(want);
                    }
                });
    }

    // ------------------------------------------------------------------ 양조

    private static org.bukkit.Location blockLocation(String world, BlockPos pos) {
        return new org.bukkit.Location(Compat.world(world), pos.x(), pos.y(), pos.z());
    }

    private static void registerBrew() {
        // Paper: getResults() 는 병 칸 0~2 에 들어갈 결과 목록(빈 것은 AIR) — 고친 목록이 그대로 칸에 들어간다
        EventBridge.reg(org.domi.furnace.api.event.inventory.BrewEvent.class, org.bukkit.event.inventory.BrewEvent.class,
                f -> {
                    var c = f.contents();
                    var inv = new org.bukkit.craftbukkit.inventory.CraftInventoryBrewer(SnapshotInventory.slots(c.type(), c.contents(), Math.max(5, c.size())), () -> null);
                    inv.locatedAt(blockLocation(f.world(), f.pos()));
                    List<org.bukkit.inventory.ItemStack> results = new ArrayList<>(3);
                    for (ItemStack s : f.results()) results.add(CompatItems.copyOf(s));
                    return new org.bukkit.event.inventory.BrewEvent(Compat.block(f.world(), f.pos()), inv, results, f.fuelLevel());
                },
                (f, b) -> {
                    List<ItemStack> now = new ArrayList<>(b.getResults().size());
                    for (var s : b.getResults()) now.add(furnace(s));
                    if (!now.equals(f.results())) {
                        f.results().clear();
                        f.results().addAll(now);
                    }
                }, (f, b) -> {
                    List<ItemStack> cur = new ArrayList<>(b.getResults().size());
                    for (var s : b.getResults()) cur.add(furnace(s));
                    if (!cur.equals(f.results())) {
                        b.getResults().clear();
                        for (ItemStack s : f.results()) b.getResults().add(CompatItems.copyOf(s));
                    }
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.BrewingStandFuelEvent.class, org.bukkit.event.inventory.BrewingStandFuelEvent.class,
                f -> new org.bukkit.event.inventory.BrewingStandFuelEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.fuel()), f.fuelPower()),
                (f, b) -> {
                    if (b.getFuelPower() != f.fuelPower()) f.setFuelPower(b.getFuelPower());
                    if (b.isConsuming() != f.isConsuming()) f.setConsuming(b.isConsuming());
                }, (f, b) -> {
                    if (b.getFuelPower() != f.fuelPower()) b.setFuelPower(f.fuelPower());
                    if (b.isConsuming() != f.isConsuming()) b.setConsuming(f.isConsuming());
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.FurnaceStartSmeltEvent.class, org.bukkit.event.inventory.FurnaceStartSmeltEvent.class,
                f -> {
                    var recipe = bukkitRecipe(f.recipeId());
                    if (!(recipe instanceof org.bukkit.inventory.CookingRecipe<?> cooking)) return null;
                    return new org.bukkit.event.inventory.FurnaceStartSmeltEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.source()), cooking, f.totalCookTime());
                },
                (f, b) -> { if (b.getTotalCookTime() != f.totalCookTime()) f.setTotalCookTime(b.getTotalCookTime()); },
                (f, b) -> { if (b.getTotalCookTime() != f.totalCookTime()) b.setTotalCookTime(f.totalCookTime()); });
        EventBridge.reg(org.domi.furnace.api.event.inventory.CampfireStartEvent.class, org.bukkit.event.block.CampfireStartEvent.class,
                f -> {
                    var recipe = bukkitRecipe(f.recipeId());
                    if (!(recipe instanceof org.bukkit.inventory.CampfireRecipe campfire)) return null;
                    var ev = new org.bukkit.event.block.CampfireStartEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.source()), campfire);
                    ev.setTotalCookTime(f.totalCookTime());
                    return ev;
                },
                (f, b) -> { if (b.getTotalCookTime() != f.totalCookTime()) f.setTotalCookTime(b.getTotalCookTime()); },
                (f, b) -> { if (b.getTotalCookTime() != f.totalCookTime()) b.setTotalCookTime(f.totalCookTime()); });
        EventBridge.reg(org.domi.furnace.api.event.entity.SheepDyeWoolEvent.class, org.bukkit.event.entity.SheepDyeWoolEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Sheep sheep
                        ? new org.bukkit.event.entity.SheepDyeWoolEvent(sheep, org.bukkit.DyeColor.getByWoolData((byte) f.color()), Compat.player(f.player()))
                        : null,
                (f, b) -> { if (b.getColor().getWoolData() != f.color()) f.setColor(b.getColor().getWoolData()); },
                (f, b) -> { if (b.getColor().getWoolData() != f.color()) b.setColor(org.bukkit.DyeColor.getByWoolData((byte) f.color())); });
        // Paper WitchConsumePotionEvent: 마신 물약이 오가고, 취소하거나 null 로 두면 효과를 받지 않는다
        EventBridge.reg(org.domi.furnace.api.event.entity.WitchConsumePotionEvent.class, com.destroystokyo.paper.event.entity.WitchConsumePotionEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Witch w
                        ? new com.destroystokyo.paper.event.entity.WitchConsumePotionEvent(w, f.potion() == null ? null : CompatItems.copyOf(f.potion())) : null,
                (f, b) -> {
                    var np = b.getPotion() == null ? null : CompatItems.toFurnace(b.getPotion());
                    if (!java.util.Objects.equals(np, f.potion())) f.potion(np);
                },
                (f, b) -> { if (f.potion() != null) b.setPotion(CompatItems.copyOf(f.potion())); else b.setPotion(null); });
        // Paper TurtleStartDiggingEvent·TurtleLayEggEvent: 알 개수는 1~4 로 오가고 1 미만이면 취소
        EventBridge.reg(org.domi.furnace.api.event.entity.TurtleStartDiggingEvent.class, com.destroystokyo.paper.event.entity.TurtleStartDiggingEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Turtle t
                        ? new com.destroystokyo.paper.event.entity.TurtleStartDiggingEvent(t, Compat.location(f.location())) : null,
                (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.entity.TurtleLayEggEvent.class, com.destroystokyo.paper.event.entity.TurtleLayEggEvent.class,
                f -> Compat.entity(f.entity()) instanceof org.bukkit.entity.Turtle t
                        ? new com.destroystokyo.paper.event.entity.TurtleLayEggEvent(t, Compat.location(f.location()), f.eggCount()) : null,
                (f, b) -> { if (b.getEggCount() != f.eggCount()) f.eggCount(b.getEggCount()); },
                (f, b) -> { if (b.getEggCount() != f.eggCount()) b.setEggCount(f.eggCount()); });
        // Paper CompostItemEvent(호퍼 등)·EntityCompostItemEvent(엔티티): 단계가 오를지(willRaiseLevel)를 오간다. Furnace 쪽 하위 이벤트가 기본 매핑에 또 잡히지 않게 거른다
        EventBridge.reg(org.domi.furnace.api.event.block.CompostItemEvent.class, io.papermc.paper.event.block.CompostItemEvent.class,
                f -> f instanceof org.domi.furnace.api.event.block.EntityCompostItemEvent ? null
                        : new io.papermc.paper.event.block.CompostItemEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()), f.willRaiseLevel()),
                (f, b) -> { if (b.willRaiseLevel() != f.willRaiseLevel()) f.setWillRaiseLevel(b.willRaiseLevel()); },
                (f, b) -> { if (b.willRaiseLevel() != f.willRaiseLevel()) b.setWillRaiseLevel(f.willRaiseLevel()); });
        EventBridge.reg(org.domi.furnace.api.event.block.EntityCompostItemEvent.class, io.papermc.paper.event.entity.EntityCompostItemEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    return e == null ? null : new io.papermc.paper.event.entity.EntityCompostItemEvent(e, Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.item()), f.willRaiseLevel());
                },
                (f, b) -> { if (b.willRaiseLevel() != f.willRaiseLevel()) f.setWillRaiseLevel(b.willRaiseLevel()); },
                (f, b) -> { if (b.willRaiseLevel() != f.willRaiseLevel()) b.setWillRaiseLevel(f.willRaiseLevel()); });
        EventBridge.reg(org.domi.furnace.api.event.block.BeaconActivatedEvent.class, io.papermc.paper.event.block.BeaconActivatedEvent.class,
                f -> new io.papermc.paper.event.block.BeaconActivatedEvent(Compat.block(f.world(), f.pos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BeaconDeactivatedEvent.class, io.papermc.paper.event.block.BeaconDeactivatedEvent.class,
                f -> new io.papermc.paper.event.block.BeaconDeactivatedEvent(Compat.block(f.world(), f.pos())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.block.BeaconEffectEvent.class, com.destroystokyo.paper.event.block.BeaconEffectEvent.class,
                f -> new com.destroystokyo.paper.event.block.BeaconEffectEvent(Compat.block(f.world(), f.pos()),
                        org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(f.effect()), Compat.player(f.player()), f.isPrimary()),
                (f, b) -> {
                    var e = b.getEffect();
                    var now = new org.domi.furnace.api.entity.MobEffect(e.getType().getKey().toString(), e.getDuration(), e.getAmplifier(), e.isAmbient(), e.hasParticles(), e.hasIcon());
                    if (!now.equals(f.effect())) f.setEffect(now);
                }, (f, b) -> {
                    var cur = org.bukkit.craftbukkit.entity.CraftLivingEntity.toBukkit(f.effect());
                    if (!cur.equals(b.getEffect())) b.setEffect(cur);
                });
        EventBridge.reg(org.domi.furnace.api.event.inventory.BrewingStartEvent.class, org.bukkit.event.block.BrewingStartEvent.class,
                f -> new org.bukkit.event.block.BrewingStartEvent(Compat.block(f.world(), f.pos()), CompatItems.copyOf(f.source()), f.brewingTime()),
                (f, b) -> {
                    if (b.getBrewingTime() != f.brewingTime()) f.setBrewingTime(b.getBrewingTime());
                    if (b.getRecipeBrewTime() != f.recipeBrewTime()) f.setRecipeBrewTime(b.getRecipeBrewTime());
                }, (f, b) -> {
                    if (b.getBrewingTime() != f.brewingTime()) b.setBrewingTime(f.brewingTime());
                    if (b.getRecipeBrewTime() != f.recipeBrewTime()) b.setRecipeBrewTime(f.recipeBrewTime());
                });
    }

    // ------------------------------------------------------------------ 깔때기 옮기기

    /** 용기 종류 키(블록 엔티티·엔티티 종류) → Bukkit 인벤토리 종류. */
    static InventoryType containerType(String key) {
        String k = key.startsWith("minecraft:") ? key.substring(10) : key;
        return switch (k) {
            case "hopper", "hopper_minecart" -> InventoryType.HOPPER;
            case "barrel" -> InventoryType.BARREL;
            case "shulker_box" -> InventoryType.SHULKER_BOX;
            case "furnace" -> InventoryType.FURNACE;
            case "blast_furnace" -> InventoryType.BLAST_FURNACE;
            case "smoker" -> InventoryType.SMOKER;
            case "brewing_stand" -> InventoryType.BREWING;
            case "dispenser" -> InventoryType.DISPENSER;
            case "dropper" -> InventoryType.DROPPER;
            case "crafter" -> InventoryType.CRAFTER;
            case "chiseled_bookshelf" -> InventoryType.CHISELED_BOOKSHELF;
            case "jukebox" -> InventoryType.JUKEBOX;
            case "decorated_pot" -> InventoryType.DECORATED_POT;
            case "composter" -> InventoryType.COMPOSTER;
            case "lectern" -> InventoryType.LECTERN;
            default -> InventoryType.CHEST;   // 상자·덫 상자·큰 상자·상자 수레 등
        };
    }

    /** 이벤트의 용기 사본. 블록이면 Paper 처럼 블록 좌표(모서리), 수레면 엔티티 위치. */
    private static org.bukkit.craftbukkit.inventory.CraftInventory container(org.domi.furnace.api.inventory.InventorySnapshot snap, org.domi.furnace.api.world.Location at) {
        InventoryType t = containerType(snap.type());
        boolean entity = snap.type().endsWith("_minecart");
        var w = Compat.world(at.world());
        var loc = entity ? new org.bukkit.Location(w, at.x(), at.y(), at.z())
                : new org.bukkit.Location(w, Math.floor(at.x()), Math.floor(at.y()), Math.floor(at.z()));
        var slots = SnapshotInventory.slots(snap.type(), snap.contents(), snap.size());
        if (t == InventoryType.BREWING) return new org.bukkit.craftbukkit.inventory.CraftInventoryBrewer(slots, () -> null).locatedAt(loc);
        var kind = BlockInventories.cookingKind(t);
        if (kind != null) return new org.bukkit.craftbukkit.inventory.CraftInventoryFurnace(slots, t, kind, () -> null).locatedAt(loc);
        return new org.bukkit.craftbukkit.inventory.CraftInventory(slots, t, () -> null).locatedAt(loc);
    }

    /**
     * "이 Bukkit 아이템 스택(이 번호일 때)의 Furnace 값이 이 Furnace 아이템과 같다"는 것을 마지막으로 확인한 결과(T-076).
     * 처리기마다 앞뒤로 도는 비교(종류 이름 찾기 + 구성 요소 깊은 비교)를, 스택이 안 바뀌었고 Furnace 쪽 아이템도 그대로면 생략한다.
     */
    private record Synced(org.bukkit.inventory.ItemStack bukkit, long stamp, ItemStack furnace) {}

    private static final org.domi.furnace.api.event.EventSlot<java.util.concurrent.atomic.AtomicReference<Synced>> MOVE_SYNC =
            new org.domi.furnace.api.event.EventSlot<>("InventoryMoveItem.synced");

    /**
     * 옛 비교 {@code furnace(b.getItem()).equals(f.item())} 와 같은 결과를 돌려준다. 확인된 같음을 (스택 객체, 변경 번호, Furnace 아이템 참조) 로 기억하고,
     * 셋이 모두 그대로면 다시 계산하지 않는다 — 스택은 모든 변경이 번호를 올리고 Furnace 아이템은 불변이라 값이 같다. 다르면 늘 값으로 비교한다.
     */
    static boolean moveItemMatches(org.domi.furnace.api.event.inventory.InventoryMoveItemEvent f, org.bukkit.event.inventory.InventoryMoveItemEvent b) {
        org.bukkit.inventory.ItemStack bukkit = b.getItem();
        ItemStack held = f.item();
        // 하위 클래스는 getAmount 등을 덮어써 값이 번호 밖에서 바뀔 수 있다 — 추적하지 않고 늘 값으로 비교
        long stamp = bukkit.getClass() == org.bukkit.inventory.ItemStack.class ? bukkit.changeStamp() : -1;
        if (stamp >= 0) {
            var cell = MOVE_SYNC.get(f);
            Synced last = cell == null ? null : cell.get();
            if (last != null && last.bukkit == bukkit && last.stamp == stamp && last.furnace == held) return true;
        }
        boolean same = furnace(bukkit).equals(held);
        if (same && stamp >= 0) {
            MOVE_SYNC.computeIfAbsent(f, e -> new java.util.concurrent.atomic.AtomicReference<>()).set(new Synced(bukkit, stamp, held));
        }
        return same;
    }

    private static void registerPickup() {
        // Bukkit InventoryPickupItemEvent: 깔때기 용기와 땅의 아이템. 취소하면 빨아들이지 않는다
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryPickupItemEvent.class, org.bukkit.event.inventory.InventoryPickupItemEvent.class,
                f -> Compat.entity(f.item()) instanceof org.bukkit.entity.Item it
                        ? new org.bukkit.event.inventory.InventoryPickupItemEvent(container(f.inventory(), f.location()), it) : null,
                (f, b) -> {});
    }

    /** setInventory: null 은 용기 없음, 플러그인이 만든 인벤토리는 그 칸을 용기로. 블록 인벤토리로 바꾸는 것은 아직 못 한다(찾은 용기를 그대로 쓴다). */
    private static void registerHopperSearch() {
        EventBridge.reg(org.domi.furnace.api.event.inventory.HopperInventorySearchEvent.class, org.bukkit.event.inventory.HopperInventorySearchEvent.class,
                f -> {
                    var at = new org.domi.furnace.api.world.Location(f.world(), f.searchPos().x(), f.searchPos().y(), f.searchPos().z());
                    return new org.bukkit.event.inventory.HopperInventorySearchEvent(f.found() == null ? null : container(f.found(), at),
                            org.bukkit.event.inventory.HopperInventorySearchEvent.ContainerType.valueOf(f.containerType().name()),
                            Compat.block(f.world(), f.hopper()), Compat.block(f.world(), f.searchPos()));
                },
                (f, b) -> {
                    var chosen = b.getInventory();
                    if (chosen == null) f.useNone();
                    else if (chosen instanceof org.bukkit.craftbukkit.inventory.CraftInventoryCustom custom) f.useMenu(custom.menu());
                });
    }

    private static void registerMove() {
        EventBridge.reg(org.domi.furnace.api.event.inventory.InventoryMoveItemEvent.class, org.bukkit.event.inventory.InventoryMoveItemEvent.class,
                f -> new org.bukkit.event.inventory.InventoryMoveItemEvent(container(f.source(), f.sourceLocation()), CompatItems.copyOf(f.item()),
                        container(f.destination(), f.destinationLocation()), f.initiatorIsSource()),
                (f, b) -> {
                    if (moveItemMatches(f, b)) return;
                    f.setItem(furnace(b.getItem()));
                }, (f, b) -> {
                    if (!moveItemMatches(f, b)) b.setItem(CompatItems.copyOf(f.item()));
                });
    }
}
