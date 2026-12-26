import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.*;
import net.minecraft.server.level.*;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.entity.*;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

import java.io.*;
import java.lang.reflect.*;
import java.util.*;

/** 바닐라 쪽: 장면마다 틱을 돌려 몹의 자리·속도·목표·난수를 한 줄씩 적는다. 같은 씨앗을 양쪽에 똑같이 넣는다. */
public class Sim {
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

    static Field SEED, ERND, TICKS, GOALS, TARGETS, TICKLIST;

    static long seed(RandomSource r) throws Exception {
        return r instanceof LegacyRandomSource
                ? ((java.util.concurrent.atomic.AtomicLong) SEED.get(r)).get()
                : -1;
    }

    static String goals(GoalSelector g) {
        StringBuilder s = new StringBuilder();
        g.getRunningGoals()
                .sorted(Comparator.comparingInt(WrappedGoal::getPriority))
                .forEach(w -> s.append(w.getPriority()).append(','));
        return s.toString();
    }

    static String line(Entity e, int base) throws Exception {
        StringBuilder s =
                new StringBuilder()
                        .append(e.getId() - base)
                        .append(' ')
                        .append(EntityType.getKey(e.getType()).getPath())
                        .append(' ')
                        .append(e.getX())
                        .append(' ')
                        .append(e.getY())
                        .append(' ')
                        .append(e.getZ())
                        .append(" r")
                        .append(e.getYRot())
                        .append(' ')
                        .append(e.getXRot());
        var v = e.getDeltaMovement();
        s.append(" v").append(v.x).append(' ').append(v.y).append(' ').append(v.z);
        if (e instanceof LivingEntity l)
            s.append(" h")
                    .append(l.yHeadRot)
                    .append(" b")
                    .append(l.yBodyRot)
                    .append(" hp")
                    .append(l.getHealth());
        if (e instanceof Mob m) {
            s.append(" g")
                    .append(goals((GoalSelector) GOALS.get(m)))
                    .append(" t")
                    .append(goals((GoalSelector) TARGETS.get(m)));
            var br = m.getBrain();
            var act = new TreeSet<String>();
            br.getActiveActivities().forEach(x -> act.add(x.getName()));
            s.append(" a").append(act.toString().replace(" ", ""));
        }
        s.append(" p")
                .append(e.getPose().ordinal())
                .append(" e")
                .append(e.getEyeHeight())
                .append(" w")
                .append(e.getBbWidth());
        s.append(" s").append(seed((RandomSource) ERND.get(e)));
        return s.toString();
    }

    static void relight(ServerLevel l) throws Exception {
        var e = l.getChunkSource().getLightEngine();
        for (int i = 0; i < 200 && (i < 3 || e.hasLightWork()); i++) {
            e.tryScheduleUpdate();
            Thread.sleep(5);
        }
    }

    static void flat(ServerLevel l) {
        for (int x = -16; x <= 16; x++)
            for (int z = -16; z <= 16; z++)
                for (int y = -63; y <= -50; y++)
                    l.setBlock(
                            new BlockPos(x, y, z),
                            (y <= -62 ? Blocks.DIRT : y == -61 ? Blocks.GRASS_BLOCK : Blocks.AIR)
                                    .defaultBlockState(),
                            2 | 16 | 32);
    }

