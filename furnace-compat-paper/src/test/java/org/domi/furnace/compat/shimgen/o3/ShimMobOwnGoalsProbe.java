package org.domi.furnace.compat.shimgen.o3;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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

/** 몹 안쪽 목표·먹기·허기·자세 값(2026-12-22, docs/compat/mob-own-goals-2026-12-22.md) — 전체 껍데기 쪽({@link MobOwnGoalsShellTest}). */
public final class ShimMobOwnGoalsProbe {
    private static FurnaceTestServer server;
    private static ServerLevel level;
    private static org.domi.furnace.api.world.BlockPos at;

    private ShimMobOwnGoalsProbe() {}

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

    private static boolean accepts(Method m, Object[] args) {
        Class<?>[] t = m.getParameterTypes();
        for (int i = 0; i < t.length; i++) {
            if (args[i] != null && !java.lang.invoke.MethodType.methodType(t[i]).wrap().returnType().isInstance(args[i])) return false;
        }
        return true;
    }

    /** 이름과 인자로 찾은 메서드(하위 → 상위). 인자 수가 같은 이름이 둘일 수 있다(FoodData#eat). */
    private static Object call(Object self, String name, Object... args) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (Method m : c.getDeclaredMethods()) {
                if (!m.getName().equals(name) || m.getParameterCount() != args.length || m.isBridge() || !accepts(m, args)) continue;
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

    /** 보기가 든 필드(접근자가 없다)를 읽는다. 값을 주면 먼저 쓴다. */
    private static Object field(Object self, String name, Object... value) {
        for (Class<?> c = self.getClass(); c != null; c = c.getSuperclass()) {
            for (var f : c.getDeclaredFields()) {
                if (!f.getName().equals(name)) continue;
                try {
                    f.setAccessible(true);
                    if (value.length == 1) f.set(self, value[0]);
                    return f.get(self);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        throw new IllegalStateException("no field " + name + " in " + self.getClass());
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

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("Goals");
            server.awaitPlayersTicking();
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()), (int) Math.floor(loc.y()), (int) Math.floor(loc.z()));
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            ServerPlayer sp = ((CraftPlayer) Compat.player(tp.player())).getHandle();
            bee(out);
            otherGoals(out);
            poses(out);
            eating(out, sp);
            food(out, sp);
            sections(out, sp);
            tables(out);
        } finally {
            server.close();
        }
        return out;
    }

    private static Object make(String inner, Class<?> outer, Object owner) {
        try {
            var c = Class.forName(outer.getName() + "$" + inner, true, outer.getClassLoader()).getDeclaredConstructor(outer);
            c.setAccessible(true);
            return c.newInstance(owner);
        } catch (InvocationTargetException e) {
            throw rethrow(e);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    /** 벌: 서버 목표의 보기는 바깥 벌을 알고 값이 서버 목표에 닿는다. 플러그인이 만든 목표는 제 값을 든다. */
    private static void bee(List<String> out) {
        var bee = (net.minecraft.world.entity.animal.Bee) spawn(EntityType.BEE, 2.5, 0.5);
        Object hive = on(() -> get(bee, "Bee$goToHiveGoal"));
        check(out, "hive goal class", "net.minecraft.world.entity.animal.Bee$BeeGoToHiveGoal", hive.getClass().getName());
        check(out, "outer bee of a view", true, field(hive, "this$0") == bee);
        on(() -> { set(hive, "Bee_BeeGoToHiveGoal$travellingTicks", 7); return null; });
        Object again = on(() -> get(bee, "Bee$goToHiveGoal"));
        check(out, "travellingTicks on the server goal", 7, on(() -> get(again, "Bee_BeeGoToHiveGoal$travellingTicks")));
        check(out, "no hive, cannot use", false, on(() -> call(hive, "canBeeUse")));
        check(out, "empty blacklist", false, on(() -> call(hive, "isTargetBlacklisted", new net.minecraft.core.BlockPos(1, 2, 3))));
        Object pollinate = on(() -> get(bee, "Bee$beePollinateGoal"));
        check(out, "not pollinating", false, on(() -> call(pollinate, "isPollinating")));
        on(() -> { set(pollinate, "Bee_BeePollinateGoal$pollinating", true); return null; });
        check(out, "pollinating", true, on(() -> call(pollinate, "isPollinating")));
        on(() -> call(pollinate, "stopPollinating"));
        check(out, "stopped", false, on(() -> get(get(bee, "Bee$beePollinateGoal"), "Bee_BeePollinateGoal$pollinating")));

        Object mine = on(() -> make("BeeGoToHiveGoal", net.minecraft.world.entity.animal.Bee.class, bee));
        check(out, "outer bee of a plugin goal", true, field(mine, "this$0") == bee);
        on(() -> { set(mine, "Bee_BeeGoToHiveGoal$travellingTicks", 3); return null; });
        check(out, "plugin goal keeps its own value", 3, on(() -> get(mine, "Bee_BeeGoToHiveGoal$travellingTicks")));
        check(out, "server goal untouched", 7, on(() -> get(again, "Bee_BeeGoToHiveGoal$travellingTicks")));
        on(() -> call(mine, "blacklistTarget", new net.minecraft.core.BlockPos(1, 2, 3)));
        check(out, "plugin goal blacklist", true, on(() -> call(mine, "isTargetBlacklisted", new net.minecraft.core.BlockPos(1, 2, 3))));
        check(out, "plugin goal canBeeUse", false, on(() -> call(mine, "canBeeUse")));
        Object flower = on(() -> make("BeePollinateGoal", net.minecraft.world.entity.animal.Bee.class, bee));
        check(out, "plugin pollinate goal", false, on(() -> call(flower, "isPollinating")));
        check(out, "no flower nearby", false, on(() -> call(flower, "canBeeUse")));
    }

    private static void otherGoals(List<String> out) {
        var phantom = spawn(EntityType.PHANTOM, 0.5, 4.5);
        check(out, "phantom phase", "CIRCLE", String.valueOf(on(() -> get(phantom, "Phantom$attackPhase"))));
        @SuppressWarnings({"unchecked", "rawtypes"})
        Object swoop = Enum.valueOf((Class) on(() -> get(phantom, "Phantom$attackPhase")).getClass(), "SWOOP");
        on(() -> { set(phantom, "Phantom$attackPhase", swoop); return null; });
        check(out, "phantom phase written", "SWOOP", String.valueOf(on(() -> get(phantom, "Phantom$attackPhase"))));
        var panda = spawn(EntityType.PANDA, 4.5, 0.5);
        Object look = on(() -> get(panda, "Panda$lookAtPlayerGoal"));
        check(out, "panda look goal", "net.minecraft.world.entity.animal.Panda$PandaLookAtPlayerGoal", look.getClass().getName());
        check(out, "panda of the look goal", true, on(() -> get(look, "Panda_PandaLookAtPlayerGoal$panda")) == panda);
        var guardian = spawn(EntityType.GUARDIAN, 4.5, 4.5);
        check(out, "guardian attack goal", "net.minecraft.world.entity.monster.Guardian$GuardianAttackGoal", on(() -> get(guardian, "Guardian$guardianAttackGoal")).getClass().getName());
        var witch = spawn(EntityType.WITCH, 6.5, 4.5);
        check(out, "witch heal goal", "NearestHealableRaiderTargetGoal", on(() -> get(witch, "Witch$healRaidersGoal")).getClass().getSimpleName());
        var silverfish = spawn(EntityType.SILVERFISH, 6.5, 0.5);
        Object friends = on(() -> get(silverfish, "Silverfish$friendsGoal"));
        on(() -> call(friends, "notifyHurt"));
        check(out, "silverfish looks for friends", true, (Integer) on(() -> get(friends, "Silverfish_SilverfishWakeUpFriendsGoal$lookForFriends")) > 0);
        // 알 배기 이벤트: 취소하지 않으면 그 이벤트, 경험치는 1..7
        var a = (net.minecraft.world.entity.animal.Animal) spawn(EntityType.TURTLE, 8.5, 0.5);
        var b = (net.minecraft.world.entity.animal.Animal) spawn(EntityType.TURTLE, 9.5, 0.5);
        var e = on(() -> org.bukkit.craftbukkit.event.CraftEventFactory.callEntityFertilizeEggEvent(a, b));
        check(out, "fertilize egg experience", true, e.getExperience() >= 1 && e.getExperience() <= 7);
        check(out, "fertilize egg breeder", null, e.getBreeder());
    }

    private static void poses(List<String> out) {
        var cat = (net.minecraft.world.entity.animal.Cat) spawn(EntityType.CAT, 10.5, 0.5);
        on(() -> { call(cat, "setLying", true); return null; });
        on(() -> { call(cat, "updateLieDownAmount"); return null; });
        float lie = (Float) on(() -> get(cat, "Cat$lieDownAmount"));
        check(out, "cat lies down", true, lie >= 0.15F);
        check(out, "cat getter", true, (Float) on(() -> call(cat, "getLieDownAmount", 1.0F)) >= 0.15F);
        var wolf = (net.minecraft.world.entity.animal.Wolf) spawn(EntityType.WOLF, 12.5, 0.5);
        on(() -> { set(wolf, "Wolf$interestedAngle", 0.5F); set(wolf, "Wolf$interestedAngleO", 0.5F); return null; });
        check(out, "wolf angle comes back", true, on(() -> call(wolf, "getHeadRollAngle", 1.0F)) != null);
        Object offsets = field(spawn(EntityType.ILLUSIONER, 14.5, 0.5), "clientSideIllusionOffsets");
        check(out, "illusion offsets", 4, ((Object[][]) offsets)[1].length);
    }

    /** 먹기: 시작 때와 전체 틱을 서버가 적고, 놓으면 -1·0 으로 돌아간다. */
    private static void eating(List<String> out, ServerPlayer sp) {
        check(out, "not eating", -1L, on(() -> get(sp, "LivingEntity$eatStartTime")));
        var skeleton = (net.minecraft.world.entity.LivingEntity) spawn(EntityType.SKELETON, 0.5, 8.5);
        on(() -> { call(skeleton, "setItemSlot", net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.BOW)); return null; });
        on(() -> { call(skeleton, "startUsingItem", net.minecraft.world.InteractionHand.MAIN_HAND); return null; });
        check(out, "bow ticks", 72000, on(() -> get(skeleton, "LivingEntity$totalEatTimeTicks")));
        check(out, "start time", true, (Long) on(() -> get(skeleton, "LivingEntity$eatStartTime")) != -1L);
        int left = (Integer) on(() -> call(skeleton, "getUseItemRemainingTicks"));
        on(() -> call(skeleton, "updatingUsingItem"));
        check(out, "one tick of using", true, (Integer) on(() -> call(skeleton, "getUseItemRemainingTicks")) < left);
        on(() -> { call(skeleton, "releaseUsingItem"); return null; });
        check(out, "released", false, on(() -> call(skeleton, "isUsingItem")));
        check(out, "start time cleared", -1L, on(() -> get(skeleton, "LivingEntity$eatStartTime")));
    }

    private static void food(List<String> out, ServerPlayer sp) {
        var food = sp.getFoodData();
        on(() -> { set(food, "FoodData$foodLevel", 7); set(food, "FoodData$saturationLevel", 1.5F); set(food, "FoodData$tickTimer", 5); return null; });
        check(out, "food level", 7, on(() -> sp.getBukkitEntity().getFoodLevel()));
        CompoundTag tag = new CompoundTag();
        on(() -> { call(food, "addAdditionalSaveData", tag); return null; });
        check(out, "saved food", 7, tag.getInt("foodLevel"));
        check(out, "saved timer", true, tag.getInt("foodTickTimer") >= 5);
        tag.putInt("foodLevel", 12);
        on(() -> { call(food, "readAdditionalSaveData", tag); return null; });
        check(out, "read food", 12, on(food::getFoodLevel));
        check(out, "regen rate", 10, on(() -> get(food, "FoodData$saturatedRegenRate")));
        var bread = new ItemStack(Items.BREAD);
        on(() -> { call(food, "eat", bread, foodOf(bread)); return null; });
        check(out, "ate bread", 17, on(food::getFoodLevel));
        on(() -> { call(food, "tick", sp); return null; });
        check(out, "last food level", 17, on(() -> call(food, "getLastFoodLevel")));
    }

    private static Object foodOf(ItemStack stack) {
        try {
            return call(stack, "get", Class.forName("net.minecraft.core.component.DataComponents").getField("FOOD").get(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void sections(List<String> out, ServerPlayer sp) {
        var cow = spawn(EntityType.COW, 20.5, 0.5);
        check(out, "section x", at.x() + 20 >> 4, on(() -> call(cow, "moonrise$getSectionX")));
        check(out, "section y", at.y() >> 4, on(() -> call(cow, "moonrise$getSectionY")));
        Object tracked = on(() -> call(cow, "moonrise$getTrackedEntity"));
        check(out, "tracked entity", true, tracked != null && tracked.equals(on(() -> level.getChunkSource().chunkMap.entityMap.get(cow.getId()))));
        var loose = make(EntityType.COW, 0, 0);
        check(out, "loose tracked entity", null, call(loose, "moonrise$getTrackedEntity"));
        var arrow = spawn(EntityType.ARROW, 0.5, 12.5);
        check(out, "arrow state in the air", null, on(() -> get(arrow, "AbstractArrow$lastState")));
        on(() -> { set(arrow, "AbstractArrow$lastState", net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()); return null; });
        check(out, "arrow state", net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(), on(() -> get(arrow, "AbstractArrow$lastState")));
    }

    /** Paper 의 열거형 switch 표(Entity$1)·뛰기 각도 목록. */
    private static void tables(List<String> out) {
        var cow = spawn(EntityType.COW, 0.5, 16.5);
        on(() -> { call(cow, "setYRot", 30.0F); return null; });
        check(out, "rotate 90", 120.0F, on(() -> call(cow, "rotate", net.minecraft.world.level.block.Rotation.CLOCKWISE_90)));
        check(out, "mirror", -30.0F, on(() -> call(cow, "mirror", net.minecraft.world.level.block.Mirror.FRONT_BACK)));
        try {
            Class<?> c = Class.forName("net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos");
            var f = c.getDeclaredField("ALLOWED_ANGLES");
            f.setAccessible(true);
            check(out, "jump angles", List.of(65, 70, 75, 80), f.get(null));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
