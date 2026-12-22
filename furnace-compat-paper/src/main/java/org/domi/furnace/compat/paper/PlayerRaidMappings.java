// 허기 소모·조합법 책·열매 따기·몹 담기·청크 보내기·모르는 엔티티·습격 이벤트 다리. Mappings.registerAll 에서 부른다.
package org.domi.furnace.compat.paper;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.NamespacedKey;
import org.bukkit.craftbukkit.CraftRaid;
import org.bukkit.entity.Player;
import org.bukkit.entity.Raider;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.domi.furnace.api.entity.Hand;

final class PlayerRaidMappings {

    private PlayerRaidMappings() {}

    static void register() {
        recipes();
        players();
        chunks();
        raids();
        EventBridge.reg(org.domi.furnace.api.event.server.ServerInternalErrorEvent.class, com.destroystokyo.paper.event.server.ServerExceptionEvent.class,
                f -> new com.destroystokyo.paper.event.server.ServerExceptionEvent(
                        new com.destroystokyo.paper.exception.ServerInternalException(f.message(), f.error())), (f, b) -> {});
    }

    private static EquipmentSlot hand(Hand h) { return h == Hand.OFF_HAND ? EquipmentSlot.OFF_HAND : EquipmentSlot.HAND; }

    static List<ItemStack> bukkit(List<org.domi.furnace.api.item.ItemStack> list) {
        var out = new ArrayList<ItemStack>(list.size());
        for (var s : list) if (s != null) out.add(CompatItems.copyOf(s));
        return out;
    }

    /** Bukkit 목록(안의 물건까지)이 달라졌을 때만 Furnace 목록을 갈아 끼운다. */
    static void store(List<org.domi.furnace.api.item.ItemStack> to, List<ItemStack> from) {
        var now = new ArrayList<org.domi.furnace.api.item.ItemStack>();
        for (var s : from) if (s != null) now.add(CompatItems.toFurnace(s));
        if (now.equals(to)) return;
        to.clear();
        to.addAll(now);
    }

    static void show(List<ItemStack> to, List<org.domi.furnace.api.item.ItemStack> from) {
        var now = bukkit(from);
        if (now.equals(to)) return;
        to.clear();
        to.addAll(now);
    }

