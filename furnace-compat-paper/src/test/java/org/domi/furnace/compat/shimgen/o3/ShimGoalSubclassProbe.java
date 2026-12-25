package org.domi.furnace.compat.shimgen.o3;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;
import java.util.jar.JarFile;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import org.bukkit.Bukkit;
import org.bukkit.craftbukkit.CraftServer;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftEntity;
import org.bukkit.event.entity.CreatureSpawnEvent.SpawnReason;
import org.domi.furnace.api.internal.Internals;
import org.domi.furnace.compat.CompatTestPlugin;
import org.domi.furnace.compat.nms.NmsClassTransformer;
import org.domi.furnace.compat.nms.NmsGoals;
import org.domi.furnace.compat.nms.UnsupportedNmsCall;
import org.domi.furnace.compat.nms.gen.FieldRedirects;
import org.domi.furnace.compat.paper.fixtures.JarCompiler;
import org.domi.furnace.test.FurnaceTestServer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * 바닐라 몹 목표를 상속한 플러그인 목표(docs/compat/plugin-built-goals-2026-12-22.md) — 전체 껍데기 쪽. {@link GoalSubclassShellTest} 가 전체 껍데기 로더에 올려 부른다.
 * 플러그인 클래스는 실제처럼 jar 로 컴파일해 연결기({@link NmsClassTransformer})를 거쳐 올린다.
 * 1) 하위 클래스의 재정의를 서버 선택기가 부르고, {@code super} 는 Paper 몸통이 플러그인 목표 자신의 필드로 돈다(공격·표적 고르기·칸 찾아가기·되받아치기).
 * 2) 손 생성자가 없는 바닐라 목표를 그대로 만들어도 Paper 몸통으로 돈다.
 * 3) {@code new MeleeAttackGoal(…)} 와 서버 몹의 목표는 지금처럼 서버 목표의 보기이고, 필드는 서버 값이다. 서버에 없는 값은 이름을 밝혀 던진다.
 */
public final class ShimGoalSubclassProbe {
    static FurnaceTestServer server;
    static ServerLevel level;
    static org.domi.furnace.api.world.BlockPos at;

    private ShimGoalSubclassProbe() {}

    static <T> T on(Supplier<T> task) { return server.onRegion(at, task); }

