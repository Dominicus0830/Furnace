package net.minecraft.world.level.dimension;

/**
 * 바닐라 차원 타입(Mojang 이름, T-203 — {@code ServerLevel#dimensionTypeRegistration()} 의 값). 높이·하늘빛·초고온만 그 월드에서 읽는다.
 * 같은 월드는 같은 객체다.
 */
public final class DimensionType implements org.domi.furnace.compat.nms.port.PortPeer {

    private final org.domi.furnace.api.world.World world;

    /** 호환 모듈 전용. */
    public DimensionType(org.domi.furnace.api.world.World world) { this.world = world; }

    /** 이식 다리 짝 열쇠: 이 월드(서버가 그 월드의 차원 타입을 찾는다). */
    @Override
    public Object furnacePortKey() { return world; }

    /** 이 값의 월드(호환 모듈 전용). */
    public org.domi.furnace.api.world.World furnaceWorld() { return world; }

    /** 차원 타입 키(minecraft:overworld …). */
    public String furnaceTypeKey() { return world.dimensionType(); }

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

    public boolean hasCeiling() { return org.domi.furnace.compat.nms.NmsChunks.bridge().hasCeiling(world); }

    public int minY() { return org.domi.furnace.compat.nms.NmsChunks.bridge().minY(world); }

    public int height() { return org.domi.furnace.compat.nms.NmsChunks.bridge().height(world); }

    public boolean hasSkyLight() { return org.domi.furnace.compat.nms.NmsChunks.bridge().hasSkyLight(world); }

    public boolean ultraWarm() { return org.domi.furnace.compat.nms.NmsChunks.bridge().ultraWarm(world); }
}
