package net.minecraft.world.level.biome;

/**
 * 바이옴 원천(Mojang 이름 shim, T-211 2단계) — {@code ChunkGenerator#getBiomeSource()}. 값은 그 월드 생성기의 바이옴 원천을 가리키는 손잡이다:
 * 구조물 생성({@code Structure#generate})이 받은 원천이 그 월드 것인지 확인하는 데 쓴다. 전체 껍데기에서는 바닐라와 같은 하위 클래스다({@link org.domi.furnace.compat.nms.NmsBiomeSources}).
 */
@org.domi.furnace.compat.nms.NmsInheritable   // 바꿔 끼운 생성기의 바이옴 원천(Terra NMSBiomeProvider — 무인자 생성자, getNoiseBiome·collectPossibleBiomes 재정의)
@org.domi.furnace.compat.nms.NmsFrameCtorOnly   // MultiNoiseBiomeSource ref 틀이 ShimCtor 를 요구할 뿐, 객체는 바닐라 생성자로 만든다
class BiomeSource {

    private volatile org.domi.furnace.api.world.World world;

    /** 바닐라 possibleBiomes: 처음 부를 때 {@code collectPossibleBiomes()} 를 모아 고정한 집합(Guava Suppliers.memoize 와 같은 한 번 계산). */
    private final java.util.function.Supplier<java.util.Set<net.minecraft.core.Holder<Biome>>> possibleBiomes = memoizedPossibleBiomes();

    protected BiomeSource(org.domi.furnace.api.world.World world) { this.world = world; }

    /** 바닐라 생성자: 플러그인이 직접 만든 바이옴 원천(월드에 묶이지 않는다 — {@link #furnaceWorld()} 는 null). */
    protected BiomeSource() { this.world = null; }

    private java.util.function.Supplier<java.util.Set<net.minecraft.core.Holder<Biome>>> memoizedPossibleBiomes() {
        return new java.util.function.Supplier<>() {
            private volatile java.util.Set<net.minecraft.core.Holder<Biome>> value;

            @Override
            public java.util.Set<net.minecraft.core.Holder<Biome>> get() {
                java.util.Set<net.minecraft.core.Holder<Biome>> v = value;
                if (v == null) {
                    synchronized (this) {
                        v = value;
                        if (v == null) value = v = collectPossibleBiomesNow();
                    }
                }
                return v;
            }
        };
    }

    // collectPossibleBiomes() 는 생성 껍데기가 만든 추상 메서드다(하위 클래스가 구현). 바닐라: collectPossibleBiomes().distinct().collect(ImmutableSet.toImmutableSet()).
    private java.util.Set<net.minecraft.core.Holder<Biome>> collectPossibleBiomesNow() {
        java.util.LinkedHashSet<net.minecraft.core.Holder<Biome>> all = collectPossibleBiomes().distinct()
                .collect(java.util.stream.Collectors.toCollection(java.util.LinkedHashSet::new));
        return java.util.Collections.unmodifiableSet(all);
    }

    /** 호환 모듈 전용: 바닐라 possibleBiomes() 와 같은 집합(그 메서드는 전체 껍데기의 몸통 복사가 준다 — 호환 코드가 컴파일로 부를 자리). */
    public final java.util.Set<net.minecraft.core.Holder<Biome>> furnacePossibleBiomes() { return possibleBiomes.get(); }

    /** 호환 모듈 전용 — 서버 정의를 Paper 코덱으로 푼 원천에 월드를 묶는다. */
    public final void furnaceBindWorld(org.domi.furnace.api.world.World world) { this.world = world; }

    /** 이 원천을 가진 월드(호환 모듈 전용 — 플러그인이 직접 만든 원천이면 null). */
    public final org.domi.furnace.api.world.World furnaceWorld() { return world; }
}
