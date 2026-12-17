package net.minecraft.world.level;

import net.minecraft.core.BlockPos;

/**
 * 레벨의 구조물 관리자(Mojang 이름 shim, T-211 2단계) — {@code ServerLevel#structureManager()}. 값은 그 월드의 구조물 시작·참조 표를 가리키는 손잡이다:
 * {@code StructureStart#placeInChunk} 가 받은 관리자가 그 월드 것인지 확인하는 데 쓴다. 구조물 찾기(getStructureAt·startsForStructure 등)는 Paper 몸통이 청크의 구조물 보기({@code ChunkAccess#getStartForStructure})로 돈다.
 */
class StructureManager {

    private final org.domi.furnace.api.world.World world;
    /** 바닐라(Paper 가 공개) 칸: 이 관리자의 레벨. 생성 중에 받는 관리자도 서버 레벨이다(Furnace 는 생성 구역 레벨을 내주지 않는다). */
    public final LevelAccessor level;

    /** 호환 모듈 전용. */
    public StructureManager(org.domi.furnace.api.world.World world, LevelAccessor level) {
        this.world = world;
        this.level = level;
    }

    /**
     * 바닐라 structureHasPieceAt: 시작점의 조각 상자 하나라도 pos 를 담는가. 조각 객체 대신 서버가 든 조각 상자로 본다(같은 상자·같은 판정) —
     * Paper 의 구조물 찾기(getStructureWithPieceAt 등)가 이 판정으로 돈다.
     */
    public boolean structureHasPieceAt(BlockPos pos, net.minecraft.world.level.levelgen.structure.StructureStart structureStart) {
        return structureStart.furnaceHasPieceAt(pos);
    }

    /** 이 관리자를 가진 월드(호환 모듈 전용). */
    public final org.domi.furnace.api.world.World furnaceWorld() { return world; }
}
