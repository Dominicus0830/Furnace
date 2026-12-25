package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Material;
import org.domi.furnace.compat.nms.NmsCrossbowSounds;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.server.net.io.Types;
import org.domi.furnace.test.FurnaceTestServer;
import org.domi.furnace.test.TestPlayer;

/**
 * 채운 메서드의 값을 Paper 1.21.1(133)과 견준다(껍데기 로더 안). 아래 기대값은 패치한 Paper 서버 jar 를 Bootstrap 한 뒤 같은 입력으로 뽑은 것이다(12-23).
 */
final class ShimPaperValueChecks {
    private ShimPaperValueChecks() {}

    static void check(FurnaceTestServer server, TestPlayer t, ServerPlayer sp, org.domi.furnace.api.world.BlockPos near, List<String> out) {
        var spot = new org.domi.furnace.api.world.BlockPos(near.x(), near.y(), near.z() + 3);
        var pos = new BlockPos(spot.x(), spot.y(), spot.z());
        var world = sp.getBukkitEntity().getWorld();
        run(server, spot, out, "values", () -> {
            armor(out);
            fence(sp, out);
            mirror(out);
            crossbow(sp, out);
            skull(out);
            if (!java.lang.reflect.Modifier.isAbstract(net.minecraft.world.item.trading.Merchant.class.getMethod("getCraftMerchant").getModifiers())) {
                out.add("Merchant#getCraftMerchant is not abstract (Paper is)");
            }
            world.getBlockAt(spot.x(), spot.y() - 1, spot.z()).setType(Material.STONE);
            world.getBlockAt(spot.x(), spot.y(), spot.z()).setType(Material.REDSTONE_WIRE);
            wire(sp, pos, out);
            world.getBlockAt(spot.x(), spot.y(), spot.z()).setType(Material.TRIAL_SPAWNER);
        });
        server.tick(2);
        run(server, spot, out, "trial spawner", () -> trialSpawner(sp, pos, out));
        run(server, spot, out, "sculk save", () -> world.getBlockAt(spot.x(), spot.y(), spot.z()).setType(Material.SCULK_CATALYST));
        server.tick(2);
        run(server, spot, out, "sculk save", () -> sculk(sp, pos, out));
        craftingLocation(server, t, sp, spot, out);
    }

    private interface Body {
        void run() throws Exception;
    }

    private static void run(FurnaceTestServer server, org.domi.furnace.api.world.BlockPos spot, List<String> out, String what, Body body) {
        server.onRegion(spot, () -> {
            try {
                body.run();
            } catch (Throwable e) {
                Throwable c = e instanceof java.lang.reflect.InvocationTargetException i ? i.getCause() : e;
                var w = new java.io.StringWriter();
                c.printStackTrace(new java.io.PrintWriter(w));
                out.add(what + ": " + w.toString().substring(0, Math.min(1500, w.getBuffer().length())));
            }
            return null;
        });
    }

    /** 모든 갑옷 아이템의 기본 속성(속성 · 값 · 연산 · 칸 · id). */
    private static void armor(List<String> out) throws Exception {
        String[] pieces = {"helmet", "chestplate", "leggings", "boots"};
        String[] slots = {"HEAD", "CHEST", "LEGS", "FEET"};
        // 재료: 투구·흉갑·각반·부츠 방어, 단단함, 밀침 저항
        Map<String, double[]> materials = Map.of("LEATHER", new double[] {1, 3, 2, 1, 0, 0}, "CHAINMAIL", new double[] {2, 5, 4, 1, 0, 0},
                "IRON", new double[] {2, 6, 5, 2, 0, 0}, "GOLDEN", new double[] {2, 5, 3, 1, 0, 0}, "DIAMOND", new double[] {3, 8, 6, 3, 2, 0},
                "NETHERITE", new double[] {3, 8, 6, 3, 3, 0.1F});
        for (var m : materials.entrySet()) {
            for (int i = 0; i < 4; i++) armorPiece(m.getKey() + "_" + pieces[i].toUpperCase(java.util.Locale.ROOT), m.getValue()[i], m.getValue()[4], m.getValue()[5], slots[i], pieces[i], out);
        }
        armorPiece("TURTLE_HELMET", 2, 0, 0, "HEAD", "helmet", out);
        armorPiece("WOLF_ARMOR", 11, 0, 0, "BODY", "body", out);
        armorPiece("LEATHER_HORSE_ARMOR", 3, 0, 0, "BODY", "body", out);
        armorPiece("IRON_HORSE_ARMOR", 5, 0, 0, "BODY", "body", out);
        armorPiece("GOLDEN_HORSE_ARMOR", 7, 0, 0, "BODY", "body", out);
        armorPiece("DIAMOND_HORSE_ARMOR", 11, 2, 0, "BODY", "body", out);
    }

