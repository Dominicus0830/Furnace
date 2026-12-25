package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Rotations;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.Compat;
import org.domi.furnace.test.FurnaceTestServer;

/** 엔티티 종류별 필드·갑옷 거치대·습격(2026-12-22, docs/compat/entity-kind-fields-2026-12-22.md) — 전체 껍데기 쪽({@link EntityKindFieldsShellTest}). */
public final class ShimEntityKindFieldsProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimEntityKindFieldsProbe() {}

    private static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    private static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    private static RuntimeException rethrow(InvocationTargetException e) {
        return e.getCause() instanceof RuntimeException r ? r : new IllegalStateException(e.getCause());
    }

    /** 플러그인의 GETFIELD 가 바뀌어 부르는 접근자. */
    private static Object get(Object self, String field) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("get$" + field) && m.getParameterCount() == 1) return m.invoke(null, self);
            }
            throw new IllegalStateException("no accessor get$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object self, String field, Object value) {
        try {
            for (Method m : FieldRedirects.class.getMethods()) {
                if (m.getName().equals("set$" + field) && m.getParameterCount() == 2) {
                    m.invoke(null, self, value);
                    return;
                }
            }
            throw new IllegalStateException("no accessor set$" + field);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 이름과 인자 수로 찾은 메서드(하위 → 상위). */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge()) continue;
                try {
                    m.setAccessible(true);
                    return m.invoke(self, args);
                } catch (InvocationTargetException e) {
                    throw rethrow(e);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no method " + name + " in " + self.getClass());
    }

    private static Entity make(EntityType<?> type, double dx, double dz) {
        Entity m = type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        return m;
    }

    private static Entity spawn(EntityType<?> type, double dx, double dz) {
        Entity m = make(type, dx, dz);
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
            var tp = server.join("Kinds");
            server.tick(3);
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            armorStand(out);
            detachedEquipment(out);
            values(out);
            damage(out, sp);
            goals(out);
            raid(out, sp);
        } finally {
            server.close();
        }
        return out;
    }

    /** 자세·장비 목록·투명: 필드와 메서드가 같은 서버 값을 본다. */
    @SuppressWarnings("unchecked")
    private static void armorStand(List<String> out) {
        Entity stand = spawn(EntityType.ARMOR_STAND, 2, 2);
        Rotations r = new Rotations(10.0F, 20.0F, 30.0F);
        on(() -> {
            set(stand, "ArmorStand$headPose", r);
            check(out, "head pose field", r, get(stand, "ArmorStand$headPose"));
            check(out, "head pose method", r, call(stand, "getHeadPose"));
            call(stand, "setLeftArmPose", new Rotations(1.0F, 2.0F, 3.0F));
            check(out, "left arm pose", new Rotations(1.0F, 2.0F, 3.0F), get(stand, "ArmorStand$leftArmPose"));
            check(out, "right leg pose default", new Rotations(1.0F, 0.0F, 1.0F), get(stand, "ArmorStand$rightLegPose"));
            NonNullList<ItemStack> armor = (NonNullList<ItemStack>) get(stand, "ArmorStand$armorItems");
            check(out, "same armor list", true, armor == get(stand, "ArmorStand$armorItems"));
            call(stand, "setItemSlot", EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND, 3));
            check(out, "head slot in the list", 3, armor.get(3).getCount());
            armor.get(3).shrink(1);
            check(out, "head slot after shrink", 2, ((LivingEntity) stand).getItemBySlot(EquipmentSlot.HEAD).getCount());
            // 거치대의 투명은 효과가 아니라 필드가 정한다
            stand.setInvisible(true);
            check(out, "invisible field", true, get(stand, "ArmorStand$invisible"));
            stand.discard();
            return null;
        });
    }

    /** 월드 밖에서 놓은 장비는(놓은 뒤 고친 것도) 넣은 뒤 서버에 있다. */
    @SuppressWarnings("unchecked")
    private static void detachedEquipment(List<String> out) {
        Mob zombie = (Mob) make(EntityType.ZOMBIE, -2, 2);
        ItemStack held = new ItemStack(Items.DIAMOND, 5);
        NonNullList<ItemStack> hands = (NonNullList<ItemStack>) get(zombie, "Mob$handItems");
        hands.set(0, held);
        check(out, "detached list keeps the object", true, hands.get(0) == held);
        held.shrink(2);
        ItemStack helmet = new ItemStack(Items.DIAMOND, 1);
        call(zombie, "setItemSlot", EquipmentSlot.HEAD, helmet);
        check(out, "detached helmet", true, zombie.getItemBySlot(EquipmentSlot.HEAD) == helmet);
        Entity stand = make(EntityType.ARMOR_STAND, -3, 2);
        call(stand, "setItemSlot", EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND, 4));
        on(() -> {
            level.addFreshEntity(zombie, SpawnReason.CUSTOM);
            level.addFreshEntity(stand, SpawnReason.CUSTOM);
            check(out, "hand in the world", 3, zombie.getMainHandItem().getCount());
            check(out, "helmet in the world", true, zombie.getItemBySlot(EquipmentSlot.HEAD).is(Items.DIAMOND));
            check(out, "stand chest in the world", 4, ((LivingEntity) stand).getItemBySlot(EquipmentSlot.CHEST).getCount());
            zombie.discard();
            stand.discard();
            return null;
        });
    }

    /** 위치·엔티티·방향·화면 전용 필드. */
    private static void values(List<String> out) {
        Entity vex = spawn(EntityType.VEX, 3, 3);
        Entity llama = spawn(EntityType.LLAMA, 4, 3), head = spawn(EntityType.LLAMA, 5, 3);
        Entity frameless = spawn(EntityType.CREEPER, 6, 3);
        on(() -> {
            check(out, "vex bound origin default", null, get(vex, "Vex$boundOrigin"));
            BlockPos p = new BlockPos(at.x(), at.y() + 5, at.z());
            set(vex, "Vex$boundOrigin", p);
            check(out, "vex bound origin", p, call(vex, "getBoundOrigin"));
            check(out, "caravan head default", null, get(llama, "Llama$caravanHead"));
            set(llama, "Llama$caravanHead", head);
            check(out, "caravan head", true, get(llama, "Llama$caravanHead") == head);
            check(out, "in caravan", true, call(llama, "inCaravan"));
            Entity outside = EntityType.LLAMA.create(level, EntitySpawnReason.COMMAND);
            check(out, "an entity outside the world is refused", "UnsupportedNmsCall", thrown(() -> set(llama, "Llama$caravanHead", outside)));
            set(llama, "Llama$caravanHead", null);
            check(out, "left caravan", false, call(llama, "inCaravan"));
            // 화면 전용: 객체가 스스로 든 필드(서버에서는 늘 처음 값)
            try {
                var lerp = LivingEntity.class.getDeclaredField("lerpSteps");
                lerp.setAccessible(true);
                check(out, "lerp steps", 0, lerp.getInt(frameless));
                call(frameless, "lerpTo", 1.0, 2.0, 3.0, 0.0F, 0.0F, 3);
                check(out, "lerp steps written", 3, lerp.getInt(frameless));
            } catch (ReflectiveOperationException e) {
                out.add("lerpSteps: " + e);
            }
            for (Entity e : new Entity[] {vex, llama, head, frameless}) e.discard();
            return null;
        });
        Entity bullet = spawn(EntityType.SHULKER_BULLET, 0, 6);
        on(() -> {
            check(out, "bullet direction default", null, get(bullet, "ShulkerBullet$currentMoveDirection"));
            set(bullet, "ShulkerBullet$currentMoveDirection", Direction.WEST);
            check(out, "bullet direction", Direction.WEST, get(bullet, "ShulkerBullet$currentMoveDirection"));
            bullet.discard();
            return null;
        });
    }

    private static DamageSource last(LivingEntity e) { return (DamageSource) call(e, "getLastDamageSource"); }

    /** 마지막 피해 원인: 몹·플레이어. 40틱이 지나면 바닐라 규칙대로 없다. */
    private static void damage(List<String> out, ServerPlayer sp) {
        LivingEntity cow = (LivingEntity) spawn(EntityType.COW, -4, -4);
        on(() -> {
            check(out, "no damage yet", null, last(cow));
            DamageSource by = level.damageSources().playerAttack(sp);
            check(out, "cow hurt", true, cow.hurtServer(level, by, 1.0F));
            DamageSource last = last(cow);
            check(out, "last damage type", "player", last == null ? null : last.getMsgId());
            check(out, "last damage attacker", true, last != null && last.getEntity() == sp && last.getDirectEntity() == sp);
            set(cow, "LivingEntity$lastDamageSource", level.damageSources().cactus());
            check(out, "written damage type", "cactus", last(cow).getMsgId());
            sp.getAbilities().invulnerable = false;
            return null;
        });
        server.tick(42);
        on(() -> {
            check(out, "damage older than 40 ticks", null, last(cow));
            cow.discard();
            return null;
        });
    }

    /** 몹이 쥔 목표: 선택기의 것과 같은 객체. */
    private static void goals(List<String> out) {
        Mob zombie = (Mob) spawn(EntityType.ZOMBIE, -5, 2);
        Mob sheep = (Mob) spawn(EntityType.SHEEP, -6, 2);
        on(() -> {
            Object door = get(zombie, "Zombie$breakDoorGoal");
            check(out, "break door goal", "BreakDoorGoal", door.getClass().getSimpleName());
            check(out, "same goal object", true, door == get(zombie, "Zombie$breakDoorGoal"));
            call(zombie, "setCanBreakDoors", true);
            check(out, "door goal in the selector", true, zombie.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() == door));
            call(zombie, "setCanBreakDoors", false);
            check(out, "door goal removed", false, zombie.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() == door));
            Object eat = get(sheep, "Sheep$eatBlockGoal");
            check(out, "eat goal is the selector's", true, sheep.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() == eat));
            check(out, "a goal of another mob is refused", true, thrown(() -> set(sheep, "Sheep$eatBlockGoal", get(spawnSheep(), "Sheep$eatBlockGoal"))).equals("UnsupportedNmsCall"));
            zombie.discard();
            sheep.discard();
            return null;
        });
    }

    private static Entity spawnSheep() {
        Entity s = make(EntityType.SHEEP, -7, 2);
        level.addFreshEntity(s, SpawnReason.CUSTOM);
        return s;
    }

    /** 습격 시작·합류·대장·저장: 서버 습격의 같은 메서드. */
    private static void raid(List<String> out, ServerPlayer sp) {
        Entity pillager = spawn(EntityType.PILLAGER, 2, -5);
        BlockPos center = new BlockPos(at.x(), at.y(), at.z());
        on(() -> {
            sp.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            var raids = call(level, "getRaids");
            var raid = (net.minecraft.world.entity.raid.Raid) call(raids, "createOrExtendRaid", sp, center);
            if (raid == null) {
                out.add("no raid was made");
                return null;
            }
            check(out, "the raid is the one at the spot", true, call(level, "getRaidAt", center) == raid);
            check(out, "get or create finds it", true, call(raids, "getOrCreateRaid", level, center) == raid);
            call(raid, "joinRaid", 1, pillager, null, true);
            check(out, "raiders alive", 1, raid.getTotalRaidersAlive());
            check(out, "raider raid", true, call(pillager, "getCurrentRaid") == raid);
            call(raid, "setLeader", 1, pillager);
            check(out, "leader", true, raid.getLeader(1) == pillager);
            CompoundTag t = (CompoundTag) call(raid, "save", new CompoundTag());
            check(out, "saved center", center.getX(), t.getInt("CX"));
            check(out, "saved id", raid.getId(), t.getInt("Id"));
            call(raid, "removeLeader", 1);
            check(out, "no leader", null, raid.getLeader(1));
            call(raid, "removeFromRaid", pillager, true);
            check(out, "raiders left", 0, raid.getTotalRaidersAlive());
            Entity outside = EntityType.PILLAGER.create(level, EntitySpawnReason.COMMAND);
            check(out, "a raider outside the world is refused", "UnsupportedNmsCall", thrown(() -> call(raid, "addWaveMob", 1, outside, true)));
            BlockPos moved = center.offset(3, 0, 0);
            call(raid, "setCenter", moved);
            check(out, "moved center", moved, raid.getCenter());
            raid.stop();
            check(out, "stopped", true, raid.isStopped());
            pillager.discard();
            return null;
        });
    }
}
