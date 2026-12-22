package org.domi.furnace.compat.nms;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureCheck;
import net.minecraft.world.level.levelgen.structure.StructureCheckResult;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.internal.GeneratorInternals;
import org.domi.furnace.api.world.World;

/**
 * 서버 레벨 구조물 관리자의 구조물 확인(바닐라 {@code StructureManager.structureCheck}): 저장물을 따로 훑지 않고 서버가 이미 아는 시작점 표·생성기에 묻는다 —
 * {@code /locate}·탐험 지도와 같은 답이다.
 */
public final class NmsStructureCheck extends StructureCheck {

    private final World world;

    private NmsStructureCheck(ServerLevel level, World world) {
        super(null, level.registryAccess(), level.getStructureManager(), level.getTypeKey(), level.getChunkSource().getGenerator(), level.getChunkSource().randomState(),
                level, level.getChunkSource().getGenerator().getBiomeSource(), level.getSeed(), null);
        this.world = world;
    }

    /** 그 레벨의 구조물 확인. 전체 껍데기가 없으면 null(관리자의 손 메서드는 쓰지 않는다). */
    public static StructureCheck of(ServerLevel level) {
        try {
            return new NmsStructureCheck(level, level.getWorld().furnaceHandle());
        } catch (UnsupportedNmsCall e) {
            return null;
        }
    }

    /** 서버의 구조물 확인. 플러그인이 만든 것은 저장된 청크를 옛 판에서 바꿔 읽는 코드가 필요해 거절한다. */
    public static NmsStructureCheck server(StructureCheck check) {
        if (check instanceof NmsStructureCheck c) return c;
        throw new UnsupportedNmsCall("StructureManager#checkStructurePresence", "only the structure manager of a server level can look for structure starts");
    }

    private static String id(Structure structure) {
        var key = NmsWorldgen.structures().getKey(structure);
        return key == null ? null : key.toString();
    }

    @Override
    public StructureCheckResult checkStart(ChunkPos pos, Structure structure, StructurePlacement placement, boolean skipReferencedStructures) {
        String id = id(structure);
        if (id == null) return StructureCheckResult.START_NOT_PRESENT;
        return switch (Furnace.server().internals().generators().structurePresence(world, id, pos.x, pos.z, skipReferencedStructures)) {
            case GeneratorInternals.STRUCTURE_PRESENT -> StructureCheckResult.START_PRESENT;
            case GeneratorInternals.STRUCTURE_EXPECTED -> StructureCheckResult.CHUNK_LOAD_NEEDED;
            default -> StructureCheckResult.START_NOT_PRESENT;
        };
    }

    /** 서버의 시작점 표는 청크를 올릴 때 스스로 채운다. */
    @Override
    public void onStructureLoad(ChunkPos pos, java.util.Map<Structure, StructureStart> structureStarts) {}

    @Override
    public void incrementReference(ChunkPos pos, Structure structure) {
        String id = id(structure);
        if (id != null) Furnace.server().internals().generators().addStructureReference(world, id, pos.x, pos.z);
    }
}
