package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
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
        });
        server.tick(2);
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
        // 1.20.1 말 갑옷은 속성 수정자가 없고 HorseArmorItem.protection 만 든다(늑대 갑옷은 없다)
        for (var horse : Map.of("LEATHER_HORSE_ARMOR", 3, "IRON_HORSE_ARMOR", 5, "GOLDEN_HORSE_ARMOR", 7, "DIAMOND_HORSE_ARMOR", 11).entrySet()) {
            Object item = Items.class.getField(horse.getKey()).get(null);
            Object protection = call(item, "getProtection");
            if (!horse.getValue().equals(protection)) out.add(horse.getKey() + " protection: " + protection + " want " + horse.getValue());
        }
    }

    /** 1.20.1 ArmorItem.defaultModifiers: 이름 · 값 · ADDITION · 부위별 UUID, 그 칸에서만. */
    private static void armorPiece(String field, double armor, double toughness, double knockback, String slot, String piece, List<String> out) throws Exception {
        Object item = Items.class.getField(field).get(null);
        String uuid = Map.of("boots", "845db27c-c624-495f-8c9f-6020a9a58b6b", "leggings", "d8499b04-0e66-4726-ab29-64469d734e0d",
                "chestplate", "9f3d476d-c118-4544-8365-64846904b48e", "helmet", "2ad3f246-fee1-4e67-b886-69fd380bb150").get(piece);
        List<String> want = new ArrayList<>(List.of("attribute.name.generic.armor Armor modifier " + armor,
                "attribute.name.generic.armor_toughness Armor toughness " + toughness));
        if (knockback > 0) want.add("attribute.name.generic.knockback_resistance Armor knockback resistance " + (double) (float) knockback);
        want.replaceAll(s -> s + " ADDITION " + uuid);
        List<String> got = new ArrayList<>();
        for (EquipmentSlot s : EquipmentSlot.values()) {
            for (var entry : ((Item) item).getDefaultAttributeModifiers(s).entries()) {
                var modifier = entry.getValue();
                got.add(entry.getKey().getDescriptionId() + " " + modifier.getName() + " " + modifier.getAmount() + " "
                        + modifier.getOperation() + " " + modifier.getId());
                if (!s.name().equals(slot)) out.add(field + " modifier in wrong slot " + s);
            }
        }
        if (!got.equals(want)) out.add(field + " modifiers: " + got + " want " + want);
    }

    /** 울타리 가림 모양: 이음 16가지 모두의 상자 모음(기둥 + 이은 쪽 팔). */
    private static void fence(ServerPlayer sp, List<String> out) throws Exception {
        Object fence = Class.forName("net.minecraft.world.level.block.Blocks").getField("OAK_FENCE").get(null);
        var get = fence.getClass().getDeclaredMethod("getOcclusionShape", net.minecraft.world.level.block.state.BlockState.class,
                Class.forName("net.minecraft.world.level.BlockGetter"), BlockPos.class);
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
            for (Object box : (List<?>) call(get.invoke(fence, state, sp.level(), new BlockPos(0, 64, 0)), "toAabbs")) {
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
        int duration = (int) on(item, "getUseDuration", stack);   // 1.20.1 은 아이템만 받는다
        if (duration != 28) out.add("crossbow use duration: " + duration);
        int[] used = {4, 5, 12, 13, 0};
        boolean[][] want = {{false, false}, {true, false}, {true, false}, {true, true}, {false, false}};
        for (int i = 0; i < used.length; i++) {
            on(item, "onUseTick", sp.level(), sp, stack, duration - used[i]);
            boolean start = NmsCrossbowSounds.startSoundPlayed(item), mid = NmsCrossbowSounds.midLoadSoundPlayed(item);
            if (start != want[i][0] || mid != want[i][1]) out.add("crossbow after " + used[i] + " ticks: " + start + " " + mid);
        }
    }

    /** 머리 프로필 조회(1.20.1 updateGameprofile): 오프라인 서버에서는 이름만 든 값이 그 자리에서 그대로 넘어온다(세션 서버에 닿지 않는 갈래). */
    private static void skull(List<String> out) throws Exception {
        var profile = new com.mojang.authlib.GameProfile((java.util.UUID) null, "Nobody");
        for (var m : Class.forName("net.minecraft.world.level.block.entity.SkullBlockEntity").getDeclaredMethods()) {
            if (!m.getName().equals("updateGameprofile")) continue;
            m.setAccessible(true);
            var got = new Object[1];
            m.invoke(null, profile, (java.util.function.Consumer<Object>) v -> got[0] = v);
            if (got[0] != profile) out.add("skull profile: " + got[0]);
            return;
        }
        out.add("no updateGameprofile");
    }

    /** 점 ↔ 십자 바꾸기(Paper useWithoutItem). */
    private static void wire(ServerPlayer sp, BlockPos pos, List<String> out) throws Exception {
        Object wire = Class.forName("net.minecraft.world.level.block.Blocks").getField("REDSTONE_WIRE").get(null);
        var use = java.util.Arrays.stream(wire.getClass().getDeclaredMethods()).filter(m -> m.getName().equals("use")).findFirst().orElseThrow();   // 1.20.1 은 손도 받는다
        use.setAccessible(true);
        Object hit = null;
        for (var c : Class.forName("net.minecraft.world.phys.BlockHitResult").getConstructors()) {
            if (c.getParameterCount() != 4) continue;
            hit = c.newInstance(Class.forName("net.minecraft.world.phys.Vec3").getField("ZERO").get(null),
                    Class.forName("net.minecraft.core.Direction").getField("UP").get(null), pos, false);
        }
        for (String side : new String[] {"side", "none"}) {
            Object before = on(sp.level(), "getBlockState", pos);
            Object result = use.invoke(wire, before, sp.level(), pos, sp, Class.forName("net.minecraft.world.InteractionHand").getField("MAIN_HAND").get(null), hit);
            String after = String.valueOf(on(sp.level(), "getBlockState", pos));
            if (!"SUCCESS".equals(((Enum<?>) result).name()) || !after.contains("east=" + side + ",north=" + side + ",power=0,south=" + side + ",west=" + side)) {
                out.add("redstone toggle to " + side + ": " + result + " " + after);
            }
        }
    }

    /** 새 덩어리 하나의 저장 꼴(Paper SculkSpreader#save). */
    private static void sculk(ServerPlayer sp, BlockPos pos, List<String> out) throws Exception {
        Object be = on(sp.level(), "getBlockEntity", pos);
        Object spreader = call(call(be, "getListener"), "getSculkSpreader");
        on(spreader, "addCursors", new BlockPos(1, 64, 2), 100);
        String got = String.valueOf(on(be, "saveWithoutMetadata"));   // 1.20.1 은 레지스트리를 받지 않는다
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
            b.writeBoolean(false);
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
