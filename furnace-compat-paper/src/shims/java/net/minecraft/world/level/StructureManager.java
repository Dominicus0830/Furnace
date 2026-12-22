package net.minecraft.world.level;

import net.minecraft.core.BlockPos;

/**
 * 레벨의 구조물 관리자(Mojang 이름 shim, T-211 2단계) — {@code ServerLevel#structureManager()}. 값은 그 월드의 구조물 시작·참조 표를 가리키는 손잡이다:
 * {@code StructureStart#placeInChunk} 가 받은 관리자가 그 월드 것인지 확인하는 데 쓴다(플러그인이 바닐라 생성자로 만든 것은 받은 레벨로 안다). 구조물 찾기(getStructureAt·startsForStructure 등)는 Paper 몸통이 청크의 구조물 보기({@code ChunkAccess#getStartForStructure})로 돈다.
 */
class StructureManager {

    private final org.domi.furnace.api.world.World world;
    /** 바닐라(Paper 가 공개) 칸: 이 관리자의 레벨. 생성 중에 받는 관리자도 서버 레벨이다(Furnace 는 생성 구역 레벨을 내주지 않는다). */
    public final LevelAccessor level;

    // Paper 칸(이름·서술자 그대로 — 껍데기 몸통 복사가 읽는다). 플러그인이 만든 관리자는 Paper 생성자가 채운다.
    private final net.minecraft.world.level.levelgen.WorldOptions worldOptions;
    private final net.minecraft.world.level.levelgen.structure.StructureCheck structureCheck;

    /** 호환 모듈 전용: 서버 레벨의 관리자. */
    public StructureManager(org.domi.furnace.api.world.World world, LevelAccessor level) {
        this(world, level, ((net.minecraft.server.level.ServerLevel) level).getServer().getWorldData().worldGenOptions(), org.domi.furnace.compat.nms.NmsStructureCheck.of((net.minecraft.server.level.ServerLevel) level));
    }

    private StructureManager(org.domi.furnace.api.world.World world, LevelAccessor level, net.minecraft.world.level.levelgen.WorldOptions worldOptions,
                             net.minecraft.world.level.levelgen.structure.StructureCheck structureCheck) {
        this.world = world;
        this.level = level;
        this.worldOptions = worldOptions;
        this.structureCheck = structureCheck;
    }

    /** 바닐라 forWorldGenRegion: 생성 구역 레벨에서 읽는 같은 관리자. */
    public StructureManager forWorldGenRegion(net.minecraft.server.level.WorldGenRegion region) {
        if (region.getLevel() != level) throw new IllegalStateException("Using invalid structure manager (source level: " + region.getLevel() + ", region: " + region);
        return new StructureManager(world, region, worldOptions, structureCheck);
    }

    /**
     * 바닐라 structureHasPieceAt: 시작점의 조각 상자 하나라도 pos 를 담는가. 조각 객체 대신 서버가 든 조각 상자로 본다(같은 상자·같은 판정) —
     * Paper 의 구조물 찾기(getStructureWithPieceAt 등)가 이 판정으로 돈다.
     */
    public boolean structureHasPieceAt(BlockPos pos, net.minecraft.world.level.levelgen.structure.StructureStart structureStart) {
        return structureStart.furnaceHasPieceAt(pos);
    }

    /** 바닐라 checkStructurePresence: 그 청크에 그 구조물의 시작점이 있는가(서버 레벨의 관리자는 서버가 아는 시작점·생성기로 답한다). */
    public net.minecraft.world.level.levelgen.structure.StructureCheckResult checkStructurePresence(ChunkPos chunkPos,
            net.minecraft.world.level.levelgen.structure.Structure structure, net.minecraft.world.level.levelgen.structure.placement.StructurePlacement placement,
            boolean skipReferencedStructures) {
        return org.domi.furnace.compat.nms.NmsStructureCheck.server(structureCheck).checkStart(chunkPos, structure, placement, skipReferencedStructures);
    }

    /** 이 관리자를 가진 월드(호환 모듈 전용). */
    public final org.domi.furnace.api.world.World furnaceWorld() {
        return world == null && level instanceof net.minecraft.server.level.ServerLevel l ? l.getWorld().furnaceHandle() : world;
    }
}
