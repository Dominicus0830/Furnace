package org.domi.furnace.compat.shimgen.o3;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.api.GameVersion;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.data.DataPackManager;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.server.net.registry.RegistrySet;
import org.domi.furnace.server.world.Difficulty;
import org.domi.furnace.server.world.GameMode;
import org.domi.furnace.server.world.storage.LevelData;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 마법 부여대·베틀 목록 견주기(껍데기 로더 안). 바닐라 데이터 팩을 건 서버에서, 서버가 연 창의 {@code getEnchantmentList}(서버 구현으로 간다)와
 * 플러그인이 만든 창의 같은 메서드(Paper 몸통)를 씨앗·아이템·칸·비용마다 견준다.
 */
public final class ShimEnchantmentTableProbe {
    private ShimEnchantmentTableProbe() {}

    /** 다른 점 목록. 마지막 줄은 "cases=N nonEmpty=M". */
    public static List<String> run(String vanillaRoot) throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        DataPackManager packs = null;
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            Path world = Files.createTempDirectory("o3-enchant-table");
            packs = DataPackManager.start(Path.of(vanillaRoot), world,
                    LevelData.create("world", 1L, true, false, GameMode.SURVIVAL, false, Difficulty.EASY, List.of("vanilla"), List.of()),
                    RegistrySet.load("registries/" + GameVersion.RESOURCE_TAG + ".txt"), true, List.of("vanilla"), List.of());
            server.internals().dataPacks(packs);

