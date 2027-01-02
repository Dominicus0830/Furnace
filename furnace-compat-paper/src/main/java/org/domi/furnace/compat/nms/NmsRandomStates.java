package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.RandomState;
import org.domi.furnace.api.Furnace;
import org.domi.furnace.api.world.World;

/**
 * 월드의 생성 난수 상태({@code ServerChunkCache#randomState()}) — 바닐라 {@code ChunkMap} 생성자와 같은 길로 만든다:
 * 노이즈 생성기면 그 노이즈 설정, 아니면(평지·디버그) {@code NoiseGeneratorSettings.dummy()} 로 {@code RandomState.create(설정, 노이즈 조회기, 시드)}.
 * {@code create}·생성자·노이즈 엮기는 Paper 몸통 그대로(전체 껍데기가 옮겨 온 것)라 노이즈·기후·광맥 난수 값이 Paper 와 같다 — 서버 생성기(같은 바닐라 데이터의
 * 바닐라 식 이식)와 같은 값인지는 {@code NmsRandomStateShellTest} 가 대조한다.
 * <p>
 * 껍데기가 없는 축소 빌드(일반 시험)에는 Paper {@code create} 가 없다 — 그때는 월드 손잡이만 가진 상태(칸은 null)다.
 */
public final class NmsRandomStates {

    private NmsRandomStates() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("Furnace");

    /** Paper {@code RandomState.create(NoiseGeneratorSettings, HolderGetter, long)} — 손 shim 에 없고 껍데기가 옮겨 온 정적 메서드라 이름으로 찾는다. */
    private static final MethodHandle CREATE = find();

    private static MethodHandle find() {
        try {
            return MethodHandles.publicLookup().findStatic(RandomState.class, "create",
                    MethodType.methodType(RandomState.class, NoiseGeneratorSettings.class, HolderGetter.class, long.class));
        } catch (NoSuchMethodException | IllegalAccessException e) {
            return null;   // 껍데기 없음
        }
    }

    /** Paper 몸통으로 만든 상태를 쓸 수 있는가(전체 껍데기가 실렸는가). */
    public static boolean paperBodies() { return CREATE != null; }

    /** 월드의 새 생성 난수 상태. 같은 월드에 한 번만 부른다(ServerChunkCache 가 붙잡는다). */
    public static RandomState create(World world) {
        MethodHandle c = CREATE;
        if (c == null) return new RandomState(world);
        NoiseGeneratorSettings settings;
        try {
            net.minecraft.core.Holder<NoiseGeneratorSettings> held = NmsNoiseData.worldSettings(world);
            if (held == null) return new RandomState(world);
            settings = held.value();
        } catch (UnsupportedNmsCall e) {
            // 부트스트랩 몸통 하나가 껍데기에 없음(껍데기 판이 낡음) — 손잡이만으로(구조물 생성 같은 손 길은 산다)
            LOG.debug("RandomState: Paper worldgen bootstrap unavailable, keeping the world handle only", e);
            return new RandomState(world);
        }
        RandomState r;
        try {
            r = (RandomState) c.invokeExact(settings, (HolderGetter) NmsNoiseData.noises(), world.seed());
        } catch (UnsupportedNmsCall e) {
            LOG.debug("RandomState: Paper RandomState.create unavailable, keeping the world handle only", e);
            return new RandomState(world);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
        r.furnaceBindWorld(world);
        return r;
    }

    /** CraftBukkit 이 Bukkit 생성기로 감싼 것이면 안쪽 생성기. 감싸는 클래스는 전체 껍데기에만 있어 이름으로 찾는다. */
    private static net.minecraft.world.level.chunk.ChunkGenerator delegate(net.minecraft.world.level.chunk.ChunkGenerator generator) {
        if (!generator.getClass().getName().equals("org.bukkit.craftbukkit.generator.CustomChunkGenerator")) return generator;
        try {
            return (net.minecraft.world.level.chunk.ChunkGenerator) generator.getClass().getMethod("getDelegate").invoke(generator);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /**
     * 플러그인이 준 생성기의 난수 상태 — 바닐라 {@code ChunkMap} 생성자 그대로: 노이즈 생성기면 그 설정, 아니면 {@code dummy()}, 시드는 레벨의 것.
     * CraftBukkit 이 감싼 생성기({@code CustomChunkGenerator})는 안쪽 생성기로 본다.
     */
    public static RandomState of(net.minecraft.world.level.chunk.ChunkGenerator generator, net.minecraft.server.level.ServerLevel level) {
        World world = level.getWorld().furnaceHandle();
        var inner = delegate(generator);
        if (CREATE == null || inner.furnaceWorld() != null && inner.furnaceWorld().seed() == world.seed()) return create(CREATE == null ? world : inner.furnaceWorld());
        NoiseGeneratorSettings settings = inner instanceof net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator n ? n.settings.value() : NoiseGeneratorSettings.dummy();
        RandomState r;
        try {
            r = (RandomState) CREATE.invokeExact(settings, (HolderGetter) NmsNoiseData.noises(), level.getSeed());
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
        r.furnaceBindWorld(world);
        return r;
    }
}
