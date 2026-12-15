package net.minecraft.world.level.levelgen.structure;

import java.util.concurrent.ConcurrentHashMap;

/** Furnace 전용: 키만 아는 구조물 종류. 키마다 한 객체라 {@code ==} 가 된다. */
public final class FurnaceStructureType implements StructureType<Structure> {

    private static final ConcurrentHashMap<String, FurnaceStructureType> BY_KEY = new ConcurrentHashMap<>();

    private final String key;

    private FurnaceStructureType(String key) { this.key = key; }

    /** 그 키(minecraft:jigsaw)의 종류. */
    public static FurnaceStructureType of(String key) { return BY_KEY.computeIfAbsent(key, FurnaceStructureType::new); }

    @Override
    public String furnaceKey() { return key; }

    @Override
    public String toString() { return "StructureType[" + key + "]"; }
}
