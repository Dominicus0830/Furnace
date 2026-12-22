package net.minecraft.world.level.chunk.status;

import com.google.common.collect.ImmutableList;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * 생성·불러오기 단계표(Mojang 이름 shim, N2b-6). 단계별 이웃 요구는 바닐라 1.21.1 그대로(생성: 구조물 시작 8, 바이옴 1, 지형 장식 앞 조각 1,
 * 빛 앞 빛 초기화 1, 스폰 앞 바이옴 1 / 불러오기: 이웃 요구 없음 — Paper 1.21.1 에서 잰 누적 반경 표와 같다). 단계의 일은 이웃 청크만 보는 것(빛·스폰)은 Paper 의
 * {@link ChunkStatusTasks} 몸통이고, 서버 월드의 생성기·구조물 색인을 바꾸는 것은 서버 생성기만 한다 — 부르면 그렇게 말하며 던진다.
 */
public record ChunkPyramid(ImmutableList<ChunkStep> steps) {

    public static final ChunkPyramid GENERATION_PYRAMID = new Builder()
            .step(ChunkStatus.EMPTY, s -> s)
            .step(ChunkStatus.STRUCTURE_STARTS, s -> s.setTask(kept("generateStructureStarts")))
            .step(ChunkStatus.STRUCTURE_REFERENCES, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).setTask(kept("generateStructureReferences")))
            .step(ChunkStatus.BIOMES, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).setTask(kept("generateBiomes")))
            .step(ChunkStatus.NOISE, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).addRequirement(ChunkStatus.BIOMES, 1).blockStateWriteRadius(0).setTask(kept("generateNoise")))
            .step(ChunkStatus.SURFACE, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).addRequirement(ChunkStatus.BIOMES, 1).blockStateWriteRadius(0).setTask(kept("generateSurface")))
            .step(ChunkStatus.CARVERS, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).blockStateWriteRadius(0).setTask(kept("generateCarvers")))
            .step(ChunkStatus.FEATURES, s -> s.addRequirement(ChunkStatus.STRUCTURE_STARTS, 8).addRequirement(ChunkStatus.CARVERS, 1).blockStateWriteRadius(1).setTask(kept("generateFeatures")))
            .step(ChunkStatus.INITIALIZE_LIGHT, s -> s.setTask(ChunkStatusTasks::initializeLight))
            .step(ChunkStatus.LIGHT, s -> s.addRequirement(ChunkStatus.INITIALIZE_LIGHT, 1).setTask(ChunkStatusTasks::light))
            .step(ChunkStatus.SPAWN, s -> s.addRequirement(ChunkStatus.BIOMES, 1).setTask(ChunkStatusTasks::generateSpawn))
            .step(ChunkStatus.FULL, s -> s.setTask(kept("full")))
            .build();

    public static final ChunkPyramid LOADING_PYRAMID = new Builder()
            .step(ChunkStatus.EMPTY, s -> s)
            .step(ChunkStatus.STRUCTURE_STARTS, s -> s.setTask(kept("loadStructureStarts")))
            .step(ChunkStatus.STRUCTURE_REFERENCES, s -> s)
            .step(ChunkStatus.BIOMES, s -> s)
            .step(ChunkStatus.NOISE, s -> s)
            .step(ChunkStatus.SURFACE, s -> s)
            .step(ChunkStatus.CARVERS, s -> s)
            .step(ChunkStatus.FEATURES, s -> s)
            .step(ChunkStatus.INITIALIZE_LIGHT, s -> s.setTask(ChunkStatusTasks::initializeLight))
            .step(ChunkStatus.LIGHT, s -> s.setTask(ChunkStatusTasks::light))
            .step(ChunkStatus.SPAWN, s -> s)
            .step(ChunkStatus.FULL, s -> s.setTask(kept("full")))
            .build();

    private static ChunkStatusTask kept(String task) {
        return (context, step, cache, chunk) -> {
            throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("ChunkStatusTasks#" + task, "the server runs its own chunk generator for its worlds");
        };
    }

    public ChunkStep getStepTo(ChunkStatus status) { return steps.get(status.getIndex()); }

    /** 바닐라 ChunkPyramid.Builder. */
    public static final class Builder {
        private final List<ChunkStep> steps = new ArrayList<>();

        public ChunkPyramid build() { return new ChunkPyramid(ImmutableList.copyOf(steps)); }

        public Builder step(ChunkStatus status, UnaryOperator<ChunkStep.Builder> f) {
            ChunkStep parent = steps.isEmpty() ? null : steps.get(steps.size() - 1);
            steps.add(f.apply(new ChunkStep.Builder(status, parent)).build());
            return this;
        }
    }
}
