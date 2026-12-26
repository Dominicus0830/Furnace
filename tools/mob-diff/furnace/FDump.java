package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.attribute.*;
import org.domi.furnace.server.block.*;
import org.domi.furnace.server.entity.ai.*;
import org.domi.furnace.server.entity.ai.brain.*;
import org.domi.furnace.server.entity.ai.navigation.*;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Furnace 쪽 몹 구성표. */
public class FDump {
    static Object get(Object o, Class<?> c, String n) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f.get(o);
    }

    static Object sget(Class<?> c, String n) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f.get(null);
    }

    static Brain<?> brain(Mob m) throws Exception {
        for (Class<?> c = m.getClass(); c != Object.class; c = c.getSuperclass())
            for (Field f : c.getDeclaredFields())
                if (f.getType() == Brain.class) {
                    f.setAccessible(true);
                    return (Brain<?>) f.get(m);
                }
        return null;
    }

    static String cn(Object o) {
        if (o == null) return "null";
        Class<?> c = o.getClass();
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
        org.domi.furnace.server.item.ItemContext.install(
                new org.domi.furnace.server.data.TagRegistries(
                        org.domi.furnace.server.net.registry.RegistrySet.load(
                                "registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        var l = new VLevel();
        LinkedHashSet<String> types = new LinkedHashSet<>();
        for (String s :
                java.nio.file.Files.readAllLines(
                        java.nio.file.Path.of(System.getenv("MOB_DIFF_OUT") + "/v-dump.txt")))
            types.add(s.split(" ")[0]);
        try (PrintWriter w = new PrintWriter(System.getenv("MOB_DIFF_OUT") + "/f-dump.txt")) {
            for (String n : types) {
                try {
                    Mob m = (Mob) Entities.create(l, "minecraft:" + n);
                    StringBuilder b = new StringBuilder();
                    for (PathType p : PathType.values())
                        if (m.getPathfindingMalus(p) != p.malus())
                            b.append(' ').append(p).append('=').append(m.getPathfindingMalus(p));
                    w.println(n + " malus" + b);
                    w.println(n + " goals" + goals(m.goalSelector));
                    w.println(n + " targets" + goals(m.targetSelector));
                    w.println(
                            n
                                    + " size "
                                    + m.bbWidth()
                                    + " "
                                    + m.bbHeight()
                                    + " "
                                    + (float) (m.eyeY() - m.y())
                                    + " step "
                                    + m.maxUpStep()
                                    + " xp "
                                    + m.xpReward
                                    + " hp "
                                    + m.health());
                    w.println(
                            n
                                    + " ctl "
                                    + cn(m.navigation)
                                    + " "
                                    + cn(get(m, Mob.class, "moveControl"))
                                    + " "
                                    + cn(get(m, Mob.class, "lookControl"))
                                    + " "
                                    + cn(get(m, Mob.class, "jumpControl"))
                                    + " "
                                    + cn(m.bodyRotationControl));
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
                                    + m.canBeLeashed()
                                    + " push "
                                    + m.isPushable()
                                    + " far "
                                    + m.removeWhenFarAway(1.0E9));
                    b = new StringBuilder();
                    for (Attribute at : (List<Attribute>) sget(Attribute.class, "ALL"))
                        if (m.attributes().has(at))
                            b.append(' ')
                                    .append(at.name().replace("minecraft:", ""))
                                    .append('=')
                                    .append(m.attributes().baseValue(at));
                    w.println(n + " attr" + b);
                    TreeSet<String> mem = new TreeSet<>();
                    b = new StringBuilder();
                    var br = brain(m);
                    if (br != null) {
                        for (var k : br.memoryEntries().keySet())
                            mem.add(k.toString().replace("minecraft:", ""));
                        for (String k : br.sensorKeys())
                            b.append(' ').append(k.replace("minecraft:", ""));
                    }
                    w.println(n + " mem " + mem);
                    w.println(n + " sensors" + b);
                } catch (Throwable e) {
                    w.println(n + " ERR " + e);
                    e.printStackTrace();
                }
            }
        }
        System.exit(0);
    }
}
