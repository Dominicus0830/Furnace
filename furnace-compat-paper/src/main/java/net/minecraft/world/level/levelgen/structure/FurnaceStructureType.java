package net.minecraft.world.level.levelgen.structure;

import java.util.concurrent.ConcurrentHashMap;

/** Furnace 전용: 키만 아는 구조물 종류(껍데기 없는 축소 빌드, 바닐라 레지스트리에 없는 키). 키마다 한 객체라 {@code ==} 가 된다. */
public final class FurnaceStructureType implements StructureType<Structure> {

    private static final ConcurrentHashMap<String, StructureType<?>> BY_KEY = new ConcurrentHashMap<>();

    private final String key;

    private FurnaceStructureType(String key) { this.key = key; }

    /**
     * 그 키(minecraft:jigsaw)의 종류. 바닐라 STRUCTURE_TYPE 레지스트리가 있으면 그 객체라 플러그인의 {@code s.type() == StructureType.JIGSAW} 가
     * 바닐라처럼 참이다.
     */
    public static StructureType<?> of(String key) {
        StructureType<?> t = BY_KEY.get(key);
        if (t != null) return t;
        StructureType<?> paper = registered(key);
        return BY_KEY.computeIfAbsent(key, k -> paper != null ? paper : new FurnaceStructureType(k));
    }

    private static StructureType<?> registered(String key) {
        net.minecraft.core.Registry<StructureType<?>> r = paperRegistry();
        if (r == null) return null;
        try {
            return r.getValue(net.minecraft.resources.ResourceLocation.parse(key));
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
    }

    /** 바닐라 BuiltInRegistries.STRUCTURE_TYPE(전체 껍데기에만 있는 칸 — 손 클래스에는 없어 이름으로 찾는다). 없으면 null. */
    @SuppressWarnings("unchecked")
    static net.minecraft.core.Registry<StructureType<?>> paperRegistry() {
        try {
            return (net.minecraft.core.Registry<StructureType<?>>) net.minecraft.core.registries.BuiltInRegistries.class.getField("STRUCTURE_TYPE").get(null);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    @Override
    public com.mojang.serialization.MapCodec<Structure> codec() { throw new IllegalStateException("structure type " + key + " is not registered"); }

    @Override
    public String furnaceKey() { return key; }

    @Override
    public String toString() { return "StructureType[" + key + "]"; }
}
