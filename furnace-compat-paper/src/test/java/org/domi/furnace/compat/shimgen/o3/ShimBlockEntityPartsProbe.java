package org.domi.furnace.compat.shimgen.o3;

import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.call;
import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.check;
import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.place;
import static org.domi.furnace.compat.shimgen.o3.ShimBlockEntityStateProbe.serverSave;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftLivingEntity;
import org.domi.furnace.compat.nms.NmsBlockEntityParts;

/** 블록 엔티티가 품은 객체(2026-12-22 2차, {@link NmsBlockEntityParts}): Paper 클래스의 몸통이 서버 값 위에서 도는가. {@link ShimBlockEntityStateProbe} 가 부른다. */
final class ShimBlockEntityPartsProbe {
    private ShimBlockEntityPartsProbe() {}

    static Object[][] parts(List<String> out, World w) {
        return new Object[][] {
                {"openers", (ShimBlockEntityStateProbe.Part) () -> openers(out, w)},
                {"lectern", (ShimBlockEntityStateProbe.Part) () -> lectern(out, w)},
                {"sculk", (ShimBlockEntityStateProbe.Part) () -> sculk(out, w)},
                {"entities", (ShimBlockEntityStateProbe.Part) () -> entities(out, w)},
                {"menus", (ShimBlockEntityStateProbe.Part) () -> menus(out, w)},
                {"values", (ShimBlockEntityStateProbe.Part) () -> values(out, w)},
                {"profiles", (ShimBlockEntityStateProbe.Part) () -> profiles(out)},
                {"release", (ShimBlockEntityStateProbe.Part) () -> release(out, w)},
        };
    }

    private static Object field(Object self, String name) throws Exception {
        var f = self.getClass().getDeclaredField(name);
        f.setAccessible(true);
        return f.get(self);
    }

    /** 부품을 쓴 블록 엔티티 보기가 버려지면 보기도 지워진다(손잡이가 보기를 붙들지 않는다). */
    static void release(List<String> out, World w) throws Exception {
        List<java.lang.ref.WeakReference<BlockEntity>> seen = new java.util.ArrayList<>();
        seen.add(used(w, Material.CHEST));
        place(w, Material.BARREL);   // 마지막에 놓은 것을 누가 잠깐 들고 있어도 상관없게
        for (int i = 0; i < 50 && seen.stream().anyMatch(r -> r.get() != null); i++) {
            System.gc();
            Thread.sleep(20);
        }
        for (int i = 0; i < seen.size(); i++) check(out, "view " + i + " with parts is collected", true, seen.get(i).get() == null);
    }

    private static java.lang.ref.WeakReference<BlockEntity> used(World w, Material m) throws Exception {
        BlockEntity be = place(w, m);
        call(NmsBlockEntityParts.chestOpeners(be), "getOpenerCount");
        NmsBlockEntityParts.lid(be);
        return new java.lang.ref.WeakReference<>(be);
    }

    static void openers(List<String> out, World w) throws Exception {
        for (Material m : new Material[] {Material.CHEST, Material.ENDER_CHEST, Material.BARREL}) {
            BlockEntity be = place(w, m);
            Object c = m == Material.CHEST ? NmsBlockEntityParts.chestOpeners(be) : m == Material.BARREL ? NmsBlockEntityParts.barrelOpeners(be) : NmsBlockEntityParts.enderChestOpeners(be);
            check(out, m + " closed", 0, call(c, "getOpenerCount"));
            var state = (org.bukkit.block.Lidded) w.getBlockAt(3, 120, 3).getState();
            state.open();
            state.close();
            org.domi.furnace.compat.nms.NmsBlockEntityFields.setNamed(be, "OpenersBlockEntity#openCount", 2);   // 서버가 센 수
            check(out, m + " sees the server count", 2, call(c, "getOpenerCount"));
            org.domi.furnace.compat.nms.NmsBlockEntityFields.setNamed(be, "OpenersBlockEntity#openCount", 0);
            if (m == Material.BARREL) continue;
            check(out, m + " lid event", true, call(be, "triggerEvent", 1, 1));
            check(out, m + " lid flag reaches the server", true, org.domi.furnace.compat.nms.NmsBlockEntityFields.named(be, "OpenersBlockEntity#lidOpen"));
            check(out, m + " openness stays zero on a server", 0f, call(be, "getOpenNess", 1f));
            check(out, m + " same lid object", true, NmsBlockEntityParts.lid(be) == NmsBlockEntityParts.lid(be));
        }
    }

    /** 독서대 불러오기: 책 태그의 쪽수로 쪽 번호를 자른다(쪽수를 못 읽으면 0 으로 잘려 드러난다). */
    static void lectern(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity be = place(w, Material.LECTERN);
        var book = new org.bukkit.inventory.ItemStack(Material.WRITTEN_BOOK);
        var meta = (org.bukkit.inventory.meta.BookMeta) book.getItemMeta();
        meta.setTitle("t");
        meta.setAuthor("a");
        meta.addPage("one", "two", "three");
        book.setItemMeta(meta);
        ((org.bukkit.block.Lectern) w.getBlockAt(3, 120, 3).getState()).getInventory().setItem(0, book);
        var saved = serverSave(be, level);
        saved.putInt("Page", 9);
        call(be, "load", saved);
        check(out, "page clamped to the book", 2, serverSave(be, level).getInt("Page"));
    }

