package org.domi.furnace.server.entity;

import org.domi.furnace.api.GameVersion;
import org.domi.furnace.server.block.*;
import org.domi.furnace.server.entity.ai.*;
import org.domi.furnace.server.entity.ai.brain.*;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** Furnace 쪽: 바닐라 Sim 과 같은 장면을 같은 형식으로 적는다. */
public class FSim {
    static final org.domi.furnace.server.world.BlockRegistry BR =
            org.domi.furnace.server.world.BlockRegistry.load(
                    "blocks/" + GameVersion.RESOURCE_TAG + ".txt");

    static Field f(Class<?> c, String n) throws Exception {
        Field f = c.getDeclaredField(n);
        f.setAccessible(true);
        return f;
    }

    static final Map<String, Integer> TRM = new HashMap<>();

    static {
        String q = System.getenv("TR");
        if (q != null)
            for (String x : q.split(" "))
                TRM.put(x.split("@")[0], Integer.parseInt(x.split("@")[1]));
    }

    static void shuffle() throws Exception {
        f(Collections.class, "r").set(null, new Random(77));
    }

    static Field SEED;

    static long seed(RandomSource r) throws Exception {
        if (r instanceof TraceRandom t) return t.seed;
        Object o = SEED.get(r);
        return o instanceof java.util.concurrent.atomic.AtomicLong a
                ? a.get()
                : ((Number) o).longValue();
    }

    static String goals(GoalSelector g) {
        StringBuilder s = new StringBuilder();
        g.getAvailableGoals().stream()
                .filter(WrappedGoal::isRunning)
                .sorted(Comparator.comparingInt(WrappedGoal::getPriority))
                .forEach(w -> s.append(w.getPriority()).append(','));
        return s.toString();
    }

    static String line(Entity e, int base) throws Exception {
        StringBuilder s =
                new StringBuilder()
                        .append(e.id() - base)
                        .append(' ')
                        .append(e.type().name().substring(10))
                        .append(' ')
                        .append(e.x())
                        .append(' ')
                        .append(e.y())
                        .append(' ')
                        .append(e.z())
                        .append(" r")
                        .append(e.yRot())
                        .append(' ')
                        .append(e.xRot());
        s.append(" v").append(e.vx()).append(' ').append(e.vy()).append(' ').append(e.vz());
        if (e instanceof LivingEntity l)
            s.append(" h")
                    .append(l.yHeadRot())
                    .append(" b")
                    .append(l.yBodyRot())
                    .append(" hp")
                    .append(l.health());
        if (e instanceof Mob m) {
            s.append(" g")
                    .append(goals(m.goalSelector))
                    .append(" t")
                    .append(goals(m.targetSelector));
            var act = new TreeSet<String>();
            if (m.brain != null)
                for (Activity x : (Iterable<Activity>) (Iterable) m.brain.getActiveActivities())
                    act.add(x.getName());
            s.append(" a").append(act.toString().replace(" ", ""));
        }
        s.append(" p")
                .append(e.getPose())
                .append(" e")
                .append((float) e.eyeHeight())
                .append(" w")
                .append(e.bbWidth());
        s.append(" s").append(seed(e.random()));
        return s.toString();
    }

    static org.domi.furnace.server.loot.LootData loot() throws Exception {
        var repo =
                new org.domi.furnace.server.data.PackRepository(
                        java.nio.file.Path.of(System.getenv("MOB_DIFF_DATA")), null);
        repo.reload();
        repo.setSelected(List.of("vanilla"));
        var regs =
                new org.domi.furnace.server.data.TagRegistries(
                        org.domi.furnace.server.net.registry.RegistrySet.load(
                                "registries/" + GameVersion.RESOURCE_TAG + ".txt"));
        try (var rm = repo.openResourceManager()) {
            return org.domi.furnace.server.loot.LootData.load(
                    rm, new org.domi.furnace.server.loot.LootRegistries(regs, regs.loadAll(rm)));
        }
    }