    private static void armorPiece(String field, double armor, double toughness, double knockback, String slot, String piece, List<String> out) throws Exception {
        Object item = Items.class.getField(field).get(null);
        List<String> want = new ArrayList<>(List.of("armor " + armor, "armor_toughness " + toughness));
        if (knockback > 0) want.add("knockback_resistance " + knockback);
        want.replaceAll(s -> s + " ADD_VALUE " + slot + " armor." + piece);
        List<String> got = new ArrayList<>();
        Object type = Class.forName("net.minecraft.core.component.DataComponents").getField("ATTRIBUTE_MODIFIERS").get(null);
        for (Object e : (List<?>) call(on(call(item, "components"), "get", type), "modifiers")) {
            Object modifier = call(e, "modifier");
            Object key = ((java.util.Optional<?>) call(call(e, "attribute"), "unwrapKey")).orElseThrow();
            got.add(call(call(key, "location"), "getPath") + " " + call(modifier, "amount") + " " + call(modifier, "operation") + " "
                    + ((Enum<?>) call(e, "slot")).name() + " " + call(call(modifier, "id"), "getPath"));
        }
        if (!got.equals(want)) out.add(field + " modifiers: " + got + " want " + want);
    }

    /** 울타리 가림 모양: 이음 16가지 모두의 상자 모음(기둥 + 이은 쪽 팔). */
    private static void fence(ServerPlayer sp, List<String> out) throws Exception {
        Object fence = Class.forName("net.minecraft.world.level.block.Blocks").getField("OAK_FENCE").get(null);
        var get = fence.getClass().getDeclaredMethod("getOcclusionShape", net.minecraft.world.level.block.state.BlockState.class);
        get.setAccessible(true);
        String[] directions = {"north", "east", "south", "west"};
        double[][] arms = {{0.4375, 0.375, 0, 0.5625, 0.9375, 0.375}, {0.625, 0.375, 0.4375, 1, 0.9375, 0.5625},
                {0.4375, 0.375, 0.625, 0.5625, 0.9375, 1}, {0, 0.375, 0.4375, 0.375, 0.9375, 0.5625}};
        for (int mask = 0; mask < 16; mask++) {
            var state = (net.minecraft.world.level.block.state.BlockState) call(fence, "defaultBlockState");
            var want = new java.util.TreeSet<String>(List.of(java.util.Arrays.toString(new double[] {0.375, 0, 0.375, 0.625, 1, 0.625})));
            for (int d = 0; d < 4; d++) {
                if ((mask & (1 << d)) == 0) continue;
                state = with(state, directions[d], "true");
                want.add(java.util.Arrays.toString(arms[d]));
            }
            var got = new java.util.TreeSet<String>();
            for (Object box : (List<?>) call(get.invoke(fence, state), "toAabbs")) {
                double[] v = new double[6];
                String[] names = {"minX", "minY", "minZ", "maxX", "maxY", "maxZ"};
                for (int i = 0; i < 6; i++) v[i] = box.getClass().getField(names[i]).getDouble(box);
                got.add(java.util.Arrays.toString(v));
            }
            if (!got.equals(want)) out.add("fence occlusion " + mask + ": " + got + " want " + want);
        }
    }

    private static net.minecraft.world.level.block.state.BlockState with(net.minecraft.world.level.block.state.BlockState state, String name, String value) throws Exception {
        Object property = on(on(state.getBlock(), "getStateDefinition"), "getProperty", name);
        Object parsed = ((java.util.Optional<?>) on(property, "getValue", value)).orElseThrow();
        return (net.minecraft.world.level.block.state.BlockState) on(state, "setValue", property, parsed);
    }

    private static void mirror(List<String> out) throws Exception {
        for (String name : new String[] {"NONE", "LEFT_RIGHT", "FRONT_BACK"}) {
            Object m = Class.forName("net.minecraft.world.level.block.Mirror").getField(name).get(null);
            String symbol = String.valueOf(call(m, "symbol"));
            if (!symbol.contains("mirror." + name.toLowerCase(java.util.Locale.ROOT))) out.add("mirror " + name + " symbol: " + symbol);
        }
    }