    static void sculk(List<String> out, World w) throws Exception {
        for (Material m : new Material[] {Material.SCULK_SENSOR, Material.CALIBRATED_SCULK_SENSOR, Material.SCULK_SHRIEKER}) {
            BlockEntity be = place(w, m);
            var data = NmsBlockEntityParts.vibrationData(be);
            check(out, m + " same data", true, call(be, "getVibrationData") == data);
            data.setTravelTimeInTicks(7);
            check(out, m + " travel time", 7, org.domi.furnace.compat.nms.NmsBlockEntityFields.named(be, "Data#travelTimeInTicks"));
            check(out, m + " listener radius", m == Material.CALIBRATED_SCULK_SENSOR ? 16 : 8, call(call(be, "getListener"), "getListenerRadius"));
            check(out, m + " no vibration", null, data.getCurrentVibration());
        }
    }

    static void entities(List<String> out, World w) throws Exception {
        var cow = (CraftLivingEntity) w.spawnEntity(new Location(w, 4.5, 121, 4.5), org.bukkit.entity.EntityType.COW);
        BlockEntity conduit = place(w, Material.CONDUIT);
        check(out, "no target", null, NmsBlockEntityParts.conduitTarget(conduit));
        NmsBlockEntityParts.conduitTarget(conduit, cow.getHandle());
        check(out, "target", true, NmsBlockEntityParts.conduitTarget(conduit) == cow.getHandle());
        NmsBlockEntityParts.conduitTarget(conduit, null);
        check(out, "target cleared", null, NmsBlockEntityParts.conduitTarget(conduit));
        BlockEntity bell = place(w, Material.BELL);
        check(out, "bell has not gathered", null, NmsBlockEntityParts.bellNearby(bell));
        call(bell, "updateEntities");
        check(out, "bell gathered", true, NmsBlockEntityParts.bellNearby(bell).contains(cow.getHandle()));
        check(out, "taken off the list", true, NmsBlockEntityParts.bellNearby(bell).remove(cow.getHandle()));
        check(out, "a new look sees it", false, NmsBlockEntityParts.bellNearby(bell).contains(cow.getHandle()));
        cow.remove();
    }

    static void menus(List<String> out, World w) throws Exception {
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockEntity stand = place(w, Material.BREWING_STAND);
        NmsBlockEntityParts.brewingData(stand).set(0, 33);
        check(out, "brew time through the window numbers", 33, serverSave(stand, level).getInt("BrewTime"));
        check(out, "no ingredient", null, NmsBlockEntityParts.ingredient(stand));
        NmsBlockEntityParts.ingredient(stand, Items.NETHER_WART);
        check(out, "ingredient", true, NmsBlockEntityParts.ingredient(stand) == Items.NETHER_WART);
        NmsBlockEntityParts.lastPotionCount(stand, new boolean[] {true, false, true});
        check(out, "bottles", "[true, false, true]", java.util.Arrays.toString(NmsBlockEntityParts.lastPotionCount(stand)));

        check(out, "beacon levels", 0, NmsBlockEntityParts.beaconData(place(w, Material.BEACON)).get(0));

        BlockEntity lectern = place(w, Material.LECTERN);
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        org.domi.furnace.compat.nms.NmsBlockEntityItems.lectern(lectern, book);
        check(out, "book saved", "minecraft:written_book", serverSave(lectern, level).getCompound("Book").getString("id"));
        var access = NmsBlockEntityParts.lecternAccess(lectern);
        check(out, "book slot", true, access.getItem(0).is(Items.WRITTEN_BOOK));
        access.removeItem(0, 1);
        check(out, "empty book slot", true, access.getItem(0).isEmpty());
        check(out, "book taken", false, serverSave(lectern, level).contains("Book"));
        check(out, "lectern numbers", 0, NmsBlockEntityParts.lecternData(lectern).get(0));
    }

    static void values(List<String> out, World w) throws Exception {
        check(out, "hopper facing", Direction.DOWN, NmsBlockEntityParts.hopperFacing(place(w, Material.HOPPER)));
        check(out, "plain shulker", null, NmsBlockEntityParts.shulkerColor(place(w, Material.SHULKER_BOX)));
        check(out, "light blue shulker", DyeColor.LIGHT_BLUE, NmsBlockEntityParts.shulkerColor(place(w, Material.LIGHT_BLUE_SHULKER_BOX)));
        check(out, "shulker getColor", DyeColor.RED, call(place(w, Material.RED_SHULKER_BOX), "getColor"));
    }

    static void profiles(List<String> out) throws Exception {
        // 1.20.1: updateGameprofile — 프로필 캐시가 없는(오프라인) 서버는 묻지 않고 받은 프로필을 그대로 넘긴다
        var given = new com.mojang.authlib.GameProfile(new UUID(1, 2), "Steve");
        var got = new java.util.concurrent.CompletableFuture<com.mojang.authlib.GameProfile>();
        java.util.function.Consumer<com.mojang.authlib.GameProfile> sink = got::complete;
        try {
            net.minecraft.world.level.block.entity.SkullBlockEntity.class
                    .getMethod("updateGameprofile", com.mojang.authlib.GameProfile.class, java.util.function.Consumer.class).invoke(null, given, sink);
        } catch (java.lang.reflect.InvocationTargetException e) {
            out.add("updateGameprofile threw " + e.getCause());
            return;
        }
        check(out, "offline server does not ask", true, got.get(5, java.util.concurrent.TimeUnit.SECONDS) == given);
    }
}
