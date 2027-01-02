package org.domi.furnace.compat.shimgen.o3;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.Lifecycle;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalLong;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.level.storage.LevelStorageSource;
import net.minecraft.world.level.storage.PlayerDataStorage;
import net.minecraft.world.level.storage.PrimaryLevelData;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsMappedRegistry;
import org.domi.furnace.test.FurnaceTestServer;

/** 층별 레지스트리·차원 종류·월드 폴더 저장소 — shim 쪽. {@link RegistriesStorageShellTest} 가 따로 된 로더에서 부른다. Paper 몸통에만 있는 멤버는 반사로 부른다. */
public final class ShimRegistriesStorageProbe {
    private ShimRegistriesStorageProbe() {}

    private static final List<String> OUT = new ArrayList<>();
    private static final Class<?>[] NONE = {};

    static void check(String what, Object expected, Object actual) {
        if (!Objects.deepEquals(expected, actual)) OUT.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 얇은 껍데기에 없어 이름으로 부르는 공개 메서드. */
    private static Object call(Object self, String name, Object... args) throws Exception {
        for (var m : self.getClass().getMethods()) if (m.getName().equals(name) && m.getParameterCount() == args.length) return m.invoke(self, args);
        throw new NoSuchMethodException(self.getClass().getName() + "." + name);
    }

    interface Body { void run() throws Exception; }

    private static void part(String name, Body body) {
        try {
            body.run();
        } catch (Throwable t) {
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            OUT.add(name + " threw: " + sw);
        }
    }

    private static void refused(String what, String type, Body body) {
        try {
            body.run();
            OUT.add(what + ": not refused");
        } catch (Throwable t) {
            check(what + " refused with", type, t.getClass().getSimpleName());
        }
    }

    public static List<String> run() {
        OUT.clear();
        FurnaceTestServer server = null;
        try {
            server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
            Bukkit.setServer(CraftServer.INSTANCE);
            ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            var s = server;
            part("random sequence", ShimRegistriesStorageProbe::randomSequence);
            part("directions", ShimRegistriesStorageProbe::directions);
            part("registry layers", ShimRegistriesStorageProbe::registryLayers);
            part("dimension type", ShimRegistriesStorageProbe::dimensionType);
            part("flat settings", () -> flatSettings(level));
            part("plugin folder", () -> pluginFolder(level));
            part("server folder", () -> serverFolder(level));
            part("weather", () -> weather(level));
            part("raid by number", () -> check("no raid of that number", null, call(call(level, "getRaids"), "get", 5)));
            part("level", () -> {
                check("region chunk shift", 6, level.moonrise$getRegionChunkShift());
                level.resetEmptyTime();
                s.tick(1);
            });
        } catch (Throwable t) {
            part("setup", () -> { throw t instanceof Exception x ? x : new RuntimeException(t); });
        } finally {
            if (server != null) server.close();
        }
        return List.copyOf(OUT);
    }

    @SuppressWarnings("unchecked")
    static <T> T call(Object self, Class<?> owner, String name, Class<?>[] types, Object... args) throws Exception {
        Method m = owner.getDeclaredMethod(name, types);
        m.setAccessible(true);
        try {
            return (T) m.invoke(self, args);
        } catch (InvocationTargetException e) {
            if (e.getCause() instanceof Exception x) throw x;
            throw e;
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T constant(Class<?> owner, String name) throws Exception {
        var f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return (T) f.get(null);
    }

    /** 이름 붙은 난수 순서(전리품이 쓴다): 상태를 저장했다 읽으면 이어지는 수가 같다. */
    private static void randomSequence() throws Exception {
        Class<?> c = Class.forName("net.minecraft.world.RandomSequence");
        Object seq = c.getConstructor(long.class, ResourceLocation.class).newInstance(42L, ResourceLocation.parse("test:one"));
        XoroshiroRandomSource random = (XoroshiroRandomSource) c.getMethod("random").invoke(seq);
        random.nextInt();
        Codec<Object> codec = constant(c, "CODEC");
        Tag saved = codec.encodeStart(NbtOps.INSTANCE, seq).getOrThrow();
        Object back = codec.parse(NbtOps.INSTANCE, saved).getOrThrow();
        XoroshiroRandomSource again = (XoroshiroRandomSource) c.getMethod("random").invoke(back);
        for (int i = 0; i < 5; i++) check("random sequence value " + i, random.nextLong(), again.nextLong());
    }

    /** 회전은 위쪽을 그 방향으로 옮기고, 받은 회전을 고쳐도 다음 값이 안 바뀐다. */
    private static void directions() {
        var ids = new java.util.HashSet<Integer>();
        for (var d : net.minecraft.core.Direction.values()) {
            var up = d.getRotation().transform(new org.joml.Vector3f(0.0F, 1.0F, 0.0F));
            check(d + " rotation", List.of(d.getStepX(), d.getStepY(), d.getStepZ()), List.of(Math.round(up.x), Math.round(up.y), Math.round(up.z)));
            d.getRotation().identity();
            check(d + " rotation is a copy", d.getRotation(), d.getRotation());
            ids.add(d.moonrise$uniqueId());
        }
        check("direction ids", 6, ids.size());
    }

    private static void registryLayers() {
        LayeredRegistryAccess<RegistryLayer> server = ((CraftServer) Bukkit.getServer()).getServer().registries();
        check("server composite", RegistryAccess.SERVER, server.compositeAccess());
        check("blocks are static", true, server.getLayer(RegistryLayer.STATIC).lookup(Registries.BLOCK).isPresent());
        check("biomes are not static", false, server.getLayer(RegistryLayer.STATIC).lookup(Registries.BIOME).isPresent());
        check("biomes come with world generation", true, server.getLayer(RegistryLayer.WORLDGEN).lookup(Registries.BIOME).isPresent());
        var loading = server.getAccessForLoading(RegistryLayer.DIMENSIONS);
        check("loading dimensions sees blocks", true, loading.lookup(Registries.BLOCK).isPresent());
        check("loading dimensions sees biomes", true, loading.lookup(Registries.BIOME).isPresent());
        var from = server.getAccessFrom(RegistryLayer.WORLDGEN);
        check("from world generation: no blocks", false, from.lookup(Registries.BLOCK).isPresent());
        check("from world generation: biomes", true, from.registries().anyMatch(e -> e.key().equals(Registries.BIOME)));

        LayeredRegistryAccess<String> mine = new LayeredRegistryAccess<>(List.of("a", "b", "c"));
        check("a new one is empty", 0L, mine.compositeAccess().registries().count());
        RegistryAccess.Frozen blocks = server.getLayer(RegistryLayer.STATIC);
        LayeredRegistryAccess<String> filled = mine.replaceFrom("b", blocks);
        check("the filled layer", true, filled.getLayer("b").lookup(Registries.BLOCK).isPresent());
        check("the original stays empty", false, mine.getLayer("b").lookup(Registries.BLOCK).isPresent());
        check("composite of the filled one", true, filled.compositeAccess().lookup(Registries.BLOCK).isPresent());
        refused("the same registry twice", "IllegalStateException", () -> mine.replaceFrom("a", blocks, blocks));
        refused("too many layers", "IllegalStateException", () -> mine.replaceFrom("c", blocks, blocks));
        refused("an unknown layer", "IllegalStateException", () -> mine.getLayer("z"));
    }

    /** 바닐라 ConstantInt 는 같은 수라도 객체가 다르면 다르다. */
    private static final ConstantInt SEVEN = ConstantInt.of(7);

    private static DimensionType made(int minY, int height, OptionalLong time) {
        return new DimensionType(time, true, false, true, false, 4.0, false, true, minY, height, height, TagKey.create(Registries.BLOCK, ResourceLocation.parse("infiniburn_overworld")),
                ResourceLocation.parse("the_end"), 0.25F, new DimensionType.MonsterSettings(true, false, SEVEN, 3));
    }

    /** 서버 평지 월드의 설정: 시험 월드는 기반암·흙 2·잔디에 평원이다. */
    private static void flatSettings(ServerLevel level) {
        var generator = (net.minecraft.world.level.levelgen.FlatLevelSource) level.getChunkSource().getGenerator();
        var settings = generator.settings();
        check("same settings object", true, settings == generator.settings());
        List<String> layers = new java.util.ArrayList<>();
        for (var l : settings.getLayersInfo()) layers.add(l.toString());
        check("flat layers", List.of("minecraft:bedrock", "2*minecraft:dirt", "minecraft:grass_block"), layers);
    }

    private static void dimensionType() throws Exception {
        DimensionType d = made(-32, 128, OptionalLong.empty());
        check("made min y", -32, d.minY());
        check("made height", 128, d.height());
        check("made coordinate scale", 4.0, d.coordinateScale());
        check("made ultra warm", true, d.ultraWarm());
        check("made piglin safe", true, d.piglinSafe());
        check("made raids", false, d.hasRaids());
        check("made block light limit", 3, d.monsterSpawnBlockLightLimit());
        check("made effects", ResourceLocation.parse("the_end"), d.effectsLocation());
        check("noon", 0.0F, d.timeOfDay(6000L));
        check("fixed time", made(0, 16, OptionalLong.of(6000L)).timeOfDay(100L), d.timeOfDay(6000L));
        check("same values are equal", d, made(-32, 128, OptionalLong.empty()));
        check("same values hash alike", d.hashCode(), made(-32, 128, OptionalLong.empty()).hashCode());
        check("other values differ", false, d.equals(made(0, 128, OptionalLong.empty())));
        Codec<DimensionType> codec = constant(DimensionType.class, "DIRECT_CODEC");
        Tag saved = codec.encodeStart(NbtOps.INSTANCE, d).getOrThrow();
        check("saved height", 128, ((CompoundTag) saved).getInt("height"));
        check("codec round trip", d.toString(), codec.parse(NbtOps.INSTANCE, saved).getOrThrow().toString());
        refused("too low a world", "IllegalStateException", () -> made(0, 8, OptionalLong.empty()));
        refused("not a multiple of 16", "IllegalStateException", () -> made(8, 32, OptionalLong.empty()));
        refused("above the limit", "IllegalStateException", () -> made(2016, 32, OptionalLong.empty()));
    }

    @SuppressWarnings("unchecked")
    private static PrimaryLevelData data(ServerLevel level, String name) throws Exception {
        var settings = new LevelSettings(name, GameType.CREATIVE, false, Difficulty.HARD, true, new GameRules(net.minecraft.world.flag.FeatureFlags.VANILLA_SET), WorldDataConfiguration.DEFAULT);
        var d = new PrimaryLevelData(settings, new WorldOptions(77L, true, false), PrimaryLevelData.SpecialWorldProperty.NONE, Lifecycle.stable());
        var stems = new NmsMappedRegistry<LevelStem>((net.minecraft.resources.ResourceKey<net.minecraft.core.Registry<LevelStem>>) (net.minecraft.resources.ResourceKey<?>) Registries.LEVEL_STEM);
        stems.add(ResourceLocation.parse("overworld"), new LevelStem(Holder.direct(made(0, 64, OptionalLong.empty())), level.getChunkSource().getGenerator()));
        d.customDimensions = stems;
        return d;
    }

    /** 플러그인이 따로 연 월드 폴더: Paper 처럼 잠그고, 쓰고, 읽고, 백업하고, 지운다. */
    private static void pluginFolder(ServerLevel level) throws Exception {
        Path root = Files.createTempDirectory("furnace-levels");
        LevelStorageSource source = LevelStorageSource.createDefault(root.resolve("worlds"));
        LevelStorageSource.LevelStorageAccess a = source.createAccess("mine", LevelStem.OVERWORLD);
        Path dir = root.resolve("worlds/mine");
        check("folder and lock made", true, Files.isRegularFile(dir.resolve("session.lock")));
        refused("a second handle on a locked folder", "OverlappingFileLockException", () -> source.createAccess("mine", LevelStem.OVERWORLD));
        check("no data yet", false, call(a, LevelStorageSource.LevelStorageAccess.class, "hasWorldData", NONE));

        PrimaryLevelData made = data(level, "first name");
        made.setSpawn(new BlockPos(5, 70, -9), 90F);
        made.setGameTime(1234L);
        made.setRaining(true);
        made.setRainTime(55);
        made.setModdedInfo("somebrand", true);
        made.setWanderingTraderSpawnDelay(12);
        call(a, LevelStorageSource.LevelStorageAccess.class, "saveDataTag", new Class<?>[] {RegistryAccess.class, net.minecraft.world.level.storage.WorldData.class},
                RegistryAccess.SERVER, made);
        check("level.dat written", true, Files.isRegularFile(dir.resolve("level.dat")));
        Dynamic<?> tag = call(a, LevelStorageSource.LevelStorageAccess.class, "getDataTag", NONE);
        PrimaryLevelData back = PrimaryLevelData.parse(tag, made.getLevelSettings(), PrimaryLevelData.SpecialWorldProperty.FLAT, made.worldGenOptions(), Lifecycle.stable());
        check("spawn", new BlockPos(5, 70, -9), back.getSpawnPos());
        check("spawn angle", 90F, back.getSpawnAngle());
        check("game time", 1234L, back.getGameTime());
        check("raining", true, back.isRaining());
        check("rain time", 55, back.getRainTime());
        check("brands", java.util.Set.of("somebrand"), back.getKnownServerBrands());
        check("modded", true, back.wasModded());
        check("trader delay", 12, back.getWanderingTraderSpawnDelay());
        check("not initialized", false, back.isInitialized());
        check("flat from the caller", true, back.isFlatWorld());
        check("border size", 5.9999968E7, call(back.getWorldBorder(), "getSize"));
        check("level name on disk", "first name", tag.get("LevelName").asString(""));

        call(a, LevelStorageSource.LevelStorageAccess.class, "renameLevel", new Class<?>[] {String.class}, "second name");
        check("renamed", "second name", ((Dynamic<?>) call(a, LevelStorageSource.LevelStorageAccess.class, "getDataTag", NONE)).get("LevelName").asString(""));
        check("the old file is kept", true, Files.isRegularFile(dir.resolve("level.dat_old")));
        check("restore from the old file", true, a.restoreLevelDataFromOld());
        check("the first name is back", "first name", ((Dynamic<?>) call(a, LevelStorageSource.LevelStorageAccess.class, "getDataTag", NONE)).get("LevelName").asString(""));

        PlayerDataStorage players = a.createPlayerStorage();
        check("player folder", a.getLevelPath(LevelResource.PLAYER_DATA_DIR).toFile(), players.getPlayerDir());
        String id = java.util.UUID.randomUUID().toString();
        check("nobody saved", false, players.load("Nobody", id).isPresent());
        CompoundTag stored = new CompoundTag();
        stored.putInt("DataVersion", org.domi.furnace.api.GameVersion.DATA_VERSION);
        stored.putString("mark", "hello");
        net.minecraft.nbt.NbtIo.writeCompressed(stored, players.getPlayerDir().toPath().resolve(id + ".dat"));
        check("a saved player", "hello", players.load("Nobody", id).map(t -> t.getString("mark")).orElse(null));

        long backup = call(a, LevelStorageSource.LevelStorageAccess.class, "makeWorldBackup", NONE);
        check("backup made", true, backup > 0 && Files.isDirectory(root.resolve("backups")));
        a.deleteLevel();
        check("folder deleted", false, Files.exists(dir));
        refused("a deleted level", "IllegalStateException", () -> call(a, LevelStorageSource.LevelStorageAccess.class, "getDataTag", NONE));
        try (var again = source.createAccess("mine", LevelStem.OVERWORLD)) {
            check("the name can be used again", true, Files.isDirectory(dir));
        }
    }

    /** 서버 월드의 손잡이: 읽기는 되고, level.dat 을 바꾸거나 폴더를 지우는 것은 거절한다. */
    private static void serverFolder(ServerLevel level) throws Exception {
        var a = level.convertable;
        check("player storage is the server's", org.domi.furnace.compat.nms.NmsPlayerFiles.playerIo(null), a.createPlayerStorage());
        refused("delete the running world", "UnsupportedNmsCall", a::deleteLevel);
        CompoundTag tag = level.serverLevelData.createTag(RegistryAccess.SERVER, null);
        check("tag: level name", level.getWorld().getName(), tag.getString("LevelName"));
        check("tag: day time", level.getWorld().getFullTime(), tag.getLong("DayTime"));
        check("tag: spawn", level.serverLevelData.getSpawnPos().getX(), tag.getInt("SpawnX"));
        check("tag: version", org.domi.furnace.api.GameVersion.DATA_VERSION, tag.getInt("DataVersion"));
        check("tag: rules", "true", tag.getCompoundOrEmpty("GameRules").getStringOr("doDaylightCycle", ""));
        check("tag: border", level.getWorldBorder().getSize(), tag.getDouble("BorderSize"));
        check("tag: difficulty", (byte) ((net.minecraft.world.Difficulty) call(level, "getDifficulty")).getId(), tag.getByte("Difficulty"));
    }

    private static void weather(ServerLevel level) throws Exception {
        level.setRainLevel(0.5F);
        level.setThunderLevel(2.0F);
        check("rain level", 0.5F, call(level, "getRainLevel", 1.0F));
        check("thunder level is capped and follows the rain", 0.5F, call(level, "getThunderLevel", 1.0F));
        level.setRainLevel(0.0F);
        level.setThunderLevel(0.0F);
        check("rain off", 0.0F, call(level, "getRainLevel", 1.0F));
    }
}
