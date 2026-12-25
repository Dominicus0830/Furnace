// 플러그인 API 데이터 픽서(NbtDataFixer): 구조물 데이터 픽서의 고침 표를 API NBT 값에 적용한다. 입력은 건드리지 않고 사본을 고쳐 돌려준다.
package org.domi.furnace.server.plugin;

import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtDataFixer;
import org.domi.furnace.server.datafix.DataUpgrade;
import org.domi.furnace.server.datafix.StructureDataFixer;

final class NbtDataFixerImpl implements NbtDataFixer {

    /** 바닐라가 판 표시 없는 데이터를 보는 판(1343)보다도 옛 것까지 — DataConverter 의 하한. */
    private static final int OLDEST = 99;

    @Override public int currentVersion() { return StructureDataFixer.CURRENT_VERSION; }

    @Override public int minSupportedVersion() { return OLDEST; }

    @Override public boolean supports(int dataVersion) { return StructureDataFixer.supports(dataVersion) || flattening(dataVersion); }

    /** 1.13 평탄화 앞: 구조물 고침 표 밖이라 옛 월드 변환기(furnace-datafix)로 올린다. */
    private static boolean flattening(int version) {
        return version >= OLDEST && version < StructureDataFixer.MIN_SUPPORTED_VERSION;
    }

    @Override public String fixBlockName(String name, int fromVersion) {
        return flattening(fromVersion) ? DataUpgrade.upgradeName(false, namespaced(name), fromVersion) : StructureDataFixer.fixBlockName(name, fromVersion);
    }

    @Override public String fixItemName(String name, int fromVersion) {
        return flattening(fromVersion) ? DataUpgrade.upgradeName(true, namespaced(name), fromVersion) : StructureDataFixer.fixItemName(name, fromVersion);
    }

    private static String namespaced(String name) { return name.indexOf(':') < 0 ? "minecraft:" + name : name; }

    @Override
    public NbtCompound fixBlockState(NbtCompound state, int fromVersion) {
        if (flattening(fromVersion)) return old(DataUpgrade.Piece.BLOCK_STATE, state, fromVersion);
        return ApiNbt.toApi(StructureDataFixer.fixBlockState(ApiNbt.toServer(state), fromVersion));
    }

    @Override
    public NbtCompound fixItemStack(NbtCompound item, int fromVersion) {
        if (flattening(fromVersion)) return old(DataUpgrade.Piece.ITEM_STACK, item, fromVersion);
        return ApiNbt.toApi(StructureDataFixer.fixItem(ApiNbt.toServer(item), fromVersion));
    }

    @Override
    public NbtCompound fixBlockEntity(NbtCompound blockEntity, int fromVersion) {
        if (flattening(fromVersion)) return old(DataUpgrade.Piece.BLOCK_ENTITY, blockEntity, fromVersion);
        return ApiNbt.toApi(StructureDataFixer.fixBlockEntityPiece(ApiNbt.toServer(blockEntity), fromVersion));
    }

    @Override
    public NbtCompound fixEntity(NbtCompound entity, int fromVersion) {
        if (flattening(fromVersion)) return old(DataUpgrade.Piece.ENTITY, entity, fromVersion);
        return ApiNbt.toApi(StructureDataFixer.fixEntityPiece(ApiNbt.toServer(entity), fromVersion));
    }

    private static NbtCompound old(DataUpgrade.Piece piece, NbtCompound data, int from) {
        return ApiNbt.toApi(DataUpgrade.upgradePiece(piece, ApiNbt.toServer(data), from));   // toServer 는 사본
    }
}
