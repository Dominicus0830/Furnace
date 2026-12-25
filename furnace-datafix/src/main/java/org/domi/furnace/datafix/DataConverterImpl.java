// SPDX-License-Identifier: GPL-3.0-only
// 서버가 올리는 변환기: 데이터 종류를 DataConverter 의 타입에 잇는다.
package org.domi.furnace.datafix;

import ca.spottedleaf.dataconverter.minecraft.MCDataConverter;
import ca.spottedleaf.dataconverter.minecraft.datatypes.MCDataType;
import ca.spottedleaf.dataconverter.minecraft.datatypes.MCTypeRegistry;
import com.google.gson.JsonObject;
import org.domi.furnace.server.datafix.DataUpgrade;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

public final class DataConverterImpl implements DataUpgrade.Converter {

    @Override
    public NbtCompound convert(DataUpgrade.Kind kind, NbtCompound data, int from, int to) {
        return MCDataConverter.convertTag(type(kind), data, from, to);
    }

    @Override
    public JsonObject convert(DataUpgrade.Kind kind, JsonObject data, int from, int to) {
        return MCDataConverter.convertJson(type(kind), data, false, from, to);
    }

    @Override
    public NbtCompound convertPiece(DataUpgrade.Piece piece, NbtCompound data, int from, int to) {
        return MCDataConverter.convertTag(switch (piece) {
            case ITEM_STACK -> MCTypeRegistry.ITEM_STACK;
            case ENTITY -> MCTypeRegistry.ENTITY;
            case BLOCK_ENTITY -> MCTypeRegistry.TILE_ENTITY;
            case BLOCK_STATE -> MCTypeRegistry.BLOCK_STATE;
        }, data, from, to);
    }

    @Override
    public String convertName(boolean item, String name, int from, int to) {
        return (String) MCDataConverter.convert(item ? MCTypeRegistry.ITEM_NAME : MCTypeRegistry.BLOCK_NAME, name, from, to);
    }

    static MCDataType type(DataUpgrade.Kind kind) {
        return switch (kind) {
            case LEVEL -> MCTypeRegistry.LEVEL;
            case PLAYER -> MCTypeRegistry.PLAYER;
            case WORLD_GEN_SETTINGS -> MCTypeRegistry.WORLD_GEN_SETTINGS;
            case CHUNK -> MCTypeRegistry.CHUNK;
            case ENTITY_CHUNK -> MCTypeRegistry.ENTITY_CHUNK;
            case POI_CHUNK -> MCTypeRegistry.POI_CHUNK;
            case ADVANCEMENTS -> MCTypeRegistry.ADVANCEMENTS;
            case STATS -> MCTypeRegistry.STATS;
            case SCOREBOARD -> MCTypeRegistry.SAVED_DATA_SCOREBOARD;
            case RAIDS -> MCTypeRegistry.SAVED_DATA_RAIDS;
            case MAP_DATA -> MCTypeRegistry.SAVED_DATA_MAP_DATA;
            case MAP_INDEX -> MCTypeRegistry.SAVED_DATA_MAP_INDEX;
            case COMMAND_STORAGE -> MCTypeRegistry.SAVED_DATA_COMMAND_STORAGE;
            case FORCED_CHUNKS -> MCTypeRegistry.SAVED_DATA_FORCED_CHUNKS;
            case STRUCTURE -> MCTypeRegistry.STRUCTURE;
            case RANDOM_SEQUENCES -> MCTypeRegistry.SAVED_DATA_RANDOM_SEQUENCES;
        };
    }
}
