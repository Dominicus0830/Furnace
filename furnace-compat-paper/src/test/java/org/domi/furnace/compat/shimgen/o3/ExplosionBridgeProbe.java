package org.domi.furnace.compat.shimgen.o3;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 폭발 결과 다리(2026-12-20) — shim 쪽. {@link ExplosionBridgeShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다.
 * 기대값은 바닐라·Paper 1.21.1 Level#explode·ServerLevel#explode 의 규칙이다:
 * <ul>
 *   <li>TNT 폭발은 흙을 부수고 터진 칸 목록(getToBlow)에 중심 칸이 있다(6인자판 → ServerLevel 판).</li>
 *   <li>블록을 건드리지 않는(NONE) 폭발: ServerLevel 판은 끝난 뒤 목록을 비우고, Level 의 입자 인자판은 목록을 그대로 둔다. 둘 다 블록은 그대로.</li>
 *   <li>가까운 플레이어는 맞은 플레이어 목록(getHitPlayers)에 밀림 벡터와 함께 들어간다.</li>
 *   <li>플러그인 계산기가 shouldBlockExplode 를 덮으면 서버 폭발이 되불러 아무 칸도 터지지 않는다.</li>
 *   <li>폭발 꼴이 아닌 피해 출처는 그 출처 그대로 대상이 맞는다(바닐라 entity.hurt(this.damageSource, …)).</li>
 *   <li>옵션 있는 입자·직접 정의 소리는 바닐라 코덱대로 폭발 패킷에 실린다.</li>
 *   <li>드래곤 부위가 맞으면 계산기가 그 부위 객체(EnderDragonPart, 부모 = 드래곤)로 불린다.</li>
 * </ul>
 */
public final class ExplosionBridgeProbe {
    static FurnaceTestServer server;
    static ServerLevel level;
    static org.domi.furnace.api.world.BlockPos at;

    private ExplosionBridgeProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static void fillDirt(BlockPos c) {
        server.execute("fill " + (c.getX() - 1) + " " + (c.getY() - 1) + " " + (c.getZ() - 1) + " " + (c.getX() + 1) + " " + (c.getY() + 1) + " " + (c.getZ() + 1)
                + " minecraft:dirt");
    }

    static boolean air(BlockPos p) { return on(() -> level.getBlockState(p).isAir()); }

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Blaster");
            server.tick(3);
            var bukkit = (CraftPlayer) Compat.player(tp.player());
            ServerPlayer player = bukkit.getHandle();
            var loc = tp.player().location();
            int px = (int) Math.floor(loc.x()), py = (int) Math.floor(loc.y()), pz = (int) Math.floor(loc.z());
            at = new org.domi.furnace.api.world.BlockPos(px, py, pz);
            level = ((CraftWorld) bukkit.getWorld()).getHandle();
            MethodHandle explode6 = MethodHandles.publicLookup().findVirtual(Level.class, "explode",
                    MethodType.methodType(Explosion.class, Entity.class, double.class, double.class, double.class, float.class, Level.ExplosionInteraction.class));

            // 1. TNT 폭발(6인자판 → ServerLevel 판): 흙이 부서지고 중심 칸이 목록에 있다
            BlockPos c1 = new BlockPos(px + 12, py + 5, pz + 12);
            fillDirt(c1);
            Explosion e1 = on(() -> invoke(explode6, level, null, c1.getX() + 0.5, c1.getY() + 0.5, c1.getZ() + 0.5, 2.0F, Level.ExplosionInteraction.TNT));
            check(out, "tnt not canceled", false, e1.wasCanceled);
            check(out, "tnt toBlow has center", true, e1.getToBlow().contains(c1));
            check(out, "tnt center broken", true, air(c1));
            check(out, "tnt far player not hit", true, e1.getHitPlayers().isEmpty());

            // 2. NONE: ServerLevel 판은 목록을 비우고 블록은 그대로
            BlockPos c2 = new BlockPos(px - 12, py + 5, pz + 12);
            fillDirt(c2);
            Explosion e2 = on(() -> invoke(explode6, level, null, c2.getX() + 0.5, c2.getY() + 0.5, c2.getZ() + 0.5, 2.0F, Level.ExplosionInteraction.NONE));
            check(out, "keep (server level) toBlow cleared", true, e2.getToBlow().isEmpty());
            check(out, "keep (server level) center kept", false, air(c2));
            //    Level 의 입자 인자판(ServerLevel 이 덮지 않는 판)은 목록을 그대로 둔다
            Explosion e3 = on(() -> level.explode(null, null, null, c2.getX() + 0.5, c2.getY() + 0.5, c2.getZ() + 0.5, 2.0F, false,
                    Level.ExplosionInteraction.NONE, true, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, ex -> { }));
            check(out, "keep (level) toBlow kept", true, e3.getToBlow().contains(c2));
            check(out, "keep (level) center kept", false, air(c2));

            // 3. 가까운 플레이어: 맞은 플레이어 목록에 밀림 벡터
            Explosion e4 = on(() -> invoke(explode6, level, null, loc.x() + 1.5, loc.y() + 0.5, loc.z(), 2.0F, Level.ExplosionInteraction.NONE));
            var kb = e4.getHitPlayers().get(player);
            check(out, "near player hit", true, kb != null);
            if (kb != null) check(out, "knockback points away from the center (x)", true, kb.x < 0.0);

            // 4. 플러그인 계산기 되부르기: shouldBlockExplode 가 거짓이면 아무 칸도 터지지 않는다
            BlockPos c5 = new BlockPos(px + 12, py + 5, pz - 12);
            fillDirt(c5);
            int[] calls = {0};
            ExplosionDamageCalculator noBlocks = new ExplosionDamageCalculator() {
                @Override
                public boolean shouldBlockExplode(Explosion explosion, BlockGetter world, BlockPos pos, BlockState state, float power) {
                    calls[0]++;
                    return false;
                }
            };
            Explosion e5 = on(() -> level.explode(null, null, noBlocks, c5.getX() + 0.5, c5.getY() + 0.5, c5.getZ() + 0.5, 2.0F, false,
                    Level.ExplosionInteraction.TNT, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, ex -> { }));
            check(out, "calculator called back", true, calls[0] > 0);
            check(out, "calculator toBlow empty", true, e5.getToBlow().isEmpty());
            check(out, "calculator center kept", false, air(c5));

            // 5. 폭발 꼴이 아닌 피해 출처(magic): 바닐라 entity.hurt(this.damageSource, …) 처럼 그 출처로 맞고, 블록도 부서진다
            BlockPos c6 = new BlockPos(px - 12, py + 5, pz - 12);
            fillDirt(c6);
            var pigAt = new org.domi.furnace.api.world.Location(tp.player().location().world(), c6.getX() + 0.5, c6.getY() + 2, c6.getZ() + 0.5, 0f, 0f);
            var pig = server.await(server.overworld().spawnEntity("minecraft:pig", pigAt));
            var bukkitPig = (org.bukkit.entity.LivingEntity) Compat.entity(pig);
            double before = on(bukkitPig::getHealth);
            List<String> pigCauses = new java.util.concurrent.CopyOnWriteArrayList<>();
            var sub = server.api().events().subscribe(server.plugin(CompatTestPlugin.class), org.domi.furnace.api.event.entity.EntityDamageEvent.class, ev -> {
                if (ev.entity().uniqueId().equals(pig.uniqueId())) pigCauses.add(ev.cause());
            });
            Explosion e6 = on(() -> level.explode(null, level.damageSources().magic(), null, c6.getX() + 0.5, c6.getY() + 1.5, c6.getZ() + 0.5, 2.0F, false,
                    Level.ExplosionInteraction.TNT, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, ex -> { }));
            check(out, "magic damage explosion not canceled", false, e6.wasCanceled);
            check(out, "magic damage explosion broke blocks", true, air(c6));
            check(out, "pig hurt by the magic explosion", true, on(bukkitPig::getHealth) < before);
            sub.unsubscribe();
            check(out, "pig damage type", List.of("minecraft:magic"), pigCauses);

            // 6. 옵션 있는 입자(먼지)·직접 정의 소리(고정 범위): 바닐라 코덱대로 폭발 패킷에 실린다
            tp.clearReceived();
            var dust = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1.0F, 0.0F, 0.0F), 2.0F);
            var direct = net.minecraft.core.Holder.direct(net.minecraft.sounds.SoundEvent.createFixedRangeEvent(
                    net.minecraft.resources.ResourceLocation.parse("myplugin:boom"), 32.0F));
            on(() -> level.explode(null, null, null, loc.x() + 3.5, loc.y() + 0.5, loc.z(), 1.0F, false,
                    Level.ExplosionInteraction.NONE, dust, ParticleTypes.EXPLOSION_EMITTER, direct, ex -> { }));
            var pkt = tp.awaitPacket(org.domi.furnace.api.packet.PacketTypes.Clientbound.EXPLODE, x -> x.sound().equals("myplugin:boom"));
            check(out, "packet small particle", new org.domi.furnace.api.particle.Particle.Dust(1.0F, 0.0F, 0.0F, 2.0F), pkt.smallParticles());
            check(out, "packet large particle", org.domi.furnace.api.particle.Particle.of("minecraft:explosion_emitter"), pkt.largeParticles());
            check(out, "packet direct sound", true, pkt.directSound());
            check(out, "packet sound range", 32.0F, pkt.soundRange());

            // 7. 드래곤: Paper 규칙(기본)은 getEntityDamageAmount 를 드래곤으로 한 번 묻고, 바닐라 규칙(explosion.paper-rules=false)은 부위(EnderDragonPart) 객체로도 묻는다
            var dragonAt = new org.domi.furnace.api.world.Location(tp.player().location().world(), loc.x() - 20, loc.y() + 10, loc.z() + 20, 0f, 0f);
            var dragonApi = server.await(server.overworld().spawnEntity("minecraft:ender_dragon", dragonAt));
            // 부위 자리는 드래곤 틱(aiStep)이 정한다 — 바닐라처럼 둘레 2칸이 다 올라와 엔티티 틱 단계가 된 뒤에야 돈다. 두 번 돌 때까지 기다린다
            var dragon = (net.minecraft.world.entity.boss.enderdragon.EnderDragon) ((org.bukkit.craftbukkit.entity.CraftEntity) Compat.entity(dragonApi)).getHandle();
            for (int i = 0; i < 600 && on(() -> Compat.entity(dragonApi).getTicksLived()) < 2; i++) server.tick(1);
            List<String> hits = new java.util.concurrent.CopyOnWriteArrayList<>();
            ExplosionDamageCalculator partCalc = new ExplosionDamageCalculator() {
                @Override
                public float getEntityDamageAmount(Explosion explosion, Entity entity) {
                    if (entity instanceof net.minecraft.world.entity.boss.EnderDragonPart part) {
                        hits.add(part.name + (part.parentMob == dragon ? "" : "!parent"));
                    } else {
                        hits.add(entity.getClass().getSimpleName());
                    }
                    return 0.0F;
                }
            };
            var dl = dragonApi.location();
            on(() -> level.explode(null, null, partCalc, dl.x(), dl.y() + 1.0, dl.z(), 6.0F, false,
                    Level.ExplosionInteraction.NONE, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, ex -> { }));
            check(out, "dragon body hit", true, hits.contains("EnderDragon"));
            check(out, "paper rules ask no part for the amount", false, hits.contains("head"));
            hits.clear();
            var d = org.domi.furnace.server.config.OperatorOptions.DEFAULT;
            org.domi.furnace.server.config.OperatorOptions.install(new org.domi.furnace.server.config.OperatorOptions(d.strictChatOrder(),
                    d.unsignedChatAsSystem(), d.serverBrand(), d.announceSleepStatus(), d.confirmInterrupt(), d.interruptConfirmSeconds(), d.motdFormat(),
                    d.gravityBlockPortalDupe(), d.sendNamespacedCommands(), d.commandRegionDrain(), d.tickWhenEmpty(), false));
            var dl2 = dragonApi.location();
            on(() -> level.explode(null, null, partCalc, dl2.x(), dl2.y() + 1.0, dl2.z(), 6.0F, false,
                    Level.ExplosionInteraction.NONE, ParticleTypes.EXPLOSION, ParticleTypes.EXPLOSION_EMITTER, SoundEvents.GENERIC_EXPLODE, ex -> { }));
            org.domi.furnace.server.config.OperatorOptions.install(d);
            check(out, "dragon head part hit with its parent", true, hits.contains("head"));
            check(out, "every part knows its dragon", false, hits.stream().anyMatch(h -> h.endsWith("!parent")));
            var parts = on(dragon::getSubEntities);
            check(out, "same parts array", true, parts == on(dragon::getSubEntities));
            check(out, "part order", List.of("head", "neck", "body", "tail", "tail", "tail", "wing", "wing"),
                    java.util.Arrays.stream(parts).map(pt -> pt.name).toList());
            check(out, "part handle is the part", true, ((org.bukkit.craftbukkit.entity.CraftEntity) parts[0].getBukkitEntity()).getHandle() == parts[0]);
        } catch (Throwable t) {
            out.add("probe failed: " + t);
            var sw = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(sw));
            out.add(sw.toString());
        } finally {
            server.close();
        }
        return out;
    }

    private static Explosion invoke(MethodHandle h, Level level, Entity source, double x, double y, double z, float power, Level.ExplosionInteraction it) {
        try {
            return (Explosion) h.invoke(level, source, x, y, z, power, it);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable t) {
            throw new IllegalStateException(t);
        }
    }
}
