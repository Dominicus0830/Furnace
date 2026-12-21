package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 엔티티 공통 뿌리 생성자(2026-12-21) — shim 쪽. {@link EntityCtorShimTest} 가 전체 껍데기 로더에서 부른다.
 * 추상 상위의 바닐라 생성자 {@code (EntityType, Level)} 가 살아 있어 그 사슬을 타는 Paper 생성자 몸통(투사체의 다른 모양 생성자)이 옮겨지고,
 * 만든 객체는 {@code EntityType#create} 와 같은 월드 밖 엔티티라 자리·종류를 기억했다가 {@code addFreshEntity} 로 넣으면 서버 엔티티와 이어진다.
 * 껍데기에만 있는 생성자는 얇은 컴파일 세계에 없어 반사로 부른다.
 */
public final class EntityCtorProbe {
    static FurnaceTestServer server;
    static BlockPos at;

    private EntityCtorProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Ctor");
            server.tick(3);
            var loc = tp.player().location();
            at = new BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()) + 2, (int) Math.floor(loc.z()) + 3);
            return check();
        } finally {
            server.close();
        }
    }

    private static List<String> check() throws Exception {
        List<String> out = new ArrayList<>();
        ServerLevel level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
        ClassLoader l = EntityCtorProbe.class.getClassLoader();
        double x = at.x() + 0.5, y = at.y(), z = at.z() + 0.5;

        // 1) Snowball(Level, x, y, z) — Paper 몸통: super(SNOWBALL, x, y, z, level) → ThrowableProjectile(type, x, y, z, level): this(type, level); setPos(x, y, z)
        Entity snow = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.Snowball", new Class<?>[] {Level.class, double.class, double.class, double.class},
                level, x, y, z);
        if (snow != null) {
            if (snow.getType() != EntityType.SNOWBALL) out.add("snowball type " + snow.getType());
            if (snow.getX() != x || snow.getY() != y || snow.getZ() != z) out.add("snowball position " + snow.getX() + "," + snow.getY() + "," + snow.getZ());
            if (snow.getBukkitEntity().isValid()) out.add("snowball is in the world before addFreshEntity");
            // 넣으면 같은 객체가 서버 엔티티에 묶인다(T-212) — 자리는 넣기 전에 정한 자리
            Boolean added = on(() -> level.addFreshEntity(snow, SpawnReason.CUSTOM));
            if (!Boolean.TRUE.equals(added)) out.add("snowball addFreshEntity returned " + added);
            else {
                var b = snow.getBukkitEntity();
                if (!b.isValid()) out.add("snowball is not valid after addFreshEntity");
                if (b.getType() != org.bukkit.entity.EntityType.SNOWBALL) out.add("bukkit type " + b.getType());
                var bl = b.getLocation();
                if (Math.abs(bl.getX() - x) > 1e-6 || Math.abs(bl.getZ() - z) > 1e-6) out.add("snowball world position " + bl);
                if (on(() -> level.getEntity(snow.getId())) != snow) out.add("level.getEntity(id) is not the same shim");
                on(() -> { b.remove(); return null; });
            }
        }

        // 2) ThrownEgg(Level, LivingEntity) — 쏜 자리(눈높이 −0.1)와 주인이 Paper 몸통대로 들어간다. 쏜 이는 아직 월드 밖의 좀비
        Entity shooter = EntityType.ZOMBIE.create(level);
        shooter.moveTo(x, y, z, 0.0F, 0.0F);
        Entity egg = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.ThrownEgg",
                new Class<?>[] {Level.class, Class.forName("net.minecraft.world.entity.LivingEntity", false, l)}, level, shooter);
        if (egg != null) {
            if (egg.getType() != EntityType.EGG) out.add("egg type " + egg.getType());
            double eye = (double) shooter.getClass().getMethod("getEyeY").invoke(shooter);   // 껍데기 전용 멤버
            if (Math.abs(egg.getY() - (eye - 0.1)) > 1e-6) out.add("egg y " + egg.getY() + " != eye y - 0.1 " + (eye - 0.1));
            Object owner = egg.getClass().getMethod("getOwner").invoke(egg);
            if (owner != shooter) out.add("egg owner " + owner);
        }
        return out;
    }

    private static Object construct(List<String> out, ClassLoader l, String cls, Class<?>[] types, Object... args) {
        try {
            return Class.forName(cls, true, l).getConstructor(types).newInstance(args);
        } catch (InvocationTargetException e) {
            out.add(cls + ": constructor threw " + e.getCause());
        } catch (ReflectiveOperationException | LinkageError e) {
            out.add(cls + ": " + e);
        }
        return null;
    }
}