    public static void main(String[] a) throws Exception {
        SEED = f(LegacyRandomSource.class, "seed");
        org.domi.furnace.server.config.EntityHandleSettings.install(
                org.domi.furnace.server.config.EntityHandleSettings.VANILLA);
        org.domi.furnace.server.item.ItemContext.install(
                new org.domi.furnace.server.data.TagRegistries(
                        org.domi.furnace.server.net.registry.RegistrySet.load(
                                "registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        var loot = loot();
        VLevel.net =
                new org.domi.furnace.server.loot.NetworkComponents(
                        new org.domi.furnace.server.data.TagRegistries(
                                org.domi.furnace.server.net.registry.RegistrySet.load(
                                        "registries/" + GameVersion.RESOURCE_TAG + ".txt")));
        int id = 100000;
        try (PrintWriter w = new PrintWriter(System.getenv("MOB_DIFF_OUT") + "/f-sim.txt")) {
            for (var sp : Scenes.list(a[0])) {
                var l = new VLevel();
                l.loot = loot;
                SplittableRandom r = new SplittableRandom(sp.name().hashCode());
                Scenes.terrain(
                        sp.terrain(),
                        r,
                        (x, y, z, b) -> l.setBlock(new Pos(x, y, z), B.defaultState(b), 2));
                l.relight();
                shuffle();
                RandomSeeds.resetSeeds();
                id += 1000;
                int base = id;
                long t0 = 10000;
                l.time = t0;
                l.day = sp.time();
                for (int i = 0; i < sp.mobs().length; i++) {
                    l.next = base + i;
                    Entity e = Entities.create(l, "minecraft:" + sp.mobs()[i]);
                    l.next = -1;
                    e.setUuid(new UUID(7, i));
                    long sd = r.nextLong();
                    if (TRM.containsKey(sp.name())) {
                        TraceRandom tr = new TraceRandom(sd);
                        tr.tag = "E " + sp.name() + " |";
                        f(Entity.class, "random").set(e, tr);
                    } else ((LegacyRandomSource) e.random()).setSeed(sd);
                    e.moveTo(i * 5 + 0.5, sp.terrain() == 2 ? -58 : -60, 0.5, 0, 0);
                    if (e instanceof LivingEntity q) {
                        q.setYHeadRot(0);
                        q.setYBodyRot(0);
                    }
                    l.addFreshEntity(e);
                    if (e instanceof Mob q) {
                        int[] n = Seeds.fix(q.brain);
                        Seeds.entity(
                                q,
                                q.goalSelector.getAvailableGoals().stream()
                                        .map(WrappedGoal::getGoal)
                                        .toList());
                        if (n[0] + n[1] > 0)
                            System.out.println("BR " + sp.name() + ' ' + n[0] + ' ' + n[1]);
                    }
                }
                l.auto = base + sp.mobs().length;
                long lsd = r.nextLong();
                if (TRM.containsKey(sp.name())) {
                    TraceRandom tr = new TraceRandom(lsd);
                    tr.tag = "L " + sp.name() + " |";
                    f(ChunkLevel.class, "random").set(l, tr);
                } else ((LegacyRandomSource) l.random()).setSeed(lsd);
                w.println("# " + sp.name());
                for (int t = 1; t <= sp.ticks(); t++) {
                    TraceRandom.on = TRM.getOrDefault(sp.name(), -1) == t;
                    l.time = t0 + t;
                    l.day = sp.time() + t;
                    l.tickEntities(k -> true, k -> true);
                    List<Entity> now = new ArrayList<>(l.entities().tickSnapshot());
                    now.removeIf(Entity::isRemoved);
                    now.sort(Comparator.comparingInt(Entity::id));
                    int extra = 0;
                    if (sp.name().equals(System.getenv("MEM"))) {
                        var m = (Mob) now.get(0);
                        Object lt = m.brain.getMemory(MemoryModuleType.LOOK_TARGET).orElse(null);
                        System.out.println(
                                "MEM "
                                        + t
                                        + " "
                                        + (lt == null
                                                ? null
                                                : Arrays.toString(
                                                        ((org.domi.furnace.server.entity.ai.brain
                                                                                .PositionTracker)
                                                                        lt)
                                                                .currentPosition()))
                                        + " x"
                                        + m.xRot()
                                        + " cd"
                                        + f(
                                                        org.domi.furnace.server.entity.ai.control
                                                                .LookControl.class,
                                                        "lookAtCooldown")
                                                .get(m.getLookControl())
                                        + " run "
                                        + m.brain.getRunningBehaviors());
                    }
                    for (Entity e : now)
                        if (e.id() >= base && e.id() < base + sp.mobs().length)
                            w.println(t + " " + line(e, base));
                        else {
                            extra++;
                            if (sp.name().equals(System.getenv("EX")))
                                System.out.println("EX " + t + " " + line(e, base));
                        }
                    if (sp.name().equals(System.getenv("EX")) || t % 100 == 99) {
                        StringBuilder sb = new StringBuilder();
                        int hh = 0;
                        for (int by = -62; by < -48; by++)
                            for (int bx = -16; bx <= 16; bx++)
                                for (int bz = -16; bz <= 16; bz++) {
                                    String nm =
                                            BR.canonicalKeyOf(l.getBlockState(new Pos(bx, by, bz)));
                                    hh = hh * 31 + nm.hashCode();
                                    if (System.getenv("BL") != null && !nm.equals("minecraft:air"))
                                        sb.append("BL ")
                                                .append(t)
                                                .append(' ')
                                                .append(bx)
                                                .append(' ')
                                                .append(by)
                                                .append(' ')
                                                .append(bz)
                                                .append(' ')
                                                .append(nm)
                                                .append('\n');
                                }
                        if (sp.name().equals(System.getenv("EX"))
                                && ("" + t).equals(System.getenv("BL"))) System.out.println(sb);
                        if (t % 100 == 99) w.println(t + " B" + hh);
                    }
                    w.println(t + " L" + seed(l.random()) + " extra" + extra);
                }
            }
        }
        System.exit(0);
    }
}
