package net.minecraft.world.level.dimension;

/**
 * 바닐라 차원 타입(Mojang 이름, T-203 — {@code ServerLevel#dimensionTypeRegistration()} 의 값). 높이·하늘빛·초고온만 그 월드에서 읽는다.
 * 같은 월드는 같은 객체다.
 */
public final class DimensionType implements org.domi.furnace.compat.nms.port.PortPeer {

    /** 이 타입을 쓰는 월드(값은 거기서 읽는다). 레지스트리 항목은 처음 읽을 때 찾는다 — 월드를 붙잡지 않게 약하게 든다. */
    private volatile java.lang.ref.WeakReference<org.domi.furnace.api.world.World> world;
    private final String typeKey;

    /** 호환 모듈 전용. */
    public DimensionType(org.domi.furnace.api.world.World world) {
        this.world = new java.lang.ref.WeakReference<>(world);
        this.typeKey = world.dimensionType();
    }

    private DimensionType(String typeKey) { this.typeKey = typeKey; }

    /** 레지스트리 항목(호환 모듈 전용): 그 타입을 쓰는 월드가 있어야 값을 읽을 수 있다. */
    public static DimensionType furnaceOf(String typeKey) { return new DimensionType(typeKey); }

    private org.domi.furnace.api.world.World world() {
        var ref = world;
        var w = ref == null ? null : ref.get();
        if (w != null) return w;
        for (var each : org.domi.furnace.api.Furnace.server().worlds()) {
            if (!typeKey.equals(each.dimensionType())) continue;
            world = new java.lang.ref.WeakReference<>(each);
            return each;
        }
        throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("DimensionType(" + typeKey + ")", "its values are read from a world of that type and none is loaded");
    }

    /** 이식 다리 짝 열쇠: 이 월드(서버가 그 월드의 차원 타입을 찾는다). */
    @Override
    public Object furnacePortKey() { return world(); }

    /** 이 값의 월드(호환 모듈 전용). */
    public org.domi.furnace.api.world.World furnaceWorld() { return world(); }

    /** 차원 타입 키(minecraft:overworld …). */
    public String furnaceTypeKey() { return typeKey; }

