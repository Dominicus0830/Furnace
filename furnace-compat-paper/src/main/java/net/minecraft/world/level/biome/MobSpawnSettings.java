package net.minecraft.world.level.biome;

/**
 * 바이옴 몹 스폰 설정(Mojang 이름 shim). 서버 바이옴 정의의 스폰 부분(동물 확률·종류별 목록·비용)을 그대로 들고 다닌다 — 늦은 바이옴
 * ({@code Biome.BiomeBuilder#mobSpawnSettings})이 부모 바이옴의 스폰을 물려받는 길. 목록을 꺼내는 바닐라 멤버는 아직 없다(호출 위치에서 실패).
 */
public class MobSpawnSettings {

    /** 바닐라 EMPTY: 아무 몹도 없다(동물 확률 0.1). */
    public static final MobSpawnSettings EMPTY = new MobSpawnSettings(org.domi.furnace.api.worldgen.BiomeDefinition.builder().build());

    private final org.domi.furnace.api.worldgen.BiomeDefinition source;

    /** 호환 모듈 전용 — 스폰 부분을 읽을 정의. */
    public MobSpawnSettings(org.domi.furnace.api.worldgen.BiomeDefinition source) { this.source = source; }

    /** Furnace: 스폰 부분을 읽을 정의. */
    public org.domi.furnace.api.worldgen.BiomeDefinition furnaceSource() { return source; }

    public float getCreatureProbability() { return source.creatureSpawnProbability(); }
}
