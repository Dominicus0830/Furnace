package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/**
 * 서버 가상 호출로 보내는 엔티티 메서드와 플레이어 공통 필드(2026-12-22, docs/compat/entity-server-virtuals-2026-12-22.md) — 전체 껍데기 쪽
 * ({@link EntityVirtualsShellTest}).
 */
public final class ShimEntityVirtualsProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimEntityVirtualsProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    /** 보호·전체 껍데기 전용 메서드 부름(선언한 클래스에서 찾는다). */
    private static Object call(Class<?> owner, Object self, String name, Class<?>[] types, Object... args) {
        try {
            Method m = owner.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m.invoke(self, args);
        } catch (InvocationTargetException e) {
            throw e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static CompoundTag additional(Class<?> owner, Entity e) {
        CompoundTag t = new CompoundTag();
        call(owner, e, "addAdditionalSaveData", new Class<?>[] {CompoundTag.class}, t);
        return t;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    private static String thrown(Runnable r) {
        try {
            r.run();
            return "nothing";
        } catch (RuntimeException e) {
            return e.getClass().getSimpleName();
        }
    }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Virtuals");
            server.tick(3);
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            saveAndRead(out);
            ticks(out);
            playerSave(out, sp);
            playerFields(out, sp);
            var sound = tp.awaitPacket(org.domi.furnace.api.packet.PacketTypes.Clientbound.SOUND, x -> x.sound().equals("minecraft:entity.player.levelup"));
            check(out, "level up sound volume (level 15)", 0.375F, sound.volume());
            riding(out);
        } finally {
            server.close();
        }
        return out;
    }

    /** 종류마다 다른 저장·읽기: 어느 클래스의 것을 불러도 서버 종류의 키가 나오고, 읽으면 서버 값이 바뀐다. 엔티티 공통 키는 없다. */
    private static void saveAndRead(List<String> out) throws Exception {
        Entity creeper = spawn(EntityType.CREEPER, 3, 0);
        Class<?> creeperClass = Class.forName("net.minecraft.world.entity.monster.Creeper");
        CompoundTag t = on(() -> additional(creeperClass, creeper));
        check(out, "creeper keys " + t.getAllKeys(), true, t.contains("Fuse") && t.contains("ExplosionRadius") && t.contains("Health") && !t.contains("Pos") && !t.contains("UUID"));
        CompoundTag full = on(() -> creeper.saveWithoutId(new CompoundTag()));
        for (String k : t.getAllKeys()) check(out, "creeper " + k + " equals the full save", full.get(k), t.get(k));
        t.putShort("Fuse", (short) 77);
        t.putFloat("Health", 5.0F);
        on(() -> call(creeperClass, creeper, "readAdditionalSaveData", new Class<?>[] {CompoundTag.class}, t));
        CompoundTag again = on(() -> additional(LivingEntity.class, creeper));
        check(out, "fuse after read", (short) 77, again.getShort("Fuse"));
        check(out, "health after read", 5.0F, on(() -> ((LivingEntity) creeper).getHealth()));

        // 월드 밖: 읽은 값이 저장에도, 월드에 넣은 뒤에도 남는다
        Entity fresh = EntityType.CREEPER.create(level, EntitySpawnReason.COMMAND);
        fresh.moveTo(at.x() - 3, at.y(), at.z(), 0.0F, 0.0F);
        CompoundTag f = additional(creeperClass, fresh);
        f.putShort("Fuse", (short) 55);
        call(creeperClass, fresh, "readAdditionalSaveData", new Class<?>[] {CompoundTag.class}, f);
        check(out, "detached fuse", (short) 55, additional(creeperClass, fresh).getShort("Fuse"));
        on(() -> level.addFreshEntity(fresh, SpawnReason.CUSTOM));
        check(out, "detached fuse in world", (short) 55, on(() -> additional(creeperClass, fresh)).getShort("Fuse"));

        // 살아 있지 않은 종류
        Entity tnt = spawn(EntityType.TNT, 4, 4);
        CompoundTag tt = on(() -> additional(tnt.getClass(), tnt));
        check(out, "tnt keys " + tt.getAllKeys(), true, tt.contains("fuse"));
        on(() -> { tnt.discard(); creeper.discard(); fresh.discard(); return null; });
    }

    /** 틱 메서드는 서버에서 딱 한 번 돈다. */
    private static void ticks(List<String> out) {
        Entity hen = spawn(EntityType.CHICKEN, 2, -3);
        server.tick(5);
        CompoundTag before = on(() -> additional(LivingEntity.class, hen));
        int laying = before.getInt("EggLayTime");
        on(() -> { ((LivingEntity) hen).aiStep(); return null; });
        check(out, "aiStep runs the chicken's own override once", laying - 1, on(() -> additional(LivingEntity.class, hen)).getInt("EggLayTime"));
        on(() -> { hen.setDeltaMovement(0, 0, 0); ((LivingEntity) hen).jumpFromGround(); return null; });
        double up = on(() -> hen.getDeltaMovement().y);
        check(out, "jumpFromGround sets the upward speed " + up, true, up > 0.4 && up < 0.45);
        on(() -> { hen.baseTick(); return null; });
        Entity arrow = spawn(EntityType.TNT, 5, 5);
        on(() -> { arrow.baseTick(); arrow.discard(); hen.discard(); return null; });
    }

    /** 접속한 플레이어: 저장은 Player 가 적는 키만, 읽기는 그 값만 바꾸고 공통 값(낙하 거리 …)은 그대로. AI 틱은 이름을 밝혀 던진다. */
    private static void playerSave(List<String> out, ServerPlayer sp) {
        CompoundTag t = on(() -> additional(ServerPlayer.class, sp));
        check(out, "player keys " + t.getAllKeys(), true, t.contains("Inventory") && t.contains("XpLevel") && t.contains("foodLevel") && t.contains("Health")
                && !t.contains("Pos") && !t.contains("UUID") && !t.contains("SelectedItem"));
        t.putInt("XpLevel", 12);
        t.putInt("XpSeed", 4242);
        t.putInt("foodLevel", 9);
        t.putInt("Score", 31);
        on(() -> { FieldRedirects.set$Entity$fallDistance(sp, 2.5F); return null; });
        on(() -> call(ServerPlayer.class, sp, "readAdditionalSaveData", new Class<?>[] {CompoundTag.class}, t));
        check(out, "xp level after read", 12, sp.getBukkitEntity().getLevel());
        check(out, "food after read", 9, sp.getBukkitEntity().getFoodLevel());
        check(out, "enchantment seed after read", 4242, on(() -> FieldRedirects.get$Player$enchantmentSeed(sp)));
        check(out, "fall distance is not part of it", 2.5F, sp.getBukkitEntity().getFallDistance());
        // 도미니코 12-23: 접속자의 aiStep 은 Paper 처럼 한 번 더 돈다(ShimPlayerReceiverProbe 가 몫을 잰다)
        check(out, "aiStep of a connected player", "nothing", thrown(() -> on(() -> { sp.aiStep(); return null; })));
    }

    private static void playerFields(List<String> out, ServerPlayer sp) throws Exception {
        on(() -> {
            FieldRedirects.set$Player$enchantmentSeed(sp, 99);
            check(out, "seed bukkit", 99, sp.getBukkitEntity().getEnchantmentSeed());
            check(out, "getEnchantmentSeed (Paper body)", 99, call(Player.class, sp, "getEnchantmentSeed", new Class<?>[0]));
            var died = GlobalPos.of(Level.NETHER, new BlockPos(5, 60, -7));
            call(Player.class, sp, "setLastDeathLocation", new Class<?>[] {Optional.class}, Optional.of(died));
            check(out, "last death", Optional.of(died), call(Player.class, sp, "getLastDeathLocation", new Class<?>[0]));
            check(out, "last death bukkit", 60.0, sp.getBukkitEntity().getLastDeathLocation().getY());
            FieldRedirects.set$Player$lastDeathLocation(sp, Optional.empty());
            check(out, "last death cleared", null, sp.getBukkitEntity().getLastDeathLocation());
            FieldRedirects.set$Player$fauxSleeping(sp, true);
            check(out, "faux sleeping bukkit", true, sp.getBukkitEntity().isSleepingIgnored());
            FieldRedirects.set$Player$fauxSleeping(sp, false);
            FieldRedirects.set$Player$takeXpDelay(sp, 6);
            check(out, "xp cooldown bukkit", 6, sp.getBukkitEntity().getExpCooldown());
            FieldRedirects.set$Player$hurtDir(sp, 33.0F);
            check(out, "hurtDir", 33.0F, FieldRedirects.get$Player$hurtDir(sp));
            FieldRedirects.set$ServerPlayer$enteredNetherPosition(sp, new Vec3(1, 2, 3));
            check(out, "enteredNetherPosition", new Vec3(1, 2, 3), FieldRedirects.get$ServerPlayer$enteredNetherPosition(sp));
            FieldRedirects.set$ServerPlayer$enteredNetherPosition(sp, null);
            check(out, "enteredNetherPosition null", null, FieldRedirects.get$ServerPlayer$enteredNetherPosition(sp));
            call(Player.class, sp, "resetAttackStrengthTicker", new Class<?>[0]);
            check(out, "attack strength after reset", 0, FieldRedirects.get$LivingEntity$attackStrengthTicker(sp));
            // 플러그인이 플레이어에게 바로 쓰는 엔티티 공통 필드
            check(out, "tickCount", sp.getBukkitEntity().getTicksLived(), FieldRedirects.get$Entity$tickCount(sp));
            FieldRedirects.set$Entity$fallDistance(sp, 4.0F);
            check(out, "fallDistance bukkit", 4.0F, sp.getBukkitEntity().getFallDistance());
            FieldRedirects.set$Entity$fallDistance(sp, 0.0F);
            FieldRedirects.set$Entity$portalCooldown(sp, 17);
            check(out, "portalCooldown bukkit", 17, sp.getBukkitEntity().getPortalCooldown());
            check(out, "onGround", sp.getBukkitEntity().isOnGround(), FieldRedirects.get$Entity$onGround(sp));
            check(out, "yRot", sp.getBukkitEntity().getLocation().getYaw(), FieldRedirects.get$Entity$yRot(sp));
            FieldRedirects.set$Entity$invulnerable(sp, true);
            check(out, "invulnerable bukkit", true, sp.getBukkitEntity().isInvulnerable());
            FieldRedirects.set$Entity$invulnerable(sp, false);
            check(out, "writing yRot is refused by name", "UnsupportedNmsCall", thrown(() -> FieldRedirects.set$Entity$yRot(sp, 1.0F)));
            // 레벨업: 5의 배수가 되면 소리를 내고 시각을 적는다(접속 100틱 뒤부터)
            FieldRedirects.set$Player$lastLevelUpTime(sp, -1000);
            call(ServerPlayer.class, sp, "giveExperienceLevels", new Class<?>[] {int.class}, 3);
            check(out, "level 15", 15, sp.getBukkitEntity().getLevel());
            check(out, "lastLevelUpTime moved", true, FieldRedirects.get$Player$lastLevelUpTime(sp) > -1000);
            int stamp = FieldRedirects.get$Player$lastLevelUpTime(sp);
            call(ServerPlayer.class, sp, "giveExperienceLevels", new Class<?>[] {int.class}, 1);
            check(out, "level 16 has no sound", stamp, FieldRedirects.get$Player$lastLevelUpTime(sp));
            return null;
        });
    }

    /** 내리기: stopRiding(참)은 취소할 수 없고 내릴 자리로 옮긴다, removeVehicle 은 제자리에서 끊기만 한다. 갑옷 칸 제한. 끈 풀기. */
    private static void riding(List<String> out) {
        Entity pig = spawn(EntityType.PIG, -4, 2), hen = spawn(EntityType.CHICKEN, -4, 2);
        check(out, "mounted", true, on(() -> hen.startRiding(pig, true)));
        double y = on(hen::getY);
        on(() -> { hen.removeVehicle(); return null; });
        check(out, "removeVehicle unlinks", null, on(hen::getVehicle));
        check(out, "removeVehicle does not move", y, on(hen::getY));
        on(() -> hen.startRiding(pig, true));
        double x = on(hen::getX), z = on(hen::getZ);
        on(() -> { hen.stopRiding(true); return null; });
        check(out, "stopRiding(true) unlinks", null, on(hen::getVehicle));
        check(out, "stopRiding moves to the dismount spot", true, x != on(hen::getX) || z != on(hen::getZ));   // 돼지는 옆 칸에 내려 준다
        on(() -> { FieldRedirects.set$Entity$stuckSpeedMultiplier(hen, new Vec3(0.25, 0.05, 0.25)); return null; });
        check(out, "stuckSpeedMultiplier", new Vec3(0.25, 0.05, 0.25), on(() -> FieldRedirects.get$Entity$stuckSpeedMultiplier(hen)));
        var stack = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.STONE, 7);
        check(out, "hand slot keeps the stack", 7, net.minecraft.world.entity.EquipmentSlot.MAINHAND.limit(stack).getCount());
        check(out, "armor slot takes one", 1, net.minecraft.world.entity.EquipmentSlot.HEAD.limit(stack).getCount());
        check(out, "rest stays", 6, stack.getCount());
        on(() -> { pig.discard(); hen.discard(); return null; });
    }
}
