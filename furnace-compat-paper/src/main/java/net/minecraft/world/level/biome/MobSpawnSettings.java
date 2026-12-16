package net.minecraft.world.level.biome;

/**
 * 바이옴 몹 스폰 설정(Mojang 이름 shim). 서버 바이옴의 것은 서버 바이옴 정의의 스폰 부분(동물 확률·종류별 목록·비용)을 그대로 들고 다닌다 —
 * 늦은 바이옴({@code Biome.BiomeBuilder#mobSpawnSettings})이 부모 바이옴의 스폰을 물려받는 길.
 * 바닐라 필드·생성자도 같은 이름·서술자로 둬서 Paper 몸통(빌더 {@code build}·{@code getMobs} 등)이 껍데기에서 그대로 옮겨진다.
 * 서버 바이옴 것은 바닐라 목록 필드가 비어 있다(목록 형식이 껍데기에만 있다) — 그 목록을 꺼내는 멤버는 호출 위치에서 실패한다.
 */
public class MobSpawnSettings {

    /** 바닐라 EMPTY: 아무 몹도 없다(동물 확률 0.1). */
    public static final MobSpawnSettings EMPTY = new MobSpawnSettings(org.domi.furnace.api.worldgen.BiomeDefinition.builder().build());

    // 바닐라 필드(Paper 몸통이 읽는다). 형식 인자는 껍데기에만 있는 형식이라 지운 모양으로 둔다(서술자는 같다).
    private final float creatureGenerationProbability;
    private final java.util.Map<?, ?> spawners;
    private final java.util.Map<?, ?> mobSpawnCosts;

    private final org.domi.furnace.api.worldgen.BiomeDefinition source;

    /** 바닐라 생성자(빌더 build 가 부른다). */
    MobSpawnSettings(float creatureGenerationProbability, java.util.Map<?, ?> spawners, java.util.Map<?, ?> mobSpawnCosts) {
        this.creatureGenerationProbability = creatureGenerationProbability;
        this.spawners = spawners;
        this.mobSpawnCosts = mobSpawnCosts;
        this.source = null;
    }

    /** 호환 모듈 전용 — 스폰 부분을 읽을 정의. */
    public MobSpawnSettings(org.domi.furnace.api.worldgen.BiomeDefinition source) {
        this.creatureGenerationProbability = source.creatureSpawnProbability();
        this.spawners = null;
        this.mobSpawnCosts = null;
        this.source = source;
    }

    /** Furnace: 스폰 부분을 읽을 서버 정의(바닐라 빌더로 만든 것이면 null). */
    public org.domi.furnace.api.worldgen.BiomeDefinition furnaceSource() { return source; }

    public float getCreatureProbability() { return creatureGenerationProbability; }
}