    // 아래 읽기들은 이식 줄(5-level-chunk-storage.ports, value:v2·check=any)로 서버 차원 타입 값을 읽는다.
    public float ambientLight() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$ambientLight(this); }
    public boolean bedWorks() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$bedWorks(this); }
    public double coordinateScale() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$coordinateScale(this); }
    public boolean hasRaids() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$hasRaids(this); }
    public int logicalHeight() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$logicalHeight(this); }
    public int monsterSpawnBlockLightLimit() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$monsterSpawnBlockLightLimit(this); }
    public boolean natural() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$natural(this); }
    public boolean piglinSafe() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$piglinSafe(this); }
    public boolean respawnAnchorWorks() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$respawnAnchorWorks(this); }
    public boolean hasFixedTime() { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$hasFixedTime(this); }
    /** 바닐라 DimensionType#timeOfDay: 고정 시각이 있으면 그 값, 아니면 dayTime 으로 하늘 각도(0~1). */
    public float timeOfDay(long dayTime) { return org.domi.furnace.compat.nms.port.gen.LevelChunkStoragePorts.DimensionType$timeOfDay(this, dayTime); }

    private static final float[] MOON_BRIGHTNESS_PER_PHASE = {1.0F, 0.75F, 0.5F, 0.25F, 0.0F, 0.25F, 0.5F, 0.75F};

    /** 바닐라 DimensionType#moonPhase. */
    public int moonPhase(long time) { return (int) (time / 24000L % 8L + 8L) % 8; }

    /** 바닐라 DimensionType#moonBrightness. */
    public float moonBrightness(long time) { return MOON_BRIGHTNESS_PER_PHASE[moonPhase(time)]; }

    /** 바닐라 DimensionType#getStorageFolder: 차원 키의 저장 폴더(오버월드 = 월드 폴더, 엔드 = DIM1, 네더 = DIM-1, 그 밖은 dimensions/<이름공간>/<경로>). */
    public static java.nio.file.Path getStorageFolder(net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimensionKey, java.nio.file.Path levelFolder) {
        if (dimensionKey == net.minecraft.world.level.Level.OVERWORLD) return levelFolder;
        if (dimensionKey == net.minecraft.world.level.Level.END) return levelFolder.resolve("DIM1");
        if (dimensionKey == net.minecraft.world.level.Level.NETHER) return levelFolder.resolve("DIM-1");
        return levelFolder.resolve("dimensions").resolve(dimensionKey.location().getNamespace()).resolve(dimensionKey.location().getPath());
    }

    /** 바닐라 DimensionType.MonsterSettings: 피글린 안전·습격·몬스터 스폰 빛 시험·블록 빛 한계. */
    public record MonsterSettings(boolean piglinSafe, boolean hasRaids, net.minecraft.util.valueproviders.IntProvider monsterSpawnLightTest,
                                  int monsterSpawnBlockLightLimit) {}

    /** 서버 차원 타입의 나머지 값(고정 — 한 번 읽는다). */
    private volatile org.domi.furnace.api.internal.ChunkInternals.DimensionTypeExtras extras;
    private volatile MonsterSettings monsterSettings;

    private org.domi.furnace.api.internal.ChunkInternals.DimensionTypeExtras extras() {
        var e = extras;
        if (e == null) extras = e = org.domi.furnace.compat.nms.NmsChunks.bridge().dimensionTypeExtras(world());
        return e;
    }

    /** 바닐라 fixedTime: 고정 시각(네더 18000, 엔드 6000), 없으면 빈 값. */
    public java.util.OptionalLong fixedTime() {
        long t = extras().fixedTime();
        return t >= 0L ? java.util.OptionalLong.of(t) : java.util.OptionalLong.empty();
    }

    /** 바닐라 infiniburn: 그 위에서 불이 꺼지지 않는 블록 태그. */
    public net.minecraft.tags.TagKey<net.minecraft.world.level.block.Block> infiniburn() {
        return net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.BLOCK, net.minecraft.resources.ResourceLocation.parse(extras().infiniburn()));
    }

    /** 바닐라 effectsLocation: 클라이언트 하늘 효과 키(minecraft:overworld · the_nether · the_end). */
    public net.minecraft.resources.ResourceLocation effectsLocation() { return net.minecraft.resources.ResourceLocation.parse(extras().effects()); }

    /**
     * 바닐라 monsterSettings. 빛 시험은 범위가 한 값이면 {@code ConstantInt}(난수를 쓰지 않는다), 아니면 {@code UniformInt} — 바닐라 코덱이 읽는 모양과 같다.
     * 같은 차원 타입은 같은 객체.
     */
    public MonsterSettings monsterSettings() {
        var m = monsterSettings;
        if (m == null) {
            var e = extras();
            net.minecraft.util.valueproviders.IntProvider light = e.monsterSpawnLightMin() == e.monsterSpawnLightMax()
                    ? net.minecraft.util.valueproviders.ConstantInt.of(e.monsterSpawnLightMin())
                    : net.minecraft.util.valueproviders.UniformInt.of(e.monsterSpawnLightMin(), e.monsterSpawnLightMax());
            monsterSettings = m = new MonsterSettings(e.piglinSafe(), e.hasRaids(), light, e.monsterSpawnBlockLightLimit());
        }
        return m;
    }

    /** 바닐라 monsterSpawnLightTest: 몬스터가 스폰할 수 있는 가장 밝은 빛을 고른다. */
    public net.minecraft.util.valueproviders.IntProvider monsterSpawnLightTest() { return monsterSettings().monsterSpawnLightTest(); }

    public boolean hasCeiling() { return org.domi.furnace.compat.nms.NmsChunks.bridge().hasCeiling(world()); }

    public int minY() { return org.domi.furnace.compat.nms.NmsChunks.bridge().minY(world()); }

    public int height() { return org.domi.furnace.compat.nms.NmsChunks.bridge().height(world()); }

    public boolean hasSkyLight() { return org.domi.furnace.compat.nms.NmsChunks.bridge().hasSkyLight(world()); }

    public boolean ultraWarm() { return org.domi.furnace.compat.nms.NmsChunks.bridge().ultraWarm(world()); }
}