    public static void main(String[] a) throws Exception {
        SEED = f(LegacyRandomSource.class, "seed");
        ERND = f(Entity.class, "random");
        TICKS = f(MinecraftServer.class, "tickCount");
        GOALS = f(Mob.class, "goalSelector");
        TARGETS = f(Mob.class, "targetSelector");
        TICKLIST = f(ServerLevel.class, "entityTickList");
        MinecraftServer s = Boot.start();
        for (var fl : BuiltInRegistries.FLUID)
            if (fl instanceof net.minecraft.world.level.material.FlowingFluid)
                f(net.minecraft.world.level.material.FlowingFluid.class, "shapes")
                        .set(
                                fl,
                                new HashMap<Object, Object>() {
                                    public Object computeIfAbsent(
                                            Object k, java.util.function.Function g) {
                                        return g.apply(k);
                                    }
                                }); // 첫 조회가 굳히는 높이를 없앤다
        ServerLevel l = s.overworld();
        s.submit(
                        () -> {
                            for (int x = -9; x <= 9; x++)
                                for (int z = -9; z <= 9; z++) l.setChunkForced(x, z, true);
                        })
                .join();
        Thread.sleep(5000);
        s.submit(
                        () -> {
                            try (PrintWriter w =
                                    new PrintWriter(System.getenv("MOB_DIFF_OUT") + "/v-sim.txt")) {
                                Method check = null;
                                int id = 100000;
                                var levelData =
                                        (net.minecraft.world.level.storage.ServerLevelData)
                                                l.getLevelData();
                                l.getGameRules()
                                        .getRule(GameRules.RULE_DOMOBSPAWNING())
                                        .set(false, s);
                                for (var sp : Scenes.list(a[0])) {
                                    List<Entity> old = new ArrayList<>();
                                    l.getAllEntities().forEach(old::add);
                                    old.forEach(Entity::discard);
                                    flat(l);
                                    SplittableRandom r = new SplittableRandom(sp.name().hashCode());
                                    Scenes.terrain(
                                            sp.terrain(),
                                            r,
                                            (x, y, z, b) ->
                                                    l.setBlock(
                                                            new BlockPos(x, y, z),
                                                            BuiltInRegistries.BLOCK
                                                                    .get(new ResourceLocation(b))
                                                                    .defaultBlockState(),
                                                            2));
                                    relight(l);
                                    ((Map<?, ?>)
                                                    f(
                                                                    net.minecraft.world
                                                                            .RandomSequences.class,
                                                                    "sequences")
                                                            .get(l.getRandomSequences()))
                                            .clear();
                                    f(Collections.class, "r").set(null, new Random(77));
                                    net.minecraft.world.level.levelgen.RandomSupport.resetSeeds();
                                    id += 1000;
                                    int base = id;
                                    long t0 = 10000;
                                    levelData.setGameTime(t0);
                                    l.setDayTime(sp.time());
                                    TICKS.setInt(s, (int) t0);
                                    l.updateSkyBrightness();
                                    for (int i = 0; i < sp.mobs().length; i++) {
                                        Entity e =
                                                BuiltInRegistries.ENTITY_TYPE
                                                        .get(new ResourceLocation(sp.mobs()[i]))
                                                        .create(l);
                                        e.setId(base + i);
                                        e.setUUID(new UUID(7, i));
                                        long sd = r.nextLong();
                                        if (TRM.containsKey(sp.name())) {
                                            TraceRandom tr = new TraceRandom(sd);
                                            tr.tag = "E " + sp.name() + " |";
                                            ERND.set(e, tr);
                                        } else ((RandomSource) ERND.get(e)).setSeed(sd);
                                        e.moveTo(
                                                i * 5 + 0.5,
                                                sp.terrain() == 2 ? -58 : -60,
                                                0.5,
                                                0,
                                                0);
                                        if (e instanceof LivingEntity q) {
                                            q.setYHeadRot(0);
                                            q.setYBodyRot(0);
                                        }
                                        l.addFreshEntity(e);
                                        if (e instanceof LivingEntity q) {
                                            int[] n = Seeds.fix(q.getBrain());
                                            if (e instanceof Mob mm)
                                                Seeds.entity(
                                                        mm,
                                                        ((GoalSelector) GOALS.get(mm))
                                                                .getAvailableGoals().stream()
                                                                        .map(WrappedGoal::getGoal)
                                                                        .toList());
                                            if (n[0] + n[1] > 0)
                                                System.out.println(
                                                        "BR " + sp.name() + ' ' + n[0] + ' '
                                                                + n[1]);
                                        }
                                    }
                                    ((java.util.concurrent.atomic.AtomicInteger)
                                                    f(Entity.class, "ENTITY_COUNTER").get(null))
                                            .set(base + sp.mobs().length - 1);
                                    long lsd = r.nextLong();
                                    if (TRM.containsKey(sp.name())) {
                                        TraceRandom tr = new TraceRandom(lsd);
                                        tr.tag = "L " + sp.name() + " |";
                                        f(net.minecraft.world.level.Level.class, "random")
                                                .set(l, tr);
                                    } else l.random.setSeed(lsd);
                                    w.println("# " + sp.name());
                                    for (int t = 1; t <= sp.ticks(); t++) {
                                        TraceRandom.on = TRM.getOrDefault(sp.name(), -1) == t;
                                        levelData.setGameTime(t0 + t);
                                        l.setDayTime(sp.time() + t);
                                        TICKS.setInt(s, (int) t0 + t);
                                        l.updateSkyBrightness();
                                        ((EntityTickList) TICKLIST.get(l))
                                                .forEach(
                                                        e -> {
                                                            if (e.isRemoved()) return;
                                                            e.checkDespawn();
                                                            Entity v = e.getVehicle();
                                                            if (v != null) {
                                                                if (!v.isRemoved()
                                                                        && v.hasPassenger(e))
                                                                    return;
                                                                e.stopRiding();
                                                            }
                                                            l.tickNonPassenger(e);
                                                        });
                                        List<Entity> now = new ArrayList<>();
                                        l.getAllEntities().forEach(now::add);
                                        now.sort(Comparator.comparingInt(Entity::getId));
                                        if (sp.name().equals(System.getenv("MEM"))) {
                                            var m = (Mob) now.get(0);
                                            Object lt =
                                                    m.getBrain()
                                                            .getMemory(
                                                                    net.minecraft.world.entity.ai
                                                                            .memory.MemoryModuleType
                                                                            .LOOK_TARGET)
                                                            .orElse(null);
                                            System.out.println(
                                                    "MEM "
                                                            + t
                                                            + " "
                                                            + (lt == null
                                                                    ? null
                                                                    : ((net.minecraft.world.entity
                                                                                            .ai
                                                                                            .behavior
                                                                                            .PositionTracker)
                                                                                    lt)
                                                                            .currentPosition())
                                                            + " x"
                                                            + m.getXRot()
                                                            + " cd"
                                                            + f(
                                                                            net.minecraft.world
                                                                                    .entity.ai
                                                                                    .control
                                                                                    .LookControl
                                                                                    .class,
                                                                            "lookAtCooldown")
                                                                    .get(m.getLookControl())
                                                            + " run "
                                                            + m.getBrain().getRunningBehaviors());
                                        }
                                        for (Entity e : now)
                                            if (e.getId() >= base
                                                    && e.getId() < base + sp.mobs().length)
                                                w.println(t + " " + line(e, base));
                                        if (sp.name().equals(System.getenv("EX"))
                                                || t % 100 == 99) {
                                            StringBuilder sb = new StringBuilder();
                                            int hh = 0;
                                            for (int by = -62; by < -48; by++)
                                                for (int bx = -16; bx <= 16; bx++)
                                                    for (int bz = -16; bz <= 16; bz++) {
                                                        String nm =
                                                                l.getBlockState(
                                                                                new net.minecraft
                                                                                        .core
                                                                                        .BlockPos(
                                                                                        bx, by, bz))
                                                                        .toString()
                                                                        .replace("Block{", "")
                                                                        .replace("}", "")
                                                                        .replace("[", ";")
                                                                        .replace("]", "");
                                                        hh = hh * 31 + nm.hashCode();
                                                        if (System.getenv("BL") != null
                                                                && !nm.equals("minecraft:air"))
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
                                                    && ("" + t).equals(System.getenv("BL")))
                                                System.out.println(sb);
                                            if (t % 100 == 99) w.println(t + " B" + hh);
                                        }
                                        int extra = 0;
                                        for (Entity e : now)
                                            if (e.getId() < base
                                                    || e.getId() >= base + sp.mobs().length) {
                                                extra++;
                                                if (sp.name().equals(System.getenv("EX")))
                                                    System.out.println(
                                                            "EX " + t + " " + line(e, base));
                                            }
                                        w.println(t + " L" + seed(l.random) + " extra" + extra);
                                    }
                                }
                            } catch (Throwable e) {
                                e.printStackTrace();
                            }
                        })
                .join();
        Runtime.getRuntime().halt(0);
    }

    static class GameRules {
        static net.minecraft.world.level.GameRules.Key<
                        net.minecraft.world.level.GameRules.BooleanValue>
                RULE_DOMOBSPAWNING() {
            return net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING;
        }
    }
}
