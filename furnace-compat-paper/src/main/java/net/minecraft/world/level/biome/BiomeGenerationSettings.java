package net.minecraft.world.level.biome;

/**
 * 바이옴 생성 설정(지형지물·카버, Mojang 이름 shim). Furnace 는 바이옴의 지형지물을 바이옴 이름으로 찾으므로, 이 값은 어느 바이옴의 설정인지만 든다
 * (늦은 바이옴이 부모 설정을 물려받을 때 — Paper 에서도 그런 바이옴의 바닐라 장식은 생성기 바이옴 목록에 없어 돌지 않는다).
 */
public class BiomeGenerationSettings {

    /** 바닐라 EMPTY. */
    public static final BiomeGenerationSettings EMPTY = new BiomeGenerationSettings(null);

    private final String biome;

    /** 호환 모듈 전용 — 설정을 가진 바이옴 키(없으면 null). */
    public BiomeGenerationSettings(String biome) { this.biome = biome; }

    /** Furnace: 설정을 가진 바이옴 키(빈 설정이면 null). */
    public String furnaceBiome() { return biome; }
}
