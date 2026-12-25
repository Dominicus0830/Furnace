package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.get;
import static org.domi.furnace.compat.shimgen.o3.ShimDragonWitherProbe.set;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.domi.furnace.test.FurnaceTestServer;

/** 상자·깔때기 수레, 상자 배, 말의 필드(2026-12-22, docs/compat/entity-containers-2026-12-22.md) — 전체 껍데기 쪽({@link VehicleHorseShellTest}). */
public final class ShimVehicleHorseProbe {
    private static ServerLevel level;

    private ShimVehicleHorseProbe() {}

    private static Entity make(EntityType<?> type) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(4.5, 100.0, 4.5, 0.0F, 0.0F);
        return m;
    }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        try (FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).start()) {
            Bukkit.setServer(CraftServer.INSTANCE);
            CraftWorld world = (CraftWorld) Bukkit.getWorlds().get(0);
            level = world.getHandle();
            var fw = world.furnaceHandle();
            fw.loadChunkAsync(0, 0, true).get(60, TimeUnit.SECONDS);
            fw.scheduler(new org.domi.furnace.api.world.BlockPos(0, 100, 0)).submit(() -> {
                container(out, "chest minecart", EntityType.CHEST_MINECART, "AbstractMinecartContainer", 27);
                container(out, "hopper minecart", EntityType.HOPPER_MINECART, "AbstractMinecartContainer", 5);
                container(out, "chest boat", EntityType.OAK_CHEST_BOAT, "AbstractChestBoat", 27);
                boat(out);
                horse(out);
                return null;
            }).get(60, TimeUnit.SECONDS);
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    private static void container(List<String> out, String what, EntityType<?> type, String owner, int size) {
        Entity e = make(type);
        call(e, "setItem", 1, new ItemStack(Items.STONE, 3));   // 월드 밖에서 넣은 것도 따라 들어간다
        level.addFreshEntity(e, SpawnReason.CUSTOM);
        Inventory inv = ((InventoryHolder) e.getBukkitEntity()).getInventory();
        check(out, what + " size", size, call(e, "getContainerSize"));
        check(out, what + " slot written before spawning", 3, inv.getItem(1) == null ? null : inv.getItem(1).getAmount());
        // 읽은 스택은 칸에 묶여 있다
        ItemStack live = (ItemStack) call(e, "getItem", 1);
        live.setCount(7);
        check(out, what + " live stack", 7, inv.getItem(1).getAmount());
        ItemStack put = new ItemStack(Items.DIRT, 5);
        call(e, "setItem", 2, put);
        put.shrink(1);
        check(out, what + " the stack that was put is bound", 4, inv.getItem(2).getAmount());
        inv.setItem(1, new org.bukkit.inventory.ItemStack(Material.GOLD_INGOT, 2));
        live.setCount(60);
        check(out, what + " an old stack no longer writes", Material.GOLD_INGOT, inv.getItem(1).getType());
        check(out, what + " removeItem", 1, ((ItemStack) call(e, "removeItem", 1, 1)).getCount());
        check(out, what + " after removeItem", 1, inv.getItem(1).getAmount());
        check(out, what + " contents", size, ((List<?>) call(e, "getContents")).size());
        NonNullList<ItemStack> list = (NonNullList<ItemStack>) call(e, "getItemStacks");
        check(out, what + " one list", true, list == call(e, "getItemStacks"));
        // 한 칸 최대 개수
        call(e, "setMaxStackSize", 16);
        check(out, what + " max stack", 16, call(e, "getMaxStackSize"));
        call(e, "setItem", 3, new ItemStack(Items.STONE, 20));
        check(out, what + " max stack applies", 16, inv.getItem(3).getAmount());
        // 표: 값만 다룬다 — 칸은 건드리지 않는다
        Object table = org.bukkit.craftbukkit.CraftLootTable.bukkitToMinecraft(org.bukkit.loot.LootTables.SIMPLE_DUNGEON.getLootTable());
        call(e, "setContainerLootTable", table);
        check(out, what + " loot table", table, call(e, "getContainerLootTable"));
        check(out, what + " raw list keeps the items", 1, ((ItemStack) list.get(1)).getCount());
        call(e, "setContainerLootTable", new Object[] {null});
        check(out, what + " loot table cleared", null, call(e, "getContainerLootTable"));
        check(out, what + " no viewers", 0, ((List<?>) call(e, "getViewers")).size());
        call(e, "clearItemStacks");
        check(out, what + " cleared", true, inv.isEmpty());
        set(e, owner + "$itemStacks", NonNullList.withSize(size, new ItemStack(Items.STICK, 2)));
        check(out, what + " whole list written", 2, inv.getItem(size - 1).getAmount());
        call(e, "clearItemStacks");
        e.discard();
    }

    private static void boat(List<String> out) {
        Entity b = make(EntityType.OAK_BOAT);
        level.addFreshEntity(b, SpawnReason.CUSTOM);
        float[] paddles = (float[]) get(b, "AbstractBoat$paddlePositions");
        check(out, "paddles", true, paddles.length == 2 && paddles == get(b, "AbstractBoat$paddlePositions"));
        call(b, "setPaddleState", true, false);
        check(out, "nobody rows", 0.0F, call(b, "getRowingTime", 0, 1.0F));   // 바닐라 getPaddleState 는 조종하는 이가 있어야 참
        Entity pig = make(EntityType.PIG);
        level.addFreshEntity(pig, SpawnReason.CUSTOM);
        call(pig, "startRiding", b);
        paddles[0] = 1.5F;
        check(out, "rowing time", 1.5F, call(b, "getRowingTime", 0, 1.0F));
        check(out, "still paddle", 0.0F, call(b, "getRowingTime", 1, 1.0F));
        pig.discard();
        b.discard();
    }

    private static void horse(List<String> out) {
        AbstractHorse h = (AbstractHorse) make(EntityType.HORSE);
        level.addFreshEntity(h, SpawnReason.CUSTOM);
        var bukkit = (org.bukkit.entity.Horse) h.getBukkitEntity();
        UUID who = new UUID(5, 6);
        set(h, "AbstractHorse$owner", who);
        check(out, "owner", who, call(h, "getOwnerUUID"));
        check(out, "owner through Bukkit", who, bukkit.getOwnerUniqueId());
        set(h, "AbstractHorse$owner", null);
        check(out, "owner cleared", null, bukkit.getOwnerUniqueId());
        set(h, "AbstractHorse$mouthAnim", 1.0F);
        set(h, "AbstractHorse$mouthAnimO", 0.0F);
        check(out, "mouth", 0.5F, call(h, "getMouthAnim", 0.5F));
        set(h, "AbstractHorse$eatAnim", 1.0F);
        set(h, "AbstractHorse$eatAnimO", 0.5F);
        check(out, "eating", 0.75F, call(h, "getEatAnim", 0.5F));
        check(out, "not jumping", false, call(h, "isJumping"));
        call(h, "setIsJumping", true);
        check(out, "jumping", true, call(h, "isJumping"));
        ((net.minecraft.world.Container) call(h, "getBodyArmorAccess")).setItem(0, new ItemStack(Items.DIAMOND_HORSE_ARMOR));
        check(out, "body armour", Material.DIAMOND_HORSE_ARMOR, bukkit.getInventory().getArmor() == null ? null : bukkit.getInventory().getArmor().getType());
        h.discard();
        Entity s = make(EntityType.SKELETON_HORSE);
        level.addFreshEntity(s, SpawnReason.CUSTOM);
        call(s, "setTrap", true);
        check(out, "trap", true, ((org.bukkit.entity.SkeletonHorse) s.getBukkitEntity()).isTrapped());
        call(s, "setTrap", false);
        s.discard();
    }
}
