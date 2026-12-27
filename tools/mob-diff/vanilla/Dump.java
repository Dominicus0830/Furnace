import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.pathfinder.*;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** 바닐라 쪽: 몹마다 목표·크기·조종기·속성·뇌 구성을 적는다. */
public class Dump {
    static Object get(Object o, Class<?> c, String n) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f.get(o);
    }

    static String cn(Object o) {
        Class<?> c = o.getClass();
        String n = c.getName();
        return c.isAnonymousClass() ? "~" + c.getSuperclass().getSimpleName() : c.getSimpleName();
    }

    static String goals(GoalSelector g) {
        StringBuilder s = new StringBuilder();
        for (WrappedGoal w : g.getAvailableGoals())
            s.append(' ')
                    .append(w.getPriority())
                    .append(':')
                    .append(cn(w.getGoal()))
                    .append(w.getGoal().getFlags());
        return s.toString();
    }

    public static void main(String[] a) throws Exception {
        MinecraftServer s = Boot.start();
        s.submit(
                        () -> {
                            try (PrintWriter w =
                                    new PrintWriter(
                                            System.getenv("MOB_DIFF_OUT") + "/v-dump.txt")) {
                                for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                                    Entity e = t.create(s.overworld());
                                    if (!(e instanceof Mob m)) continue;
                                    String n = EntityType.getKey(t).getPath();
                                    StringBuilder b = new StringBuilder();
                                    for (BlockPathTypes p : BlockPathTypes.values())
                                        if (m.getPathfindingMalus(p) != p.getMalus())
                                            b.append(' ')
                                                    .append(p)
                                                    .append('=')
                                                    .append(m.getPathfindingMalus(p));
                                    w.println(n + " malus" + b);
                                    w.println(
                                            n
                                                    + " goals"
                                                    + goals(
                                                            (GoalSelector)
                                                                    get(
                                                                            m,
                                                                            Mob.class,
                                                                            "goalSelector")));
                                    w.println(
                                            n
                                                    + " targets"
                                                    + goals(
                                                            (GoalSelector)
                                                                    get(
                                                                            m,
                                                                            Mob.class,
                                                                            "targetSelector")));
                                    w.println(
                                            n
                                                    + " size "
                                                    + m.getBbWidth()
                                                    + " "
                                                    + m.getBbHeight()
                                                    + " "
                                                    + m.getEyeHeight()
                                                    + " step "
                                                    + m.maxUpStep()
                                                    + " xp "
                                                    + get(m, Mob.class, "xpReward")
                                                    + " hp "
                                                    + m.getHealth());
                                    w.println(
                                            n
                                                    + " ctl "
                                                    + cn(m.getNavigation())
                                                    + " "
                                                    + cn(m.getMoveControl())
                                                    + " "
                                                    + cn(m.getLookControl())
                                                    + " "
                                                    + cn(m.getJumpControl())
                                                    + " "
                                                    + cn(get(m, Mob.class, "bodyRotationControl")));
                                    w.println(
                                            n
                                                    + " rot "
                                                    + m.getMaxHeadXRot()
                                                    + " "
                                                    + m.getMaxHeadYRot()
                                                    + " "
                                                    + m.getHeadRotSpeed()
                                                    + " amb "
                                                    + m.getAmbientSoundInterval()
                                                    + " air "
                                                    + m.getMaxAirSupply()
                                                    + " cluster "
                                                    + m.getMaxSpawnClusterSize()
                                                    + " leash "
                                                    + m.canBeLeashed(null == null ? null : null)
                                                    + " push "
                                                    + m.isPushable()
                                                    + " far "
                                                    + m.removeWhenFarAway(1.0E9));
                                    b = new StringBuilder();
                                    for (Attribute at : BuiltInRegistries.ATTRIBUTE)
                                        if (m.getAttributes().hasAttribute(at))
                                            b.append(' ')
                                                    .append(
                                                            BuiltInRegistries.ATTRIBUTE
                                                                    .getKey(at)
                                                                    .getPath())
                                                    .append('=')
                                                    .append(m.getAttributeBaseValue(at));
                                    w.println(n + " attr" + b);
                                    Brain<?> br = m.getBrain();
                                    TreeSet<String> mem = new TreeSet<>();
                                    for (Object k :
                                            ((Map<?, ?>) get(br, Brain.class, "memories")).keySet())
                                        mem.add(
                                                BuiltInRegistries.MEMORY_MODULE_TYPE
                                                        .getKey(
                                                                (net.minecraft.world.entity.ai
                                                                                        .memory
                                                                                        .MemoryModuleType<
                                                                                ?>)
                                                                        k)
                                                        .getPath());
                                    w.println(n + " mem " + mem);
                                    b = new StringBuilder();
                                    for (Object k :
                                            ((Map<?, ?>) get(br, Brain.class, "sensors")).keySet())
                                        b.append(' ')
                                                .append(
                                                        BuiltInRegistries.SENSOR_TYPE
                                                                .getKey(
                                                                        (net.minecraft.world.entity
                                                                                                .ai
                                                                                                .sensing
                                                                                                .SensorType<
                                                                                        ?>)
                                                                                k)
                                                                .getPath());
                                    w.println(n + " sensors" + b);
                                }
                            } catch (Throwable e) {
                                e.printStackTrace();
                            }
                        })
                .join();
        Runtime.getRuntime().halt(0);
    }
}
