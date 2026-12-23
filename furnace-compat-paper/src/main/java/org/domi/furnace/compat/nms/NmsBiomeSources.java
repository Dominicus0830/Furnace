package org.domi.furnace.compat.nms;

import com.google.gson.JsonParser;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import org.bukkit.craftbukkit.CraftWorld;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.world.World;
import org.domi.furnace.compat.paper.Compat;

/**
 * 월드 생성기의 바이옴 원천({@code ChunkGenerator#getBiomeSource()})을 바닐라와 같은 클래스로 준다(2026-12-23): 서버 생성기의 {@code biome_source} 정의를 Paper
 * 코덱으로 풀어 {@code MultiNoiseBiomeSource}·{@code TheEndBiomeSource}·{@code FixedBiomeSource}·{@code CheckerboardColumnBiomeSource} 가 된다.
 * 값은 그 클래스의 Paper 몸통이 받은 기후 표본기로 계산한다 — 서버 생성기와 같은 바이옴인지는 {@code BiomeSourceShellTest} 가 대조한다.
 *
 * <p>{@code MultiNoiseBiomeSource} 는 기후가 두 바이옴에서 똑같이 먼 칸에서 앞서 고른 바이옴을 남긴다(바닐라 {@code Climate.RTree} 의 스레드별 마지막 결과).
 * 묻는 차례에 따라 답이 달라지는 자리라, 그 월드의 표본기로 물으면 서버 생성기가 고른 바이옴을 준다. 월드에 실제로 놓이는 바이옴·요새 자리와 맞아야 한다.
 */
public final class NmsBiomeSources {

    private NmsBiomeSources() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    /** 그 월드의 바이옴 원천. Paper 몸통이나 코덱 라이브러리가 없거나 Paper 가 모르는 정의면 null. */
    public static BiomeSource of(World world) {
        if (!NmsRandomStates.paperBodies() || !NmsDfu.visible()) return null;
        try {
            String json = org.domi.furnace.compat.CompatInternals.get().scratchWorlds().biomeSource(world);
            if (json == null) return null;
            BiomeSource source = NmsFeatureCodecs.decodeBiomeSource(JsonParser.parseString(json).getAsJsonObject());
            source.furnaceBindWorld(world);
            if (source instanceof MultiNoiseBiomeSource multi) NmsBoundCalls.bind(multi, new ServerBiomes(multi, world));
            return source;
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("BiomeSource: keeping the plain world view of {}", world, e);
            return null;
        }
    }

    /** 서버 월드에 묶인 원천의 {@code getNoiseBiome(x, y, z, 표본기)}. */
    private static final class ServerBiomes implements NmsBoundView {

        private final MultiNoiseBiomeSource source;
        private final World world;
        /** 그 월드의 표본기로 확인된 것(물을 때마다 월드를 찾지 않게). */
        private volatile Climate.Sampler own;

        ServerBiomes(MultiNoiseBiomeSource source, World world) {
            this.source = source;
            this.world = world;
        }

        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) { throw new UnsupportedOperationException(key); }

        @Override
        public void furnaceSetBoundField(String key, Object value) { throw new UnsupportedOperationException(key); }

        @Override
        public Object furnaceBoundCall(String key, Object[] args) {
            int x = (int) args[0], y = (int) args[1], z = (int) args[2];
            Climate.Sampler sampler = (Climate.Sampler) args[3];
            if (sampler != own) {
                if (sampler != worldSampler()) return source.getNoiseBiome(sampler.sample(x, y, z));   // 플러그인이 만든 표본기
                own = sampler;
            }
            return NmsChunks.biome(org.domi.furnace.compat.CompatInternals.get().generators().nativeNoiseBiome(world, x, y, z));
        }

        private Climate.Sampler worldSampler() {
            return ((CraftWorld) Compat.world(world)).getHandle().getChunkSource().randomState().furnaceSampler();
        }
    }
}
