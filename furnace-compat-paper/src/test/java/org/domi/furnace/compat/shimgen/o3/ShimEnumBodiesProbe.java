package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 상수마다 몸통이 있는 열거형(2026-12-22) — 전체 껍데기 쪽. {@link EnumBodiesShellTest} 가 전체 껍데기 로더에 올려 부른다. 전에는 상수가 열거형 자신의 객체라 상수별
 * 메서드가 던졌다. 기대값은 바닐라 1.21.1 바이트코드의 상수 몸통이다.
 */
public final class ShimEnumBodiesProbe {
    private ShimEnumBodiesProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    static Object constant(String type, String name) throws Exception {
        for (Object o : Class.forName(type).getEnumConstants()) if (((Enum<?>) o).name().equals(name)) return o;
        throw new IllegalStateException(type + "." + name);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            server.loadChunk(0, 0);
            ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ShimBlockEntityStateProbe.part(out, "shape", () -> shape(out));
            ShimBlockEntityStateProbe.part(out, "names", () -> names(out));
            ShimBlockEntityStateProbe.part(out, "biome", () -> biome(out));
            ShimBlockEntityStateProbe.part(out, "spread", () -> spread(out));
            ShimBlockEntityStateProbe.part(out, "tables", () -> tables(out));
            ShimBlockEntityStateProbe.part(out, "own state", () -> ownState(out));
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                ShimBlockEntityStateProbe.part(out, "support", () -> support(out, level));
                return null;
            });
        } finally {
            server.close();
        }
        return out;
    }

    /** 상수는 몸통 클래스의 객체이고 선언 클래스는 열거형이다. */
    static void shape(List<String> out) throws Exception {
        Object grant = constant("net.minecraft.server.commands.AdvancementCommands$Action", "GRANT");
        check(out, "body class", "net.minecraft.server.commands.AdvancementCommands$Action$1", grant.getClass().getName());
        check(out, "declaring class", Class.forName("net.minecraft.server.commands.AdvancementCommands$Action"), ((Enum<?>) grant).getDeclaringClass());
        check(out, "key", "commands.advancement.grant", call(grant, "getKey"));
        Object forward = constant("net.minecraft.core.AxisCycle", "FORWARD"), backward = constant("net.minecraft.core.AxisCycle", "BACKWARD");
        check(out, "forward", Direction.Axis.Y, call(forward, "cycle", Direction.Axis.X));
        check(out, "backward", Direction.Axis.Z, call(backward, "cycle", Direction.Axis.X));
        check(out, "inverse", backward, call(forward, "inverse"));
        check(out, "between", forward, call(Class.forName("net.minecraft.core.AxisCycle"), "between", Direction.Axis.X, Direction.Axis.Y));
    }

    static void names(List<String> out) throws Exception {
        String strategy = "net.minecraft.world.level.storage.loot.functions.CopyCustomDataFunction$MergeStrategy";
        List<String> names = new ArrayList<>();
        for (Object o : Class.forName(strategy).getEnumConstants()) names.add((String) call(o, "getSerializedName"));
        check(out, "merge strategies", List.of("replace", "append", "merge"), names);
    }

    static void biome(List<String> out) throws Exception {
        String grass = "net.minecraft.world.level.biome.BiomeSpecialEffects$GrassColorModifier";
        check(out, "no change", 0x123456, call(constant(grass, "NONE"), "modifyColor", 1.0, 2.0, 0x123456));
        check(out, "dark forest", ((0x123456 & 0xFEFEFE) + 0x28340A) >> 1, call(constant(grass, "DARK_FOREST"), "modifyColor", 1.0, 2.0, 0x123456));
        check(out, "plain temperature", 0.5F, call(constant("net.minecraft.world.level.biome.Biome$TemperatureModifier", "NONE"), "modifyTemperature", BlockPos.ZERO, 0.5F));
    }

    /** 번지는 이끼·스컬크의 세 갈래: 같은 칸, 옆 칸, 모서리를 돈 칸. */
    static void spread(List<String> out) throws Exception {
        String type = "net.minecraft.world.level.block.MultifaceSpreader$SpreadType";
        BlockPos at = new BlockPos(1, 2, 3);
        List<Object> got = new ArrayList<>();
        for (Object o : Class.forName(type).getEnumConstants()) {
            Object p = call(o, "getSpreadPos", at, Direction.EAST, Direction.DOWN);
            got.add(call(p, "pos") + "/" + call(p, "face"));
        }
        check(out, "spread positions", List.of(at + "/east", at.relative(Direction.EAST) + "/down", at.relative(Direction.EAST).relative(Direction.DOWN) + "/west"), got);
    }

    static Object field(String type, String name) throws Exception {
        var f = Class.forName(type).getDeclaredField(name);
        f.setAccessible(true);
        return f.get(null);
    }

    /** 바닐라가 부트스트랩에서 채우는 표: 퇴비 확률과 머리 종류. */
    @SuppressWarnings("unchecked")
    static void tables(List<String> out) throws Exception {
        var compost = (it.unimi.dsi.fastutil.objects.Object2FloatMap<Object>) field("net.minecraft.world.level.block.ComposterBlock", "COMPOSTABLES");
        check(out, "compost entries", 106, compost.size());
        check(out, "wheat", 0.65F, compost.getFloat(net.minecraft.world.item.Items.WHEAT));
        check(out, "stone", -1F, compost.getFloat(net.minecraft.world.item.Items.STONE));
        var skulls = (java.util.Map<String, Object>) field("net.minecraft.world.level.block.SkullBlock$Type", "TYPES");
        check(out, "skull by name", constant("net.minecraft.world.level.block.SkullBlock$Types", "PIGLIN"), skulls.get("piglin"));
        check(out, "skull types", 7, skulls.size());
        check(out, "varint length", 3, call(Class.forName("net.minecraft.network.VarInt"), "getByteSize", 20000));
    }

    /** 서버 상태와 무관한 자기 표를 가진 클래스: 넣은 것이 그대로 남는다. */
    static void ownState(List<String> out) throws Exception {
        Class<?> registry = Class.forName("net.minecraft.gametest.framework.GameTestRegistry");
        check(out, "no tests", 0, ((java.util.Collection<?>) call(registry, "getAllTestFunctions")).size());
        check(out, "no test class", false, call(registry, "isTestClass", "nothing"));
        check(out, "grass without a colour map", 0, call(Class.forName("net.minecraft.world.level.GrassColor"), "get", 0.5, 1.0));
        var armor = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_HELMET, 1);
        armor.setCount(3);
        var head = net.minecraft.world.entity.EquipmentSlot.HEAD;
        check(out, "armor slot takes one", 1, ((net.minecraft.world.item.ItemStack) call(head, "limit", armor)).getCount());
        check(out, "and leaves the rest", 2, armor.getCount());
        check(out, "hand keeps the stack", armor, call(net.minecraft.world.entity.EquipmentSlot.MAINHAND, "limit", armor));
    }

    static void support(List<String> out, ServerLevel level) throws Exception {
        String type = "net.minecraft.world.level.block.SupportType";
        BlockPos at = new BlockPos(3, 120, 3);
        Object full = constant(type, "FULL"), center = constant(type, "CENTER"), rigid = constant(type, "RIGID");
        var stone = Blocks.STONE.defaultBlockState();
        var rod = Blocks.END_ROD.defaultBlockState();
        var hopper = Blocks.HOPPER.defaultBlockState();
        check(out, "stone", List.of(true, true, true), answers(level, at, stone, full, center, rigid));
        check(out, "end rod top", List.of(false, true, false), answers(level, at, rod, full, center, rigid));
        check(out, "hopper top", List.of(false, false, true), answers(level, at, hopper, full, center, rigid));
    }

    private static List<Object> answers(ServerLevel level, BlockPos at, Object state, Object... types) throws Exception {
        List<Object> out = new ArrayList<>();
        for (Object t : types) out.add(call(t, "isSupporting", state, level, at, Direction.UP));
        return out;
    }
}
