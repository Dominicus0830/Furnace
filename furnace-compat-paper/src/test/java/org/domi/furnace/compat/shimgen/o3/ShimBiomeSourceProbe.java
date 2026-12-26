package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.server.world.gen.NoiseWorldSource;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 월드 생성기의 바이옴 원천과 노이즈 레지스트리(2026-12-23) — shim 쪽. {@link BiomeSourceShellTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 서버 월드의 {@code getBiomeSource()} 가 바닐라와 같은 클래스이고, 그 클래스의 Paper 계산이 서버 생성기가 고른 바이옴과 같은지 본다.
 */
public final class ShimBiomeSourceProbe {

    static final long SEED = 7_331_090_211L;

    private ShimBiomeSourceProbe() {}

    static void check(List<String> out, String what, Object expected, Object actual) { ShimBlockEntityStateProbe.check(out, what, expected, actual); }

    static Object call(Object self, String name, Object... args) throws Exception { return ShimBlockComponentsProbe.call(self, name, args); }

    public static List<String> run() throws Exception {
        List<String> out = new ArrayList<>();
        FurnaceTestServer server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).multiWorld(true).seed(SEED)
                .generator((b, r) -> NoiseWorldSource.overworld(SEED, b, r, "minecraft:overworld"), 100).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            ShimBlockEntityStateProbe.part(out, "overworld", () -> source(out, Bukkit.getWorlds().get(0), "MultiNoiseBiomeSource", 30, -16, 80));
            ShimBlockEntityStateProbe.part(out, "nether", () -> source(out, world("probe_nether", World.Environment.NETHER, null), "MultiNoiseBiomeSource", 4, 0, 32));
            ShimBlockEntityStateProbe.part(out, "end", () -> source(out, world("probe_end", World.Environment.THE_END, null), "TheEndBiomeSource", 3, 0, 64));
            ShimBlockEntityStateProbe.part(out, "flat", () -> source(out, world("probe_flat", World.Environment.NORMAL, WorldType.FLAT), "FixedBiomeSource", 1, -16, 80));
            ShimBlockEntityStateProbe.part(out, "registries", () -> registries(out));
            ShimBlockEntityStateProbe.part(out, "chat types", () -> chatTypes(out));
        } finally {
            server.close();
        }
        return out;
    }

    private static World world(String name, World.Environment env, WorldType type) {
        WorldCreator c = new WorldCreator(name).environment(env).seed(SEED);
        if (type != null) c.type(type);
        return c.createWorld();
    }

    private static void source(List<String> out, World world, String type, int kinds, int minY, int maxY) throws Exception {
        ServerLevel level = ((CraftWorld) world).getHandle();
        var generator = level.getChunkSource().getGenerator();
        BiomeSource source = generator.getBiomeSource();
        check(out, type + " class", type, source.getClass().getSimpleName());
        check(out, type + " same object", true, source == generator.getBiomeSource());
        var generators = Furnace.server().internals().generators();
        var handle = ((CraftWorld) world).furnaceHandle();
        check(out, type + " world", handle, source.furnaceWorld());
        @SuppressWarnings("unchecked") Set<Holder<?>> possible = (Set<Holder<?>>) call(source, "possibleBiomes");
        check(out, type + " possible biomes", new TreeSet<>(generators.nativePossibleBiomes(handle)), new TreeSet<>(possible.stream().map(ShimBiomeSourceProbe::name).toList()));
        Climate.Sampler sampler = (Climate.Sampler) call(level.getChunkSource().randomState(), "sampler");
        java.util.Random pick = new java.util.Random(SEED);
        Set<String> seen = new TreeSet<>();
        // 월드의 표본기와 칸이 같은 다른 객체: 서버에 묻지 않고 Paper 몸통이 계산한다
        var parts = new ArrayList<Object>();
        for (var c : Climate.Sampler.class.getRecordComponents()) parts.add(call(sampler, c.getName()));
        Climate.Sampler own = (Climate.Sampler) Climate.Sampler.class.getDeclaredConstructors()[0].newInstance(parts.toArray());
        int wrong = 0, computed = 0;
        for (int i = 0; i < 4000; i++) {
            int x = pick.nextInt(8000) - 4000, z = pick.nextInt(8000) - 4000, y = minY + pick.nextInt(maxY - minY);
            String mine = name((Holder<?>) source.getNoiseBiome(x, y, z, sampler)), theirs = generators.nativeNoiseBiome(handle, x, y, z);
            seen.add(mine);
            // 두 바이옴에서 똑같이 먼 칸은 묻는 차례에 달렸다 — 드물다
            if (!name(source.getNoiseBiome(x, y, z, own)).equals(theirs)) computed++;
            if (!mine.equals(theirs) && wrong++ < 5) out.add(type + " at " + x + "," + y + "," + z + ": " + mine + ", server " + theirs);
        }
        check(out, type + " wrong biomes", 0, wrong);
        if (computed > 4) out.add(type + " computes " + computed + " of 4000 biomes differently from the server");
        if (seen.size() < kinds) out.add(type + " compared only " + seen);
    }

    private static String name(Holder<?> h) { return h.unwrapKey().get().location().toString(); }

    /** 채팅 종류: 종류 이름으로 묶고(바닐라 {@code ChatType.bind}) 보낸 사람 이름을 넣은 글을 만든다. */
    private static void chatTypes(List<String> out) throws Exception {
        var access = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle().registryAccess();
        Class<?> type = Class.forName("net.minecraft.network.chat.ChatType");
        Object bound = call(type, "bind", type.getField("CHAT").get(null), access, net.minecraft.network.chat.Component.literal("Domi"));
        var text = (net.minecraft.network.chat.Component) call(bound, "decorate", net.minecraft.network.chat.Component.literal("hi"));
        check(out, "decorated chat", "translation{key='chat.type.text', args=[literal{Domi}, literal{hi}]}", text.getContents().toString());
    }

    /** 노이즈 레지스트리 넷과 프리셋·차원 줄기: 바닐라 내장 이름이 모두 있고, 손잡이가 값에 묶여 있다. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void registries(List<String> out) throws Exception {
        var access = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle().registryAccess();
        int[] sizes = {60, 35, 7, 2, 6, 9, 7, 3};
        String[] names = {"noise", "density_function", "noise_settings", "multi_noise_biome_source_parameter_list", "world_preset", "flat_level_generator_preset", "enchantment_provider", "dimension"};
        for (int i = 0; i < names.length; i++) {
            Registry<Object> r = (Registry) access.registryOrThrow((ResourceKey) ResourceKey.createRegistryKey(new ResourceLocation(i < 6 ? "worldgen/" + names[i] : names[i])));
            check(out, names[i] + " size", sizes[i], r.keySet().size());
            for (Object value : r) check(out, names[i] + " " + r.getKey(value), true, r.getHolder(net.minecraft.resources.ResourceKey.create(r.key(), r.getKey(value))).get().isBound());
            check(out, names[i] + " listed", 1L, access.registries().filter(e -> e.value() == r).count());
        }
        Registry<Object> settings = (Registry) access.registryOrThrow((ResourceKey) ResourceKey.createRegistryKey(new ResourceLocation("worldgen/noise_settings")));
        var generator = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle().getChunkSource().getGenerator();
        check(out, "the generator holds the registered settings", settings.getHolder(net.minecraft.resources.ResourceKey.create(settings.key(), new ResourceLocation("overworld"))).get(), call(generator, "generatorSettings"));
    }
}
