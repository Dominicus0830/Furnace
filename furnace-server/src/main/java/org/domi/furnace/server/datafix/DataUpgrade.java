// SPDX-License-Identifier: GPL-3.0-only
// 옛 판으로 저장된 데이터를 읽는 자리에서 이 서버의 판으로 올린다(버전업 M6). 바닐라·Paper 처럼 따로 묻지 않고 올려 읽고, 저장할 때 새 판으로 쓴다.
// 변환은 furnace-datafix 모듈(PaperMC DataConverter)이 한다. 서버는 그 모듈을 컴파일 때 보지 않고, 옛 데이터를 처음 만났을 때만 올린다.
// 실패하면 DataUpgradeException — 읽는 쪽은 그 파일을 열지 않는다. 원본을 덮거나 그 자리를 새로 생성하지 않는다.
package org.domi.furnace.server.datafix;

import com.google.gson.JsonObject;
import org.domi.furnace.server.i18n.Lang;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import org.domi.furnace.server.world.anvil.AnvilChunkCodec;
import org.domi.furnace.server.world.anvil.DataUpgradeException;
import org.domi.furnace.server.world.anvil.OlderDataVersionException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class DataUpgrade {

    private static final Logger LOG = LoggerFactory.getLogger(DataUpgrade.class);

    /** 이 서버가 읽고 쓰는 데이터 판. */
    public static final int CURRENT = AnvilChunkCodec.DATA_VERSION;
    /** 이보다 옛 데이터만 올린다. 바닐라 1.21.10 의 마지막 픽서 스키마라 그 위는 그대로 읽는다. */
    public static final int FROM_BELOW = OlderDataVersionException.MIN_READABLE;
    /** 지형(청크·level.dat)을 올려 읽는 가장 옛 판(1.18). 그 아래는 높이 범위를 늘리는 생성기가 필요해 열지 않는다. */
    public static final int TERRAIN_FLOOR = 2860;

    /** 데이터 종류. {@code missing} 은 DataVersion 이 없는 파일을 바닐라가 보는 판. */
    public enum Kind {
        LEVEL(true, 0), PLAYER(false, -1), WORLD_GEN_SETTINGS(false, -1),
        CHUNK(true, 0), ENTITY_CHUNK(false, -1), POI_CHUNK(false, 1945),
        ADVANCEMENTS(false, 1343), STATS(false, 1343),
        SCOREBOARD(false, 1343), RAIDS(false, 1343), MAP_DATA(false, 1343), MAP_INDEX(false, 1343),
        COMMAND_STORAGE(false, 1343), FORCED_CHUNKS(false, 1343), RANDOM_SEQUENCES(false, 1343), STRUCTURE(false, -1);

        private final boolean terrain;
        private final int missing;

        Kind(boolean terrain, int missing) {
            this.terrain = terrain;
            this.missing = missing;
        }

        public boolean terrain() { return terrain; }

        public int missingVersion() { return missing; }
    }

    /** 플러그인이 올려 달라고 넘기는 조각의 종류. */
    public enum Piece { ITEM_STACK, ENTITY, BLOCK_ENTITY, BLOCK_STATE }

    /** furnace-datafix 가 구현한다. 넘긴 데이터는 고쳐 쓰일 수 있고, 돌려준 것이 결과다. */
    public interface Converter {
        NbtCompound convert(Kind kind, NbtCompound data, int from, int to);

        JsonObject convert(Kind kind, JsonObject data, int from, int to);

        default NbtCompound convertPiece(Piece piece, NbtCompound data, int from, int to) { return data; }

        /** 아이템(item=true) 또는 블록 이름. */
        default String convertName(boolean item, String name, int from, int to) { return name; }
    }

    /** 조각 하나를 이 서버 판까지 올린다(플러그인 API). 변환기를 못 올렸으면 받은 것 그대로. 넘긴 객체는 고쳐 쓰일 수 있다. */
    public static NbtCompound upgradePiece(Piece piece, NbtCompound data, int from) {
        Converter converter = DataUpgradeLoader.converter();
        return converter == null ? data : converter.convertPiece(piece, data, from, CURRENT);
    }

    /** 아이템·블록 이름 하나를 올린다. */
    public static String upgradeName(boolean item, String name, int from) {
        Converter converter = DataUpgradeLoader.converter();
        return converter == null ? name : converter.convertName(item, name, from, CURRENT);
    }

    private static volatile boolean announced;

    private DataUpgrade() {}

    /** 뿌리의 DataVersion(숫자가 아니면 그 종류의 기본값). */
    public static int versionOf(NbtCompound root, Kind kind) {
        return root.tags().get("DataVersion") instanceof Number n ? n.intValue() : kind.missingVersion();
    }

    /** JSON 파일의 DataVersion(없으면 그 종류의 기본값). */
    public static int versionOf(JsonObject root, Kind kind) {
        return root.get("DataVersion") instanceof com.google.gson.JsonPrimitive p && p.isNumber() ? p.getAsInt() : kind.missingVersion();
    }

    public static boolean needsUpgrade(int version) {
        return version < FROM_BELOW;
    }

    /** DataVersion 을 뿌리에서 읽어 올린다. 올릴 것이 없으면 받은 객체 그대로. */
    public static NbtCompound upgrade(Kind kind, NbtCompound root, String what) {
        return upgrade(kind, root, versionOf(root, kind), what);
    }

    /**
     * {@code version} 판 데이터를 올린다(DataVersion 을 다른 곳에 두는 Player·WorldGenSettings 용).
     * 올릴 것이 없으면 받은 객체 그대로, 올렸으면 DataVersion 을 이 서버의 판으로 적은 결과.
     *
     * @throws OlderDataVersionException 올릴 수 없는 옛 판(1.18 앞 지형)
     * @throws DataUpgradeException 변환하다 실패
     */
    public static NbtCompound upgrade(Kind kind, NbtCompound root, int version, String what) {
        if (!needsUpgrade(version)) return root;
        Converter converter = converterFor(kind, version, what);
        if (converter == null) return root;
        NbtCompound out;
        try {
            out = converter.convert(kind, root, version, CURRENT);
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable e) {
            throw new DataUpgradeException(what, version, e);
        }
        out.putInt("DataVersion", CURRENT);
        return out;
    }

    /** JSON 파일(발전 과제·통계). DataVersion 은 부른 쪽이 읽어 넘긴다. */
    public static JsonObject upgrade(Kind kind, JsonObject root, int version, String what) {
        if (!needsUpgrade(version)) return root;
        Converter converter = converterFor(kind, version, what);
        if (converter == null) return root;
        try {
            JsonObject out = converter.convert(kind, root, version, CURRENT);
            out.addProperty("DataVersion", CURRENT);
            return out;
        } catch (VirtualMachineError e) {
            throw e;
        } catch (Throwable e) {
            throw new DataUpgradeException(what, version, e);
        }
    }

    /** 변환기를 돌려준다. null 이면 "올리지 않고 그대로 읽는다"(-Dfurnace.ignoreOlderWorldDataVersion=true 를 켠 경우만). */
    private static Converter converterFor(Kind kind, int version, String what) {
        if (kind.terrain() && version < TERRAIN_FLOOR) {
            if (OlderDataVersionException.ignored()) return null;
            throw new OlderDataVersionException(what, version);
        }
        Converter converter = DataUpgradeLoader.converter();
        if (converter == null) {
            if (OlderDataVersionException.ignored()) return null;
            throw new DataUpgradeException(what, version, DataUpgradeLoader.failure());
        }
        announce(what, version);
        return converter;
    }

    private static void announce(String what, int version) {
        if (announced) return;
        synchronized (DataUpgrade.class) {
            if (announced) return;
            announced = true;
        }
        LOG.warn(Lang.t("datafix.upgrading", what, version, CURRENT));
    }
}