    private static void recipes() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRecipeDiscoverEvent.class, org.bukkit.event.player.PlayerRecipeDiscoverEvent.class,
                f -> new org.bukkit.event.player.PlayerRecipeDiscoverEvent(Compat.player(f.player()), NamespacedKey.fromString(f.recipe())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent.class, com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerRecipeBookClickEvent(Compat.player(f.player()), NamespacedKey.fromString(f.recipe()), f.makeAll()),
                (f, b) -> {
                    f.recipe(b.getRecipe().toString());
                    f.makeAll(b.isMakeAll());
                },
                (f, b) -> {
                    b.setRecipe(NamespacedKey.fromString(f.recipe()));
                    b.setMakeAll(f.makeAll());
                });
        // Bukkit 의 낡은 같은 이름 이벤트. Paper 는 위 이벤트가 끝난 뒤(막히지 않았고 그 조합법이 있을 때만) 부른다. 여기서는 우선순위 순서로 섞여 불린다.
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRecipeBookClickEvent.class, org.bukkit.event.player.PlayerRecipeBookClickEvent.class,
                f -> {
                    var recipe = f.isCancelled() ? null : InventoryResultMappings.bukkitRecipe(f.recipe());
                    return recipe == null ? null : new org.bukkit.event.player.PlayerRecipeBookClickEvent(Compat.player(f.player()), recipe, f.makeAll());
                },
                (f, b) -> {
                    if (b.getRecipe() instanceof org.bukkit.Keyed k) f.recipe(k.getKey().toString());
                    f.makeAll(b.isShiftClick());
                },
                (f, b) -> {
                    if (b.getRecipe() instanceof org.bukkit.Keyed k && !k.getKey().toString().equals(f.recipe())) {
                        var recipe = InventoryResultMappings.bukkitRecipe(f.recipe());
                        if (recipe != null) b.setRecipe(recipe);
                    }
                    b.setShiftClick(f.makeAll());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerRecipeBookSettingsChangeEvent.class, org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.class,
                f -> new org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent(Compat.player(f.player()),
                        org.bukkit.event.player.PlayerRecipeBookSettingsChangeEvent.RecipeBookType.valueOf(f.book().name()), f.open(), f.filtering()), (f, b) -> {});
    }

    private static void players() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerExhaustionEvent.class, org.bukkit.event.entity.EntityExhaustionEvent.class,
                f -> new org.bukkit.event.entity.EntityExhaustionEvent(Compat.player(f.player()),
                        org.bukkit.event.entity.EntityExhaustionEvent.ExhaustionReason.valueOf(f.reason().name()), f.exhaustion()),
                (f, b) -> f.exhaustion(b.getExhaustion()), (f, b) -> b.setExhaustion(f.exhaustion()));
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerHarvestBlockEvent.class, org.bukkit.event.player.PlayerHarvestBlockEvent.class,
                f -> new org.bukkit.event.player.PlayerHarvestBlockEvent(Compat.player(f.player()), Compat.block(f.block().world(), f.block().pos()), hand(f.hand()), bukkit(f.items())),
                (f, b) -> store(f.items(), b.getItemsHarvested()), (f, b) -> show(b.getItemsHarvested(), f.items()));
        // 물고기는 하위 PlayerBucketFishEvent 로(처리기 목록은 하나)
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerBucketEntityEvent.class, org.bukkit.event.player.PlayerBucketEntityEvent.class,
                f -> {
                    var e = Compat.entity(f.entity());
                    var held = CompatItems.copyOf(f.originalBucket());
                    var filled = CompatItems.copyOf(f.entityBucket());
                    return e instanceof org.bukkit.entity.Fish fish ? new org.bukkit.event.player.PlayerBucketFishEvent(Compat.player(f.player()), fish, held, filled, hand(f.hand()))
                            : new org.bukkit.event.player.PlayerBucketEntityEvent(Compat.player(f.player()), e, held, filled, hand(f.hand()));
                },
                (f, b) -> {   // 바꾸는 길은 받은 스택을 그 자리에서 고치는 것뿐이다
                    var now = CompatItems.toFurnace(b.getEntityBucket());
                    if (!now.equals(f.entityBucket())) f.entityBucket(now);
                },
                (f, b) -> {
                    var now = CompatItems.copyOf(f.entityBucket());
                    var shown = b.getEntityBucket();
                    if (now.equals(shown)) return;
                    shown.setType(now.getType());
                    shown.setAmount(now.getAmount());
                    shown.setItemMeta(now.getItemMeta());
                });
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerUseUnknownEntityEvent.class, com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent.class,
                f -> new com.destroystokyo.paper.event.player.PlayerUseUnknownEntityEvent(Compat.player(f.player()), f.entityId(), f.attack(), hand(f.hand()),
                        f.clickedPosition() == null ? null : new org.bukkit.util.Vector(f.clickedPosition().x(), f.clickedPosition().y(), f.clickedPosition().z())), (f, b) -> {});
    }

    private static void chunks() {
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChunkLoadEvent.class, io.papermc.paper.event.packet.PlayerChunkLoadEvent.class,
                f -> new io.papermc.paper.event.packet.PlayerChunkLoadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), Compat.player(f.player())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.player.PlayerChunkUnloadEvent.class, io.papermc.paper.event.packet.PlayerChunkUnloadEvent.class,
                f -> new io.papermc.paper.event.packet.PlayerChunkUnloadEvent(new org.bukkit.craftbukkit.CraftChunk(f.world(), f.chunkX(), f.chunkZ()), Compat.player(f.player())), (f, b) -> {});
    }

    private static void raids() {
        EventBridge.reg(org.domi.furnace.api.event.world.RaidTriggerEvent.class, org.bukkit.event.raid.RaidTriggerEvent.class,
                f -> new org.bukkit.event.raid.RaidTriggerEvent(new CraftRaid(f.raid()), Compat.world(f.world()), Compat.player(f.player())), (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.RaidSpawnWaveEvent.class, org.bukkit.event.raid.RaidSpawnWaveEvent.class,
                f -> {
                    var raiders = new ArrayList<Raider>();
                    for (var e : f.raiders()) if (Compat.entity(e) instanceof Raider r) raiders.add(r);
                    return new org.bukkit.event.raid.RaidSpawnWaveEvent(new CraftRaid(f.raid()), Compat.world(f.world()),
                            f.leader() != null && Compat.entity(f.leader()) instanceof Raider r ? r : null, raiders);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.RaidFinishEvent.class, org.bukkit.event.raid.RaidFinishEvent.class,
                f -> {
                    var winners = new ArrayList<Player>();
                    for (var p : f.winners()) winners.add(Compat.player(p));
                    return new org.bukkit.event.raid.RaidFinishEvent(new CraftRaid(f.raid()), Compat.world(f.world()), winners);
                }, (f, b) -> {});
        EventBridge.reg(org.domi.furnace.api.event.world.RaidStopEvent.class, org.bukkit.event.raid.RaidStopEvent.class,
                f -> new org.bukkit.event.raid.RaidStopEvent(new CraftRaid(f.raid()), Compat.world(f.world()),
                        org.bukkit.event.raid.RaidStopEvent.Reason.valueOf(f.reason().name())), (f, b) -> {});
    }
}