    static void check(List<String> out, String what, Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) out.add(what + ": expected <" + expected + "> but was <" + actual + ">");
    }

    static Mob spawn(EntityType<?> type, double dx, double dz) {
        Mob m = (Mob) type.create(level, EntitySpawnReason.COMMAND);
        m.moveTo(at.x() + dx, at.y(), at.z() + dz, 0.0F, 0.0F);
        if (!on(() -> level.addFreshEntity(m, SpawnReason.CUSTOM))) throw new IllegalStateException("not added: " + type);
        return m;
    }

    static org.domi.furnace.server.entity.Mob serverMob(Mob m) {
        return on(() -> Internals.get().entityNow(((CraftEntity) m.getBukkitEntity()).furnaceHandle(), org.domi.furnace.server.entity.Mob.class));
    }

    static void clearGoals(Mob m) {
        var s = serverMob(m);
        on(() -> {
            s.goalSelector().removeAllGoals(g -> true);
            s.targetSelector().removeAllGoals(g -> true);
            return null;
        });
    }

    /** 얇은 틀(시험 컴파일 세계)에 없는 바닐라 생성자·메서드 — 컴파일에만 쓴다. */
    private static final Map<String, String> STUBS = Map.of("net.minecraft.world.entity.ai.goal.MoveToBlockGoal", """
            package net.minecraft.world.entity.ai.goal;
            public abstract class MoveToBlockGoal extends Goal {
                protected BlockPosHolder unused;
                protected int tryTicks;
                public MoveToBlockGoal(net.minecraft.world.entity.PathfinderMob mob, double speed, int range) {}
                public boolean canUse() { return false; }
                protected int nextStartTick(net.minecraft.world.entity.PathfinderMob mob) { return 0; }
                protected boolean isReachedTarget() { return false; }
                protected abstract boolean isValidTarget(net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos);
                protected static class BlockPosHolder {}
            }
            """);

    private static final Map<String, String> PLUGIN = Map.of(
            "goalplug.Melee", """
                    package goalplug;
                    public class Melee extends net.minecraft.world.entity.ai.goal.MeleeAttackGoal {
                        public int asked, started, ticked, stopped;
                        public Melee(net.minecraft.world.entity.PathfinderMob mob) { super(mob, "x".length() * 1.25, true); }
                        @Override public boolean canUse() { asked++; return super.canUse(); }
                        @Override public void start() { started++; super.start(); }
                        @Override public void tick() { ticked++; super.tick(); }
                        @Override public void stop() { stopped++; super.stop(); }
                        public Object owner() { return this.mob; }
                    }
                    """,
            "goalplug.Nearest", """
                    package goalplug;
                    public class Nearest extends net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal<net.minecraft.world.entity.animal.Chicken> {
                        public int asked, started;
                        public Nearest(net.minecraft.world.entity.Mob mob) { super(mob, net.minecraft.world.entity.animal.Chicken.class, 1, false, false, null); }
                        @Override public boolean canUse() { asked++; return super.canUse(); }
                        @Override public void start() { started++; super.start(); }
                    }
                    """,
            "goalplug.Hurt", """
                    package goalplug;
                    public class Hurt extends net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal {
                        public int started;
                        public Hurt(net.minecraft.world.entity.PathfinderMob mob) { super(mob); setAlertOthers(); }
                        @Override public void start() { started++; super.start(); }
                    }
                    """,
            "goalplug.ToBlock", """
                    package goalplug;
                    public class ToBlock extends net.minecraft.world.entity.ai.goal.MoveToBlockGoal {
                        public final net.minecraft.core.BlockPos want;
                        public int looked;
                        public ToBlock(net.minecraft.world.entity.PathfinderMob mob, net.minecraft.core.BlockPos want) { super(mob, 1.0, 8); this.want = want; }
                        @Override protected int nextStartTick(net.minecraft.world.entity.PathfinderMob mob) { return 1; }
                        @Override protected boolean isValidTarget(net.minecraft.world.level.LevelReader level, net.minecraft.core.BlockPos pos) { looked++; return pos.equals(want); }
                        public double acceptedDistance() { return 2.0; }   // vanilla paths end one block short
                        public boolean reached() { return isReachedTarget(); }
                    }
                    """,
            "goalplug.Anonymous", """
                    package goalplug;
                    public class Anonymous {
                        public static int floats;
                        public static net.minecraft.world.entity.ai.goal.Goal make(net.minecraft.world.entity.Mob mob) {
                            return new net.minecraft.world.entity.ai.goal.FloatGoal(mob) {
                                @Override public boolean canUse() { floats++; return super.canUse(); }
                            };
                        }
                        public static net.minecraft.world.entity.ai.goal.Goal exact(net.minecraft.world.entity.Mob mob) { return new net.minecraft.world.entity.ai.goal.FloatGoal(mob); }
                    }
                    """);

    /** 서버의 플러그인 로더처럼 jar 클래스를 연결기로 바꿔 정의한다. */
    private static final class Loader extends ClassLoader {
        final Map<String, byte[]> own;
        final NmsClassTransformer t;

        Loader(Map<String, byte[]> own, NmsClassTransformer t) {
            super(ShimGoalSubclassProbe.class.getClassLoader());
            this.t = t;
            this.own = own;
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            byte[] b = own.get(name);
            if (b == null) throw new ClassNotFoundException(name);
            byte[] x = t.transform(name, b);
            return defineClass(name, x != null ? x : b, 0, (x != null ? x : b).length);
        }
    }

    private static Loader plugin() throws Exception {
        Map<String, String> src = new HashMap<>(PLUGIN);
        src.putAll(STUBS);
        Path jar = JarCompiler.jar(Files.createTempDirectory("goalplug").resolve("goalplug.jar"), "name: GoalPlug\nversion: '1'\nmain: goalplug.Melee\n", src, Set.of("net.minecraft."));
        Map<String, byte[]> own = new HashMap<>();
        try (JarFile jf = new JarFile(jar.toFile())) {
            for (var e : java.util.Collections.list(jf.entries())) {
                if (!e.getName().endsWith(".class")) continue;
                try (InputStream in = jf.getInputStream(e)) {
                    own.put(e.getName().substring(0, e.getName().length() - 6).replace('/', '.'), in.readAllBytes());
                }
            }
        }
        return new Loader(own, NmsClassTransformer.forJar("GoalPlug", jar, NmsClassTransformer.Options.DEFAULT));
    }

    private static Goal make(Loader l, String cls, Class<?>[] types, Object... args) {
        try {
            return (Goal) l.loadClass(cls).getConstructor(types).newInstance(args);
        } catch (java.lang.reflect.InvocationTargetException e) {
            throw new IllegalStateException(cls, e.getCause());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(cls, e);
        }
    }

    private static Object read(Object o, String field) {
        try {
            return o.getClass().getField(field).get(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Object call(Object o, String method) {
        try {
            return o.getClass().getMethod(method).invoke(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int count(Object o, String field) { return (Integer) read(o, field); }

    public static List<String> run() throws Exception {
        server = FurnaceTestServer.builder().failFast(false).exposeCompatToNative(true).plugin(CompatTestPlugin.class).start();
        List<String> out = new ArrayList<>();
        try {
            Bukkit.setServer(CraftServer.INSTANCE);
            var tp = server.join("GoalSubclass");
            server.tick(3);
            var loc = tp.player().location();
            at = new org.domi.furnace.api.world.BlockPos((int) Math.floor(loc.x()) + 3, (int) Math.floor(loc.y()), (int) Math.floor(loc.z()) + 3);
            level = ((CraftWorld) Bukkit.getWorlds().get(0)).getHandle();
            Loader l = plugin();
            ownerFields(out);
            views(out);
            targetAndMelee(out, l);
            hurtBy(out, l);
            toBlock(out, l);
            exactAndAnonymous(out, l);
        } finally {
            server.close();
        }
        return out;
    }

    /** NmsGoals 의 주인 몹 필드 목록: 각 클래스의 Paper 생성자 몸통이 첫 인자를 그 필드에 넣는다. */
    @SuppressWarnings("unchecked")
    private static void ownerFields(List<String> out) throws Exception {
        var f = NmsGoals.class.getDeclaredField("OWNER_FIELDS");
        f.setAccessible(true);
        Map<String, Boolean> seen = new HashMap<>();
        Set<String> keys = (Set<String>) f.get(null);
        for (String l : new String(ShimGoalSubclassProbe.class.getClassLoader().getResourceAsStream("META-INF/furnace/field-redirects.tsv").readAllBytes(),
                java.nio.charset.StandardCharsets.UTF_8).split("\n")) {
            String[] r = l.split("\t");
            if (r.length < 3 || !r[0].startsWith("net/minecraft/world/entity/")) continue;   // ai/goal 의 목표와 몹 안쪽 목표(Cat$CatAvoidEntityGoal …)
            String key = r[0].substring(r[0].lastIndexOf('/') + 1) + "#" + r[1];
            if (!keys.contains(key)) continue;
            ClassNode cn = new ClassNode();
            try (InputStream in = ShimGoalSubclassProbe.class.getClassLoader().getResourceAsStream(r[0] + ".class")) {
                new ClassReader(in.readAllBytes()).accept(cn, 0);
            }
            boolean ok = false;
            for (MethodNode m : cn.methods) {
                if (!m.name.equals("<init>")) continue;
                for (AbstractInsnNode in : m.instructions) {
                    if (!(in instanceof FieldInsnNode fi) || fi.getOpcode() != Opcodes.PUTFIELD || !fi.name.equals(r[1]) || !fi.owner.equals(r[0])) continue;
                    AbstractInsnNode from = fi.getPrevious();
                    if (from.getOpcode() == Opcodes.CHECKCAST) from = from.getPrevious();   // RangedAttackGoal: (Mob) rangedAttackMob
                    if (from instanceof VarInsnNode v && v.getOpcode() == Opcodes.ALOAD && v.var == 1) ok = true;
                }
            }
            seen.put(key, ok);
        }
        for (String k : keys) if (!Boolean.TRUE.equals(seen.get(k))) out.add("owner field " + k + ": no constructor stores its first argument there");
    }

    /** 서버 목표의 보기와 {@code new} 로 만든 바닐라 목표는 서버로 간다. */
    private static void views(List<String> out) {
        Mob chicken = spawn(EntityType.CHICKEN, 0.5, 0.5);
        Goal tempt = null;
        Goal floats = null;
        for (WrappedGoal w : chicken.goalSelector.getAvailableGoals()) {
            if (w.getGoal() instanceof TemptGoal) tempt = w.getGoal();
            if (w.getGoal() instanceof FloatGoal) floats = w.getGoal();
        }
        check(out, "tempt is a server view", true, tempt.furnaceServerView());
        check(out, "view owner mob", true, FieldRedirects.get$TemptGoal$mob((TemptGoal) tempt) == chicken);
        check(out, "view float mob", true, FieldRedirects.get$FloatGoal$mob((FloatGoal) floats) == chicken);
        check(out, "view canUse asks the server", false, floats.canUse());
        check(out, "view player (server field, empty)", null, FieldRedirects.get$TemptGoal$player((TemptGoal) tempt));
        try {
            FieldRedirects.get$TemptGoal$targetingConditions((TemptGoal) tempt);
            out.add("view targetingConditions: expected UnsupportedNmsCall (the server goal keeps no such object)");
        } catch (UnsupportedNmsCall expected) {
            check(out, "names the field", true, expected.getMessage().contains("TemptGoal#targetingConditions"));
        }
        MeleeAttackGoal exact = on(() -> new MeleeAttackGoal((PathfinderMob) chicken, 1.5, false));
        check(out, "new MeleeAttackGoal stays a server goal", true, exact.furnaceServerView());
        check(out, "its speed is the server value", 1.5, FieldRedirects.get$MeleeAttackGoal$speedModifier(exact));
        chicken.getBukkitEntity().remove();
    }

    /** 표적 고르기 + 공격: 좀비가 플러그인 목표로 닭을 골라 때린다. */
    private static void targetAndMelee(List<String> out, Loader l) {
        Mob zombie = spawn(EntityType.ZOMBIE, 2.5, 0.5);
        Mob chicken = spawn(EntityType.CHICKEN, 5.5, 0.5);
        clearGoals(zombie);
        clearGoals(chicken);
        Goal nearest = on(() -> make(l, "goalplug.Nearest", new Class<?>[] {Mob.class}, zombie));
        Goal melee = on(() -> make(l, "goalplug.Melee", new Class<?>[] {PathfinderMob.class}, zombie));
        check(out, "plugin melee is its own goal", false, melee.furnaceServerView());
        check(out, "melee owner (own field)", true, call(melee, "owner") == zombie);
        check(out, "melee speed (own field)", 1.25, FieldRedirects.get$MeleeAttackGoal$speedModifier((MeleeAttackGoal) melee));
        check(out, "melee flags from the Paper constructor", true, melee.getFlags().hasElement(Goal.Flag.MOVE) && melee.getFlags().hasElement(Goal.Flag.LOOK));
        zombie.targetSelector.addGoal(1, nearest);
        zombie.goalSelector.addGoal(1, melee);
        check(out, "selector shows the plugin object", true, zombie.goalSelector.getAvailableGoals().iterator().next().getGoal() == melee);
        var victim = serverMob(chicken);
        float before = on(victim::health);
        boolean hurt = false;
        for (int i = 0; i < 120 && !hurt; i++) {
            server.tick(1);
            hurt = on(() -> victim.health() < before || victim.isRemoved());
        }
        check(out, "nearest asked", true, count(nearest, "asked") > 0);
        check(out, "nearest picked the chicken", true, count(nearest, "started") > 0);
        check(out, "melee started", true, count(melee, "started") > 0);
        check(out, "melee ticked", true, count(melee, "ticked") > 0);
        check(out, "melee hurt the chicken", true, hurt);
        zombie.goalSelector.removeGoal(melee);
        check(out, "removed", 0, zombie.goalSelector.getAvailableGoals().size());
        zombie.getBukkitEntity().remove();
        if (chicken.isAlive()) chicken.getBukkitEntity().remove();
    }

    /** 되받아치기: 맞은 돼지가 때린 좀비를 표적으로 삼는다. */
    private static void hurtBy(List<String> out, Loader l) {
        Mob pig = spawn(EntityType.PIG, 2.5, 3.5);
        Mob zombie = spawn(EntityType.ZOMBIE, 4.5, 3.5);
        clearGoals(pig);
        clearGoals(zombie);
        Goal hurt = on(() -> make(l, "goalplug.Hurt", new Class<?>[] {PathfinderMob.class}, pig));
        pig.targetSelector.addGoal(1, hurt);
        server.tick(5);   // 바닐라처럼 태어난 그 틱(시각 0)에 맞은 것은 처음 값과 같아 되받아치지 않는다
        on(() -> {
            ((org.bukkit.entity.LivingEntity) pig.getBukkitEntity()).damage(1.0, zombie.getBukkitEntity());
            return null;
        });
        for (int i = 0; i < 20 && count(hurt, "started") == 0; i++) server.tick(1);
        check(out, "hurt-by started", true, count(hurt, "started") > 0);
        check(out, "pig targets its attacker", true, on(() -> pig.getTarget()) == zombie);
        pig.getBukkitEntity().remove();
        zombie.getBukkitEntity().remove();
    }

    /** 칸 찾아가기: 손 생성자가 없는 추상 바닐라 목표를 상속한다. */
    private static void toBlock(List<String> out, Loader l) {
        Mob pig = spawn(EntityType.PIG, 0.5, 6.5);
        clearGoals(pig);
        server.tick(10);   // 땅에 내려앉게
        BlockPos stand = on(pig::blockPosition);
        BlockPos want = new BlockPos(stand.getX() + 4, stand.getY() - 1, stand.getZ());
        Goal goal = on(() -> make(l, "goalplug.ToBlock", new Class<?>[] {PathfinderMob.class, BlockPos.class}, pig, want));
        pig.goalSelector.addGoal(1, goal);
        BlockPos moving = null;
        for (int i = 0; i < 200 && !(Boolean) call(goal, "reached"); i++) {
            server.tick(1);
            BlockPos m = on(() -> FieldRedirects.get$PathfinderMob$movingTarget((PathfinderMob) pig));
            if (m != null) moving = m;
        }
        check(out, "searched blocks", true, count(goal, "looked") > 0);
        check(out, "movingTarget reaches the server mob", want, moving);
        check(out, "reached the block", true, call(goal, "reached"));
        var sm = serverMob(pig);
        check(out, "a held mob object follows the server position", true, on(() -> pig.getX() == sm.x() && pig.getX() > stand.getX() + 1));
        pig.getBukkitEntity().remove();
    }

    /** 손 생성자가 없는 바닐라 목표를 그대로 / 이름 없는 하위 클래스 / 정확히 그 클래스는 서버 목표. */
    private static void exactAndAnonymous(List<String> out, Loader l) throws Exception {
        Mob cat = spawn(EntityType.CAT, 0.5, 9.5);
        clearGoals(cat);
        Class<?> lie = Class.forName("net.minecraft.world.entity.ai.goal.CatLieOnBedGoal");
        Goal g = on(() -> {
            try {
                return (Goal) lie.getConstructor(net.minecraft.world.entity.animal.Cat.class, double.class, int.class).newInstance(cat, 1.1, 8);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        check(out, "exact vanilla goal without a server twin runs Paper bodies", false, g.furnaceServerView());
        cat.goalSelector.addGoal(3, g);
        check(out, "untamed cat does not lie down", false, on(g::canUse));
        Class<?> anon = l.loadClass("goalplug.Anonymous");
        Goal sub = on(() -> {
            try {
                return (Goal) anon.getMethod("make", Mob.class).invoke(null, cat);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        Goal exact = on(() -> {
            try {
                return (Goal) anon.getMethod("exact", Mob.class).invoke(null, cat);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
        check(out, "anonymous float is its own goal", false, sub.furnaceServerView());
        check(out, "plain new FloatGoal in plugin code stays a server goal", true, exact.furnaceServerView());
        cat.goalSelector.addGoal(0, sub);
        server.tick(5);
        check(out, "anonymous canUse called by the server", true, (Integer) anon.getField("floats").get(null) > 0);
        cat.getBukkitEntity().remove();
    }
}
