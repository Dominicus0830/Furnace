package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/** 플러그인처럼 Paper 모양 코드로 틱커를 얻어 부르고 서버 값이 바뀌는지 본다. 부르는 동안 서버 틱은 돌지 않는다(같은 region 작업 안). */
public final class ShimBlockEntityTickProbe {
    private ShimBlockEntityTickProbe() {}

    private static final BlockPos POS = new BlockPos(3, 120, 3);

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockComponentsProbe.check(out, what, expected, actual); }

    private static int color(Object egg, int layer) throws Exception {
        return (Integer) ShimBlockComponentsProbe.call(egg, "getColor", layer);
    }

    public static List<String> run() throws Exception {
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            World w = Bukkit.getWorlds().get(0);
            server.loadChunk(0, 0);
            server.onRegion(new org.domi.furnace.api.world.BlockPos(3, 120, 3), () -> {
                ShimBlockEntityStateProbe.part(out, "spawn eggs", () -> eggs(out));
                ShimBlockEntityStateProbe.part(out, "beacon", () -> beacon(out, w));
                ShimBlockEntityStateProbe.part(out, "trial spawner", () -> trialSpawner(out, w));
                return null;
            });
        } finally {
            server.close();
        }
        return out;
    }

    /** Paper {@code SpawnEggItem#getColor} = 생성자 인자. 바닐라 1.21.1 의 두 알을 적어 두고 모든 알은 Bukkit 쪽 값과 같은지 본다. */
    @SuppressWarnings("deprecation")
    static void eggs(List<String> out) throws Exception {
        SpawnEggItem allay = (SpawnEggItem) net.minecraft.world.item.Items.ALLAY_SPAWN_EGG;
        check(out, "allay background", 56063, color(allay, 0));
        check(out, "allay highlight", 44543, color(allay, 1));
        check(out, "allay other layer", 44543, color(allay, 2));
        int eggs = 0;
        for (net.minecraft.world.item.Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(item instanceof SpawnEggItem egg)) continue;
            eggs++;
            var type = org.bukkit.entity.EntityType.fromName(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(egg).getPath().replace("_spawn_egg", ""));
            for (int layer = 0; layer < 2; layer++) {
                var color = Bukkit.getUnsafe().getSpawnEggLayerColor(type, layer);
                check(out, type + " layer " + layer, color == null ? null : color.asRGB(), color(egg, layer));
            }
        }
        check(out, "egg count", true, eggs > 70);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static BlockEntityTicker ticker(ServerLevel level, BlockState state, BlockEntityType type) throws Exception {
        return (BlockEntityTicker) ShimBlockComponentsProbe.call(state.getBlock(), "getTicker", level, state, type);
    }

    /** 서버 신호기의 값(shim 객체의 필드는 서버 값으로 넘겨 읽는다). */
    private static Object lastCheckY(BlockEntity be) {
        return org.domi.furnace.compat.nms.NmsBlockEntityFields.named(be, "BeaconBlockEntity#lastCheckY");
    }

    /** 신호기: 틱 한 번은 바닐라처럼 광선을 10칸 훑는다(lastCheckY 가 10 오른다). */
    @SuppressWarnings("unchecked")
    static void beacon(List<String> out, World w) throws Exception {
        for (int y = 121; y <= 160; y++) w.getBlockAt(3, y, 3).setType(Material.RED_STAINED_GLASS);
        BlockEntity be = ShimBlockEntityStateProbe.place(w, Material.BEACON);
        ServerLevel level = ((CraftWorld) w).getHandle();
        BlockState state = level.getBlockState(POS);
        check(out, "wrong type", null, ticker(level, state, BlockEntityType.CHEST));
        var tick = ticker(level, state, BlockEntityType.BEACON);
        tick.tick(level, POS, state, be);
        check(out, "first scan", 129, lastCheckY(be));
        tick.tick(level, POS, state, be);
        check(out, "second scan", 139, lastCheckY(be));
        ShimBlockComponentsProbe.call(net.minecraft.world.level.block.entity.BeaconBlockEntity.class, "tick", level, POS, state, be);
        check(out, "direct tick", 149, lastCheckY(be));
        for (int y = 121; y <= 160; y++) w.getBlockAt(3, y, 3).setType(Material.AIR);
    }

    /** 시련 스포너: 나올 몹이 없는 채 기다리는 상태면 서버 틱 한 번이 비활성으로 돌린다(바닐라 TrialSpawnerState.tickAndGetNext). */
    @SuppressWarnings("unchecked")
    static void trialSpawner(List<String> out, World w) throws Exception {
        BlockEntity be = ShimBlockEntityStateProbe.place(w, Material.TRIAL_SPAWNER);
        w.getBlockAt(3, 120, 3).setBlockData(Bukkit.createBlockData("minecraft:trial_spawner[trial_spawner_state=waiting_for_players]"), false);
        ServerLevel level = ((CraftWorld) w).getHandle();
        be = level.getBlockEntity(POS);
        BlockState state = level.getBlockState(POS);
        check(out, "wrong type", null, ticker(level, state, BlockEntityType.CHEST));
        check(out, "before", true, w.getBlockAt(3, 120, 3).getBlockData().getAsString().contains("waiting_for_players"));
        ticker(level, state, BlockEntityType.TRIAL_SPAWNER).tick(level, POS, state, be);
        String after = w.getBlockAt(3, 120, 3).getBlockData().getAsString();
        check(out, "after " + after, true, after.contains("trial_spawner_state=inactive"));
    }
}