    /** 장전 시간 25틱: 0.2 를 넘으면 시작, 0.5 를 넘으면 중간 소리를 한 번씩, 0.2 아래면 둘 다 되돌린다. */
    private static void crossbow(ServerPlayer sp, List<String> out) throws Exception {
        var item = (net.minecraft.world.item.CrossbowItem) Items.CROSSBOW;
        var stack = new ItemStack(Items.CROSSBOW);
        int duration = (int) on(item, "getUseDuration", stack, sp);
        if (duration != 28) out.add("crossbow use duration: " + duration);
        int[] used = {4, 5, 12, 13, 0};
        boolean[][] want = {{false, false}, {true, false}, {true, false}, {true, true}, {false, false}};
        for (int i = 0; i < used.length; i++) {
            on(item, "onUseTick", sp.level(), sp, stack, duration - used[i]);
            boolean start = NmsCrossbowSounds.startSoundPlayed(item), mid = NmsCrossbowSounds.midLoadSoundPlayed(item);
            if (start != want[i][0] || mid != want[i][1]) out.add("crossbow after " + used[i] + " ticks: " + start + " " + mid);
        }
    }

    /** 머리 프로필 조회: 캐시에 없는 값을 묻지 말라면 빈 값(세션 서버에 닿지 않는 갈래). */
    private static void skull(List<String> out) throws Exception {
        for (var m : Class.forName("net.minecraft.world.level.block.entity.SkullBlockEntity").getDeclaredMethods()) {
            if (!m.getName().equals("fetchProfileById")) continue;
            m.setAccessible(true);
            var future = (java.util.concurrent.CompletableFuture<?>) m.invoke(null, null, null, (java.util.function.BooleanSupplier) () -> true);
            Object got = future.get(10, java.util.concurrent.TimeUnit.SECONDS);
            if (!java.util.Optional.empty().equals(got)) out.add("skull profile: " + got);
            return;
        }
        out.add("no fetchProfileById");
    }

    /** 점 ↔ 십자 바꾸기(Paper useWithoutItem). */
    private static void wire(ServerPlayer sp, BlockPos pos, List<String> out) throws Exception {
        Object wire = Class.forName("net.minecraft.world.level.block.Blocks").getField("REDSTONE_WIRE").get(null);
        var use = java.util.Arrays.stream(wire.getClass().getDeclaredMethods()).filter(m -> m.getName().equals("useWithoutItem")).findFirst().orElseThrow();
        use.setAccessible(true);
        Object hit = null;
        for (var c : Class.forName("net.minecraft.world.phys.BlockHitResult").getConstructors()) {
            if (c.getParameterCount() != 4) continue;
            hit = c.newInstance(Class.forName("net.minecraft.world.phys.Vec3").getField("ZERO").get(null),
                    Class.forName("net.minecraft.core.Direction").getField("UP").get(null), pos, false);
        }
        Object success = Class.forName("net.minecraft.world.InteractionResult").getField("SUCCESS").get(null);
        for (String side : new String[] {"side", "none"}) {
            Object before = on(sp.level(), "getBlockState", pos);
            Object result = use.invoke(wire, before, sp.level(), pos, sp, hit);
            String after = String.valueOf(on(sp.level(), "getBlockState", pos));
            if (result != success || !after.contains("east=" + side + ",north=" + side + ",power=0,south=" + side + ",west=" + side)) {
                out.add("redstone toggle to " + side + ": " + result + " " + after);
            }
        }
    }

    /** Paper TrialSpawnerBlockEntity: 같은 입력을 loadAdditional 한 뒤의 저장 꼴(1.21.3 부터 불길한 설정이 보통 설정을 물려받지 않는다). */
    private static void trialSpawner(ServerPlayer sp, BlockPos pos, List<String> out) throws Exception {
        var parser = Class.forName("net.minecraft.nbt.TagParser").getMethod("parseTag", String.class);
        Object in = parser.invoke(null, "{normal_config:{simultaneous_mobs:3.0f,total_mobs:7.0f,spawn_range:5},ominous_config:{total_mobs:9.0f},"
                + "target_cooldown_length:1200,required_player_range:20,cooldown_ends_at:5L,total_mobs_spawned:2}");
        Object want = parser.invoke(null, "{cooldown_ends_at:5L,normal_config:{simultaneous_mobs:3.0f,spawn_range:5,total_mobs:7.0f},"
                + "ominous_config:{total_mobs:9.0f},required_player_range:20,target_cooldown_length:1200,total_mobs_spawned:2}");
        Object be = on(sp.level(), "getBlockEntity", pos);
        Object registries = call(sp.level(), "registryAccess");
        for (var m : be.getClass().getDeclaredMethods()) {
            if (m.getName().equals("loadAdditional")) {
                m.setAccessible(true);
                m.invoke(be, in, registries);
            }
        }
        Object got = on(be, "saveWithoutMetadata", registries);
        if (!want.equals(got)) out.add("trial spawner save: " + got + " want " + want);
    }

