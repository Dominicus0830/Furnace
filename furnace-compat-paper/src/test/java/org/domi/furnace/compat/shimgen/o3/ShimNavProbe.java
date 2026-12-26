package org.domi.furnace.compat.shimgen.o3;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 몹 길찾기 연결(2026-12-05) — shim 쪽. {@link MobNavShimTest} 가 따로 된 로더(전체 껍데기 jar 가 앞)에 올려 부른다. NMS {@code getNavigation()} 이 서버 길찾기
 * 종류와 같은 바닐라 클래스의 보기이고, moveTo·createPath·getPath·stop·띄움·문 설정이 서버 길찾기에 닿으며, 서버가 준 길은 같은 바닐라 길 객체로 보이는지 본다.
 */
public final class ShimNavProbe {
    static FurnaceTestServer server;
    static ServerLevel level;
    static BlockPos at;

    private ShimNavProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Mob spawn(EntityType<?> type, double dx) {
        Mob m = (Mob) type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + 0.5, 0.0F, 0.0F);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    public static List<String> run() {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("NavProbe");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()) + 2, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 2);
            level = ((CraftWorld) Compat.player(tp.player()).getWorld()).getHandle();
            Mob chicken = spawn(EntityType.CHICKEN, 0.5), spider = spawn(EntityType.SPIDER, 2.5), parrot = spawn(EntityType.PARROT, 4.5),
                    cod = spawn(EntityType.COD, 6.5), axolotl = spawn(EntityType.AXOLOTL, 8.5);
            server.tick(2);
            on(() -> {
                var nav = chicken.getNavigation();
                check(out, "chicken navigation", GroundPathNavigation.class.getName(), nav.getClass().getSuperclass().getName());
                check(out, "same object", true, nav == chicken.getNavigation());
                check(out, "spider", true, spider.getNavigation() instanceof WallClimberNavigation);
                check(out, "parrot", true, parrot.getNavigation() instanceof FlyingPathNavigation);
                check(out, "cod", true, cod.getNavigation() instanceof WaterBoundPathNavigation);
                check(out, "axolotl", true, axolotl.getNavigation() instanceof AmphibiousPathNavigation);

                var s = Internals.get().entityNow(((CraftEntity) chicken.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Mob.class);
                check(out, "isDone at start", true, nav.isDone());
                check(out, "moveTo", true, nav.moveTo(at.x() + 4.5, at.y(), at.z() + 3.5, 1.0));
                check(out, "isInProgress", true, nav.isInProgress());
                check(out, "server in progress", true, s.getNavigation().isInProgress());
                var path = nav.getPath();
                check(out, "path", true, path != null);
                if (path != null) {
                    check(out, "same path object", true, path == nav.getPath());
                    check(out, "node count", s.getNavigation().getPath().getNodeCount(), path.getNodeCount());
                    check(out, "target x", s.getNavigation().getTargetPos().x(), nav.getTargetPos().getX());
                }
                nav.stop();
                check(out, "stop", true, nav.isDone());
                check(out, "server stop", null, s.getNavigation().getPath());

                var made = nav.createPath(new net.minecraft.core.BlockPos(at.x() + 1, at.y(), at.z() + 3), 0);
                check(out, "createPath", true, made != null);
                if (made != null) {
                    check(out, "moveTo(path)", true, nav.moveTo(made, 1.2));
                    check(out, "getPath is the made path", true, made == nav.getPath());
                    nav.stop();
                }
                nav.setCanFloat(true);
                check(out, "canFloat", true, nav.canFloat());
                check(out, "server canFloat", true, s.getNavigation().canFloat());
                var ground = (GroundPathNavigation) nav;
                ground.setCanOpenDoors(true);
                check(out, "canOpenDoors", true, ShimDragonWitherProbe.call(ShimDragonWitherProbe.get(ground, "PathNavigation$nodeEvaluator"), "canOpenDoors"));
                check(out, "canPassDoors", true, ShimDragonWitherProbe.call(ShimDragonWitherProbe.get(ground, "PathNavigation$nodeEvaluator"), "canPassDoors"));
                return null;
            });
        } catch (Throwable t) {
            var w = new java.io.StringWriter();
            t.printStackTrace(new java.io.PrintWriter(w));
            out.add("threw: " + w);
        } finally {
            server.close();
        }
        return out;
    }
}
