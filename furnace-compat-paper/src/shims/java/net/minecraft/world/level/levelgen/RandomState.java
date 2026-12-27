package net.minecraft.world.level.levelgen;

/**
 * 생성 난수 상태(Mojang 이름 shim, T-211 2단계) — {@code ServerChunkCache#randomState()}.
 * <p>
 * 아래 Paper 칸 9개는 이름·형식이 Paper 와 같다 — 전체 껍데기(T-260)가 Paper 생성자·{@code create}·읽기 메서드 몸통을 그대로 옮겨 오고,
 * {@link org.domi.furnace.compat.nms.NmsRandomStates} 가 그 {@code create} 로 월드의 노이즈 설정·시드에서 만든다(바닐라 {@code ChunkMap} 과 같은 길).
 * 껍데기가 없는 축소 빌드에서는 월드 손잡이만 가진 객체(칸은 null)다. 월드 손잡이는 구조물 생성이 받은 상태가 그 월드 것인지 확인하는 데 쓴다.
 */
class RandomState {

    private volatile org.domi.furnace.api.world.World world;

    // Paper 칸(이름·서술자 그대로 — 껍데기 몸통 복사가 읽고 쓴다)
    final PositionalRandomFactory random;
    private final net.minecraft.core.HolderGetter<?> noises;
    private final NoiseRouter router;
    private final net.minecraft.world.level.biome.Climate.Sampler sampler;
    private final SurfaceSystem surfaceSystem;
    private final PositionalRandomFactory aquiferRandom;
    private final PositionalRandomFactory oreRandom;
    private final java.util.Map<?, ?> noiseIntances;
    private final java.util.Map<?, ?> positionalRandoms;

    /** 호환 모듈 전용 — 껍데기가 없을 때의 손잡이. */
    public RandomState(org.domi.furnace.api.world.World world) {
        this.world = world;
        this.random = null;
        this.noises = null;
        this.router = null;
        this.sampler = null;
        this.surfaceSystem = null;
        this.aquiferRandom = null;
        this.oreRandom = null;
        this.noiseIntances = null;
        this.positionalRandoms = null;
    }

    /** 이 상태를 가진 월드(호환 모듈 전용). Paper {@code create} 로 만든 객체는 만든 뒤 {@link #furnaceBindWorld} 로 묶는다. */
    public org.domi.furnace.api.world.World furnaceWorld() { return world; }

    /** 바닐라 {@code sampler()} 와 같은 값(그 메서드는 전체 껍데기의 몸통 복사가 준다 — 호환 코드가 컴파일로 부를 자리). */
    public net.minecraft.world.level.biome.Climate.Sampler furnaceSampler() { return sampler; }

    /** 호환 모듈 전용 — {@link org.domi.furnace.compat.nms.NmsRandomStates} 가 Paper 생성자로 만든 상태에 월드를 묶는다. */
    public void furnaceBindWorld(org.domi.furnace.api.world.World world) { this.world = world; }

    /** 이름 있는 자리 난수. 평평한 기반암을 켠 월드의 기반암 층만 고정한 값이고 나머지는 Paper 몸통 그대로다. 아무 스레드. */
    public PositionalRandomFactory getOrCreateRandomFactory(net.minecraft.resources.ResourceLocation name) {
        PositionalRandomFactory flat = org.domi.furnace.compat.nms.FlatBedrock.of(world, name);
        return flat != null ? flat : furnacePaperRandomFactory(name);
    }

    @org.domi.furnace.compat.nms.NmsPaperBody("getOrCreateRandomFactory")
    private PositionalRandomFactory furnacePaperRandomFactory(net.minecraft.resources.ResourceLocation name) {
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("RandomState#getOrCreateRandomFactory", "the body is not in the shells");
    }
}