    /** 새 덩어리 하나의 저장 꼴(Paper SculkSpreader#save). */
    private static void sculk(ServerPlayer sp, BlockPos pos, List<String> out) throws Exception {
        Object be = on(sp.level(), "getBlockEntity", pos);
        Object spreader = call(call(be, "getListener"), "getSculkSpreader");
        on(spreader, "addCursors", new BlockPos(1, 64, 2), 100);
        String got = String.valueOf(on(be, "saveWithoutMetadata", call(sp.level(), "registryAccess")));
        if (!got.contains("cursors:[{charge:100,decay_delay:1,pos:[I;1,64,2],update_delay:0}]")) out.add("sculk save: " + got);
    }

    /** 제작 칸의 자리: 플러그인이 만든 창은 넘긴 access, 서버가 연 제작대 창은 그 블록. */
    private static void craftingLocation(FurnaceTestServer server, TestPlayer t, ServerPlayer sp, org.domi.furnace.api.world.BlockPos spot, List<String> out) {
        var world = sp.getBukkitEntity().getWorld();
        var pos = new BlockPos(spot.x(), spot.y(), spot.z());
        run(server, spot, out, "crafting location", () -> {
            var access = Class.forName("net.minecraft.world.inventory.ContainerLevelAccess").getMethod("create",
                    Class.forName("net.minecraft.world.level.Level"), BlockPos.class).invoke(null, sp.level(), pos);
            Object menu = java.util.Arrays.stream(Class.forName("net.minecraft.world.inventory.CraftingMenu").getConstructors())
                    .filter(c -> c.getParameterCount() == 3).findFirst().orElseThrow().newInstance(91, sp.getInventory(), access);
            Object grid = java.util.Arrays.stream(Class.forName("net.minecraft.world.inventory.TransientCraftingContainer").getConstructors())
                    .filter(c -> c.getParameterCount() == 3).findFirst().orElseThrow().newInstance(menu, 3, 3);
            at(call(grid, "getLocation"), pos, "plugin grid", out);
            world.getBlockAt(spot.x(), spot.y(), spot.z()).setType(Material.CRAFTING_TABLE);
        });
        server.tick(2);
        t.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM_ON, b -> {
            Types.writeVarInt(b, 0);
            b.writeLong(((long) (spot.x() & 0x3FFFFFF) << 38) | ((long) (spot.z() & 0x3FFFFFF) << 12) | (spot.y() & 0xFFF));
            Types.writeVarInt(b, 1);
            b.writeFloat(0.5F); b.writeFloat(1.0F); b.writeFloat(0.5F);
            b.writeBoolean(false); b.writeBoolean(false);
            Types.writeVarInt(b, 2);
        });
        server.tick(3);
        run(server, spot, out, "crafting window", () -> {
            Object menu = FieldRedirects.class.getMethod("get$Player$containerMenu", net.minecraft.world.entity.player.Player.class).invoke(null, sp);
            var read = java.util.Arrays.stream(FieldRedirects.class.getMethods()).filter(m -> m.getName().equals("get$CraftingMenu$access")).findFirst().orElseThrow();
            Object access = read.invoke(null, menu);
            at(call(access, "getLocation"), pos, "table window", out);
            if (access != read.invoke(null, menu)) out.add("crafting access is not the same object");
            sp.getBukkitEntity().closeInventory();
        });
    }

    private static void at(Object location, BlockPos pos, String what, List<String> out) {
        var l = (org.bukkit.Location) location;
        if (l == null || l.getBlockX() != pos.getX() || l.getBlockY() != pos.getY() || l.getBlockZ() != pos.getZ()) out.add(what + " location: " + l);
    }

    private static Object on(Object target, String name, Object... args) throws Exception {
        for (var m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != args.length) continue;
            try {
                return m.invoke(target, args);
            } catch (IllegalArgumentException otherOverload) {
                // 같은 이름·인자 수의 다른 것
            }
        }
        throw new NoSuchMethodException(name);
    }

    private static Object call(Object target, String name) throws Exception {
        var m = target.getClass().getMethod(name);
        m.setAccessible(true);
        return m.invoke(target);
    }
}
