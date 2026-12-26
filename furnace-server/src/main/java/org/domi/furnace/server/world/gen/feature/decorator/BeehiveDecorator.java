package org.domi.furnace.server.world.gen.feature.decorator;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.SplittableRandom;
import org.domi.furnace.server.world.gen.feature.BlockPos;
import org.domi.furnace.server.world.gen.feature.FeatureWorldView;
import org.domi.furnace.server.world.gen.feature.TreeFeature;

@org.domi.furnace.server.VanillaPort("net.minecraft.world.level.levelgen.feature.treedecorators.BeehiveDecorator")
public record BeehiveDecorator(float probability) implements TreeDecorator {
    // vanilla WORLDGEN_FACING = SOUTH, SPAWN_DIRECTIONS = HORIZONTAL(NORTH,EAST,SOUTH,WEST)에서 SOUTH의
    // opposite(NORTH)를 뺀 나머지.
    private static final TreeFeature.Direction[] SPAWN_DIRECTIONS = {
        TreeFeature.Direction.EAST, TreeFeature.Direction.SOUTH, TreeFeature.Direction.WEST
    };

    @Override
    public void place(Context context) {
        List<BlockPos> logs = context.logs();
        List<BlockPos> leaves = context.leaves();
        if (logs.isEmpty()) return;
        if (context.random().nextFloat() >= probability) return;

        int y = !leaves.isEmpty()
            ? Math.max(leaves.get(0).y() - 1, logs.get(0).y() + 1)
            : Math.min(logs.get(0).y() + 1 + context.random().nextInt(3), logs.get(logs.size() - 1).y());

        List<BlockPos> candidates = new ArrayList<>();
        for (BlockPos pos : logs) {
            if (pos.y() != y) continue;
            for (TreeFeature.Direction dir : SPAWN_DIRECTIONS) {
                candidates.add(new BlockPos(pos.x() + dir.dx(), pos.y(), pos.z() + dir.dz()));
            }
        }
        if (candidates.isEmpty()) return;

        shuffle(candidates, context.view());

        BlockPos chosen = null;
        for (BlockPos pos : candidates) {
            boolean thisAir = TreeFeature.isAir(context.view().getBlock(pos.x(), pos.y(), pos.z()));
            boolean southAir = TreeFeature.isAir(context.view().getBlock(pos.x(), pos.y(), pos.z() + 1));
            if (thisAir && southAir) {
                chosen = pos;
                break;
            }
        }
        if (chosen == null) return;

        context.view().setBlock(chosen.x(), chosen.y(), chosen.z(), context.config().beeNestStateId());
        context.decorations().add(chosen);

        // vanilla: getBlockEntity(pos, BEEHIVE) 에 2~3 마리 storeBee({id: bee}, nextInt(599), false). 생성 블록 엔티티 NBT 로 남긴다.
        // 그 칸에 벌집 블록 엔티티가 없으면(플러그인 레벨 통로 — Paper 나무 기록) 바닐라 ifPresent 처럼 건너뛰고 난수도 쓰지 않는다
        if (!context.view().blockEntityPresent(chosen.x(), chosen.y(), chosen.z(), BEEHIVE)) return;
        int beeCount = 2 + context.random().nextInt(2);
        var bees = new org.domi.furnace.server.net.io.nbt.NbtList(org.domi.furnace.server.net.io.nbt.NbtIo.TAG_COMPOUND);
        for (int i = 0; i < beeCount; i++) {
            var entity = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            entity.putString("id", "minecraft:bee");
            var bee = new org.domi.furnace.server.net.io.nbt.NbtCompound();
            bee.putCompound("EntityData", entity);
            bee.putInt("TicksInHive", context.random().nextInt(599));
            bee.putInt("MinOccupationTicks", 600);
            bees.add(bee);
        }
        var nbt = new org.domi.furnace.server.net.io.nbt.NbtCompound();
        nbt.putString("id", "minecraft:beehive");
        nbt.putInt("x", chosen.x());
        nbt.putInt("y", chosen.y());
        nbt.putInt("z", chosen.z());
        nbt.putList("Bees", bees);
        context.view().putGeneratedBlockEntity(chosen.x(), chosen.y(), chosen.z(), nbt);
    }

    private static final java.util.Set<String> BEEHIVE = java.util.Set.of("minecraft:beehive");

    /**
     * 바닐라는 {@code Collections.shuffle(list)} — 월드젠 난수를 쓰지 않고 시드도 없다(바닐라끼리도 벌집 자리는 매번 다르다). 월드젠 난수를 쓰면
     * 뒤따르는 벌 수와 같은 조각의 다음 나무들이 모두 어긋난다. 청크 생성은 다시 만들어도 같게 자리로 씨앗을 정한다.
     */
    private static void shuffle(List<BlockPos> list, FeatureWorldView view) {
        if (!view.isGenerating()) {
            Collections.shuffle(list);
            return;
        }
        BlockPos p = list.get(0);
        Collections.shuffle(list, new SplittableRandom(p.x() * 341873128712L + p.z() * 132897987541L + p.y()));
    }
}