            TestPlayer t = server.join("Enchanter");
            server.tick(3);
            CraftPlayer p = (CraftPlayer) Bukkit.getPlayer(t.uuid());
            ServerPlayer sp = p.getHandle();
            var at = p.getLocation().add(1, 0, 0);
            var spot = new org.domi.furnace.api.world.BlockPos(at.getBlockX(), at.getBlockY(), at.getBlockZ());
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.ENCHANTING_TABLE);
                return null;
            });
            server.tick(2);
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 1);
            });
            server.tick(3);
            // 창의 값 읽기·쓰기는 플레이어의 region 스레드에서(시험 서버는 시험 스레드가 막혀 있으면 틱이 돌지 않는다)
            int[] count = server.onRegion(spot, () -> {
            try {
            AbstractContainerMenu view = FieldRedirects.get$Player$containerMenu(sp);
            Object built = Class.forName("net.minecraft.world.inventory.EnchantmentMenu")
                    .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(99, sp.getInventory());

            var items = new net.minecraft.world.item.Item[] {Items.DIAMOND_SWORD, Items.BOOK, Items.BOW, Items.GOLDEN_CHESTPLATE, Items.FISHING_ROD};
            int cases = 0, nonEmpty = 0;
            for (int seed : new int[] {0, 1, 1234, -77, Integer.MAX_VALUE}) {
                setSeed(view, seed);
                setSeed(built, seed);
                for (var item : items) {
                    for (int slot = 0; slot < 3; slot++) {
                        for (int cost : new int[] {1, 8, 17, 30}) {
                            String server1 = list(view, new ItemStack(item, 1), slot, cost);
                            String paper = list(built, new ItemStack(item, 1), slot, cost);
                            cases++;
                            if (!paper.isEmpty()) nonEmpty++;
                            if (!server1.equals(paper) && out.size() < 20) {
                                out.add("seed=" + seed + " " + item + " slot=" + slot + " cost=" + cost + ": paper [" + paper + "] server [" + server1 + "]");
                            }
                        }
                    }
                }
            }
            return new int[] {cases, nonEmpty};
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            });
            // 베틀: 같은 자료로 무늬 목록을 서버 창과 Paper 몸통에서 견준다
            server.onRegion(spot, () -> {
                at.getBlock().setType(Material.LOOM);
                return null;
            });
            server.tick(2);
            p.closeInventory();
            server.tick(2);
            t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
                Types.writeVarInt(b, 0);
                b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
                Types.writeVarInt(b, 1);
                b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
                b.writeBoolean(false);
                Types.writeVarInt(b, 1);
            });
            server.tick(3);
            server.onRegion(spot, () -> {
                try {
                    AbstractContainerMenu loom = FieldRedirects.get$Player$containerMenu(sp);
                    Object paperLoom = Class.forName("net.minecraft.world.inventory.LoomMenu")
                            .getConstructor(int.class, net.minecraft.world.entity.player.Inventory.class).newInstance(98, sp.getInventory());
                    for (var item : new net.minecraft.world.item.Item[] {Items.AIR, Items.CREEPER_BANNER_PATTERN, Items.FLOWER_BANNER_PATTERN, Items.DIRT}) {
                        ItemStack stack = item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, 1);
                        String mine = patterns(loom, stack), theirs = patterns(paperLoom, stack);
                        if (!mine.equals(theirs)) out.add("loom " + item + ": paper [" + theirs + "] server [" + mine + "]");
                        if (item == Items.AIR && mine.length() < 20) out.add("loom patterns without an item are missing: [" + mine + "]");
                    }
                    loom.getSlot(0).set(new ItemStack(Items.WHITE_BANNER, 1));
                    loom.getSlot(1).set(new ItemStack(Items.RED_DYE, 1));
                    var listed = (List<?>) loom.getClass().getMethod("getSelectablePatterns").invoke(loom);
                    var setup = loom.getClass().getDeclaredMethod("setupResultSlot", net.minecraft.core.Holder.class);
                    setup.setAccessible(true);
                    setup.invoke(loom, listed.get(0));
                    if (loom.getSlot(3).getItem().isEmpty()) out.add("loom setupResultSlot gave no result");
                    return null;
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            });
            out.add("cases=" + count[0] + " nonEmpty=" + count[1]);
            t.close();
        } finally {
            if (packs != null) packs.close();
            server.close();
        }
        return out;
    }

    private static String patterns(Object menu, ItemStack stack) throws Exception {
        StringBuilder b = new StringBuilder();
        var m = menu.getClass().getDeclaredMethod("getSelectablePatterns", ItemStack.class);
        m.setAccessible(true);
        for (Object holder : (List<?>) m.invoke(menu, stack)) {
            Object key = ((java.util.Optional<?>) holder.getClass().getMethod("unwrapKey").invoke(holder)).orElseThrow();
            b.append(b.isEmpty() ? "" : ",").append(key.getClass().getMethod("location").invoke(key));
        }
        return b.toString();
    }

    /** 창의 네 번째 숫자 칸이 씨앗이다(1.20.1 에는 따로 쓰는 메서드가 없다). */
    private static void setSeed(Object menu, int seed) throws Exception {
        if (((AbstractContainerMenu) menu).furnaceServerView()) {
            menu.getClass().getMethod("setData", int.class, int.class).invoke(menu, 3, seed);
        } else {
            var f = menu.getClass().getDeclaredField("enchantmentSeed");
            f.setAccessible(true);
            ((net.minecraft.world.inventory.DataSlot) f.get(menu)).set(seed);
        }
    }

    private static String list(Object menu, ItemStack stack, int slot, int cost) throws Exception {
        var m = menu.getClass().getDeclaredMethod("getEnchantmentList", ItemStack.class, int.class, int.class);
        m.setAccessible(true);
        Object registry = Class.forName("net.minecraft.core.registries.BuiltInRegistries").getField("ENCHANTMENT").get(null);
        var keyOf = Class.forName("net.minecraft.core.Registry").getMethod("getKey", Object.class);
        StringBuilder b = new StringBuilder();
        for (Object e : (List<?>) m.invoke(menu, stack, slot, cost)) {
            var enchantment = (net.minecraft.world.item.enchantment.Enchantment) e.getClass().getField("enchantment").get(e);
            b.append(b.isEmpty() ? "" : ",").append(net.minecraft.core.registries.BuiltInRegistries.ENCHANTMENT.getKey(enchantment))
                    .append(':').append(e.getClass().getField("level").get(e));
        }
        return b.toString();
    }
}
