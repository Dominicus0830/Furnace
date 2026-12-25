package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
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
    static org.domi.furnace.test.TestPlayer player;
    static BlockPos at;

    private EntityCtorProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = player = server.join("Ctor");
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

        // 1) Snowball(Level, x, y, z, ItemStack) — Paper 몸통: super(SNOWBALL, x, y, z, level, stack) → ThrowableProjectile(type, x, y, z, level): this(type, level); setPos(x, y, z)
        Entity snow = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.Snowball", new Class<?>[] {Level.class, double.class, double.class, double.class, net.minecraft.world.item.ItemStack.class},
                level, x, y, z, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SNOWBALL));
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

        // 2) ThrownEgg(Level, LivingEntity, ItemStack) — 쏜 자리(눈높이 −0.1)와 주인이 Paper 몸통대로 들어간다. 쏜 이는 아직 월드 밖의 좀비
        Entity shooter = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        shooter.moveTo(x, y, z, 0.0F, 0.0F);
        Entity egg = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.ThrownEgg",
                new Class<?>[] {Level.class, Class.forName("net.minecraft.world.entity.LivingEntity", false, l), net.minecraft.world.item.ItemStack.class}, level, shooter,
                new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.EGG));
        if (egg != null) {
            if (egg.getType() != EntityType.EGG) out.add("egg type " + egg.getType());
            double eye = (double) shooter.getClass().getMethod("getEyeY").invoke(shooter);   // 껍데기 전용 멤버
            if (Math.abs(egg.getY() - (eye - 0.1)) > 1e-6) out.add("egg y " + egg.getY() + " != eye y - 0.1 " + (eye - 0.1));
            Object owner = egg.getClass().getMethod("getOwner").invoke(egg);
            if (owner != shooter) out.add("egg owner " + owner);
        }

        // 3) Arrow(Level, LivingEntity, ItemStack, ItemStack) — 2단계: 생성자가 상위 생성자 뒤에 firedFromWeapon 을 쓴다(서버 화살의 무기로 기록·재생)
        var bow = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BOW);
        Entity arrow = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.Arrow",
                new Class<?>[] {Level.class, Class.forName("net.minecraft.world.entity.LivingEntity", false, l), net.minecraft.world.item.ItemStack.class, net.minecraft.world.item.ItemStack.class},
                level, shooter, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.ARROW), bow);
        if (arrow != null) {
            weapon(out, "detached", arrow);
            Boolean added = on(() -> level.addFreshEntity(arrow, SpawnReason.CUSTOM));
            if (!Boolean.TRUE.equals(added)) out.add("arrow addFreshEntity returned " + added);
            else {
                weapon(out, "in the world", arrow);
                on(() -> { arrow.getBukkitEntity().remove(); return null; });
            }
        }

        // 4) ExperienceOrb(Level, x, y, z, value, reason, trigger, source) — Paper 필드 spawnReason·triggerEntityId 가 서버 구슬에 들어간다
        Entity orb = (Entity) construct(out, l, "net.minecraft.world.entity.ExperienceOrb",
                new Class<?>[] {Level.class, double.class, double.class, double.class, int.class, org.bukkit.entity.ExperienceOrb.SpawnReason.class, Entity.class, Entity.class},
                level, x, y, z, 7, org.bukkit.entity.ExperienceOrb.SpawnReason.CUSTOM, shooter, null);
        if (orb != null) {
            Boolean added = on(() -> level.addFreshEntity(orb, SpawnReason.CUSTOM));
            if (!Boolean.TRUE.equals(added)) out.add("orb addFreshEntity returned " + added);
            else {
                var b = (org.bukkit.entity.ExperienceOrb) orb.getBukkitEntity();
                // Bukkit 읽기는 주인 region 스레드에서
                String got = on(() -> b.getExperience() + " " + b.getSpawnReason() + " " + b.getTriggerEntityId() + " " + b.getSourceEntityId());
                String want = 7 + " " + org.bukkit.entity.ExperienceOrb.SpawnReason.CUSTOM + " " + shooter.getUUID() + " " + null;
                if (!want.equals(got)) out.add("orb experience, reason, trigger, source: " + got + " != " + want);
                on(() -> { b.remove(); return null; });
            }
        }

        // 5) FireworkRocketEntity(Level, x, y, z, ItemStack) — life 를 0 으로, 비행 시간 1 이면 수명 10..21
        Entity rocket = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.FireworkRocketEntity",
                new Class<?>[] {Level.class, double.class, double.class, double.class, net.minecraft.world.item.ItemStack.class},
                level, x, y, z, net.minecraft.world.item.ItemStack.EMPTY);
        if (rocket != null) {
            Boolean added = on(() -> level.addFreshEntity(rocket, SpawnReason.CUSTOM));
            if (!Boolean.TRUE.equals(added)) out.add("rocket addFreshEntity returned " + added);
            else {
                var b = (org.bukkit.entity.Firework) rocket.getBukkitEntity();
                int flown = on(b::getTicksFlown), max = on(b::getTicksToDetonate);
                if (flown != 0) out.add("rocket ticks flown " + flown);
                if (max < 10 || max > 21) out.add("rocket ticks to detonate " + max);
                on(() -> { b.remove(); return null; });
            }
        }

        // 6) FallingBlockEntity.fall(Level, BlockPos, BlockState) — 칸을 비우고 그 상태를 든 엔티티를 넣는다
        var pos = new net.minecraft.core.BlockPos(at.x(), at.y() + 1, at.z());
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        on(() -> level.setBlock(pos, stone, 3));
        Object fell = on(() -> {
            try {
                return Class.forName("net.minecraft.world.entity.item.FallingBlockEntity", true, l)
                        .getMethod("fall", Level.class, net.minecraft.core.BlockPos.class, net.minecraft.world.level.block.state.BlockState.class).invoke(null, level, pos, stone);
            } catch (InvocationTargetException e) {
                return "fall threw " + e.getCause();
            } catch (ReflectiveOperationException e) {
                return "fall: " + e;
            }
        });
        if (fell instanceof String msg) out.add(msg);
        else if (fell instanceof Entity fb) {
            Object st = fb.getClass().getMethod("getBlockState").invoke(fb);
            if (!stone.equals(st)) out.add("falling block state " + st);
            if (!on(() -> level.getBlockState(pos).isAir())) out.add("fall did not clear the block: " + on(() -> level.getBlockState(pos)));
            var b = fb.getBukkitEntity();
            if (!b.isValid()) out.add("falling block is not in the world");
            else {
                var m = on(() -> ((org.bukkit.entity.FallingBlock) b).getBlockData().getMaterial());
                if (m != org.bukkit.Material.STONE) out.add("bukkit falling block " + m);
            }
            on(() -> { b.remove(); return null; });
        }

        // 7) FireworkRocketEntity(Level, ItemStack, LivingEntity) — 플레이어 아닌 생물에도 붙는다(Paper). 넣으면 붙은 좀비를 Bukkit 이 보고, 틱마다 그 자리로 간다
        Entity zombie = EntityType.ZOMBIE.create(level, EntitySpawnReason.COMMAND);
        zombie.moveTo(x + 1.0, y, z, 0.0F, 0.0F);
        on(() -> level.addFreshEntity(zombie, SpawnReason.CUSTOM));
        Entity attached = (Entity) construct(out, l, "net.minecraft.world.entity.projectile.FireworkRocketEntity",
                new Class<?>[] {Level.class, net.minecraft.world.item.ItemStack.class, Class.forName("net.minecraft.world.entity.LivingEntity", false, l)},
                level, net.minecraft.world.item.ItemStack.EMPTY, zombie);
        if (attached != null) {
            Boolean added = on(() -> level.addFreshEntity(attached, SpawnReason.CUSTOM));
            if (!Boolean.TRUE.equals(added)) out.add("attached rocket addFreshEntity returned " + added);
            else {
                var b = (org.bukkit.entity.Firework) attached.getBukkitEntity();
                var to = on(b::getAttachedTo);
                if (to == null || !to.getUniqueId().equals(zombie.getUUID())) out.add("rocket attached to " + to);
                on(() -> { zombie.getBukkitEntity().teleport(new org.bukkit.Location(b.getWorld(), x + 2.0, y, z + 1.0)); return null; });
                server.tick(2);
                var rl = on(b::getLocation);
                if (Math.abs(rl.getX() - (x + 2.0)) > 1e-6 || Math.abs(rl.getZ() - (z + 1.0)) > 1e-6) out.add("attached rocket did not follow the zombie: " + rl);
                // Bukkit 로도 떼고 다시 붙인다(Paper CraftFirework#setAttachedTo(LivingEntity))
                if (!on(() -> b.setAttachedTo(null))) out.add("detach refused");
                if (!on(() -> b.setAttachedTo((org.bukkit.entity.LivingEntity) zombie.getBukkitEntity()))) out.add("setAttachedTo(zombie) refused");
                on(() -> { b.remove(); return null; });
            }
        }

        // 8) FishingHook.setHookedEntity / getHookedIn — Paper 몸통이 hookedIn 필드(서버 낚싯찌 값)를 쓰고 읽는다
        // 낚싯찌는 월드 밖에서 못 만든다(바닐라 createNothing) — 접속한 플레이어가 낚싯대를 들고 우클릭(use_item 0x39)해 던진 서버 낚싯찌를 쓴다
        var bp = Bukkit.getPlayer("Ctor");
        on(() -> { bp.getInventory().setItemInMainHand(new org.bukkit.inventory.ItemStack(org.bukkit.Material.FISHING_ROD)); return null; });
        player.sendPacket(org.domi.furnace.server.net.protocol.PacketIds.PLAY_SERVERBOUND_USE_ITEM, b -> {
            org.domi.furnace.server.net.io.Types.writeVarInt(b, 0);
            org.domi.furnace.server.net.io.Types.writeVarInt(b, 1);
            b.writeFloat(0.0F);
            b.writeFloat(0.0F);
        });
        Object launched = null;
        for (int i = 0; i < 20 && launched == null; i++) {
            server.tick(1);
            launched = on(() -> bp.getNearbyEntities(16, 16, 16).stream().filter(e -> e instanceof org.bukkit.entity.FishHook)
                    .map(e -> (Object) ((org.bukkit.craftbukkit.entity.CraftEntity) e).getHandle()).findFirst().orElse(null));
        }
        if (launched == null) out.add("the player did not cast a fishing hook");
        else if (launched instanceof Entity hook) {
            Object got = on(() -> {
                try {
                    var c = hook.getClass();
                    var set = c.getDeclaredMethod("setHookedEntity", Entity.class);
                    set.setAccessible(true);
                    set.invoke(hook, zombie);
                    return c.getMethod("getHookedIn").invoke(hook);
                } catch (InvocationTargetException e) {
                    return "hook threw " + e.getCause();
                } catch (ReflectiveOperationException e) {
                    return "hook: " + e;
                }
            });
            if (got != zombie) out.add("hooked in " + got);
            on(() -> { hook.getBukkitEntity().remove(); zombie.getBukkitEntity().remove(); return null; });
        }
        return out;
    }

    private static void weapon(List<String> out, String where, Entity arrow) throws ReflectiveOperationException {
        Object w = arrow.getClass().getMethod("getWeaponItem").invoke(arrow);
        if (!(w instanceof net.minecraft.world.item.ItemStack s) || !s.is(net.minecraft.world.item.Items.BOW)) out.add("arrow weapon " + where + ": " + w);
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
