package org.domi.furnace.compat.nms;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import org.domi.furnace.api.internal.ChunkInternals;
import org.domi.furnace.api.internal.ChunkInternals.NavEdit;

/**
 * 몹 길찾기(2026-12-05): 월드에 있는 몹의 바닐라 {@code Mob.navigation}·{@code getNavigation} 은 서버 몹의 길찾기에 잇는 보기다 — 서버 길찾기 종류와 같은
 * 바닐라 클래스(땅·벽 타기·날기·물·물뭍)의 하위 클래스라 {@code instanceof GroundPathNavigation} 이 맞고, 공개 메서드는 전부 서버 길찾기의 같은 메서드를 부른다.
 * 길({@code Path})은 값으로 오가며, 서버가 준 길은 같은 바닐라 길 객체로 보인다(다음 노드 번호는 읽을 때 맞춘다). 생성자는 껍데기의 진짜 생성자(Paper 몸통)다.
 */
public final class NmsLinkedNavigation {

    private NmsLinkedNavigation() {}

    /** 길찾기 없이 서버가 찾은 길(엔더 드래곤 노드 길)을 바닐라 길로(없으면 null). */
    public static Path path(ChunkInternals.PathValue value) { return value == null ? null : L.fresh(value); }

    /** 노드의 자리. */
    public static double[] at(Node n) { return new double[] {(int) L.X.get(n), (int) L.Y.get(n), (int) L.Z.get(n)}; }

    /** 서버 몹의 길찾기 보기(종류에 맞는 클래스). 몹이 서버 몹이 아니면 UnsupportedNmsCall. */
    public static net.minecraft.world.entity.ai.navigation.PathNavigation create(Mob mob) {
        String kind = (String) mob.furnaceNavEdit("Mob#getNavigation", new NavEdit.Kind());
        return switch (kind) {
            case "ground" -> new Ground(mob, mob.level());
            case "wall_climber" -> new Climber(mob, mob.level());
            case "flying" -> new Flying(mob, mob.level());
            case "water" -> new Water(mob, mob.level());
            case "amphibious" -> new Amphibious(mob, mob.level());
            default -> throw new UnsupportedNmsCall("Mob#getNavigation", "navigation kind " + kind);
        };
    }

    /** 이 보기가 지금 서버 길찾기 종류와 맞는가(물에 들어간 익사체처럼 몹이 길찾기를 바꾼다). */
    public static boolean matches(Mob mob, net.minecraft.world.entity.ai.navigation.PathNavigation view) {
        String kind = (String) mob.furnaceNavEdit("Mob#getNavigation", new NavEdit.Kind());
        return switch (kind) {
            case "ground" -> view instanceof Ground;
            case "wall_climber" -> view instanceof Climber;
            case "flying" -> view instanceof Flying;
            case "water" -> view instanceof Water;
            case "amphibious" -> view instanceof Amphibious;
            default -> false;
        };
    }

    /** 익사체가 쥔 물 길찾기(바닐라 final {@code waterNavigation}). */
    public static net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation water(Mob mob) {
        return mob.furnacePaperValue("waterNavigation", () -> new Water(mob, mob.level(), "waterNavigation"));
    }

    /** 익사체가 쥔 땅 길찾기(바닐라 final {@code groundNavigation}). */
    public static net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground(Mob mob) {
        return mob.furnacePaperValue("groundNavigation", () -> new Ground(mob, mob.level(), "groundNavigation"));
    }

    /** 지금 길찾기가 익사체가 쥔 것이면 그 보기(필드와 같은 객체), 아니면 null. */
    public static net.minecraft.world.entity.ai.navigation.PathNavigation held(Mob mob) {
        String f = (String) mob.furnaceNavEdit("Mob#getNavigation", new NavEdit.Held());
        return f == null ? null : f.equals("waterNavigation") ? water(mob) : ground(mob);
    }

    /** {@code Mob.navigation} 대입: 지금 것과 같거나 그 몹이 쥔 길찾기만 받는다. 다른 객체는 서버 몹이 쓸 수 없어 UnsupportedNmsCall. */
    public static void use(Mob mob, net.minecraft.world.entity.ai.navigation.PathNavigation value) {
        if (value instanceof Linked v && v.furnaceMob() == mob && v.furnaceHeldAs() != null) {
            mob.furnaceNavEdit("Mob#navigation", new NavEdit.Select(v.furnaceHeldAs()));
            return;
        }
        if (value != mob.furnaceNavigationField()) throw new UnsupportedNmsCall("Mob#navigation", "the server mob cannot use a navigation object made by a plugin");
    }

    /** 보기 공통. 필드({@code isStuck} 등)는 명세 {@code => bound} 줄로 서버 길찾기의 같은 이름 필드에 닿는다(2026-12-16). */
    public interface Linked extends NmsBoundView {
        Mob furnaceMob();

        Paths furnacePaths();

        /** 지금 길찾기가 아니라 몹이 따로 쥔 길찾기를 보면 그 필드 이름(익사체의 물·땅). */
        default String furnaceHeldAs() { return null; }

        /** 상위(Paper 몸통) 생성자가 도는 동안은 몹이 아직 null — 그동안 필드 쓰기·읽기는 자기 필드로 간다. */
        @Override
        default boolean furnaceBound() { return furnaceMob() != null; }

        @Override
        default Object furnaceBoundField(String key) { return L.edit(this, key, new NavEdit.GetNamedField(key)); }

        @Override
        default void furnaceSetBoundField(String key, Object value) { L.edit(this, key, new NavEdit.SetNamedField(key, value)); }
    }

    /** 서버 길 객체(token) ↔ 바닐라 길 객체: 같은 서버 길은 같은 바닐라 길로 보인다. */
    public static final class Paths {
        private final Map<Object, Path> byToken = new WeakHashMap<>();
        private final Map<Path, Object> tokens = new WeakHashMap<>();
    }

    /** 보기들의 몸통. */
    static final class L {
        private L() {}

        private static final VarHandle X, Y, Z, WALKED, MALUS, CLOSED, TYPE, G, H, F;
        private static final Object[] TYPES;

        static {
            try {
                var lookup = MethodHandles.publicLookup();
                X = lookup.findVarHandle(Node.class, "x", int.class);
                Y = lookup.findVarHandle(Node.class, "y", int.class);
                Z = lookup.findVarHandle(Node.class, "z", int.class);
                WALKED = lookup.findVarHandle(Node.class, "walkedDistance", float.class);
                MALUS = lookup.findVarHandle(Node.class, "costMalus", float.class);
                CLOSED = lookup.findVarHandle(Node.class, "closed", boolean.class);
                Class<?> type = Class.forName("net.minecraft.world.level.pathfinder.PathType", true, Node.class.getClassLoader());
                TYPE = lookup.findVarHandle(Node.class, "type", type);
                G = lookup.findVarHandle(Node.class, "g", float.class);
                H = lookup.findVarHandle(Node.class, "h", float.class);
                F = lookup.findVarHandle(Node.class, "f", float.class);
                TYPES = type.getEnumConstants();
            } catch (ReflectiveOperationException e) {
                throw new ExceptionInInitializerError(e);
            }
        }

        static Object edit(Linked v, String what, NavEdit e) { return v.furnaceMob().furnaceNavEdit(what, v.furnaceHeldAs() == null ? e : new NavEdit.On(v.furnaceHeldAs(), e)); }

        static void run(Linked v, String what) { edit(v, "PathNavigation#" + what, new NavEdit.Run(what)); }

        static void number(Linked v, String what, double value) { edit(v, "PathNavigation#" + what, new NavEdit.SetNumber(what, value)); }

        static void flag(Linked v, String what, boolean value) { edit(v, "PathNavigation#" + what, new NavEdit.SetFlag(what, value)); }

        static boolean test(Linked v, String what) { return (Boolean) edit(v, "PathNavigation#" + what, new NavEdit.Test(what)); }

        /** 1.21.4: 문 설정은 {@code getNodeEvaluator()} 로만 읽는다. 껍데기의 평가기에 서버 길찾기의 값을 맞춰 준다. */
        static net.minecraft.world.level.pathfinder.NodeEvaluator evaluator(Linked v, net.minecraft.world.level.pathfinder.NodeEvaluator e) {
            e.setCanOpenDoors(test(v, "canOpenDoors"));
            e.setCanPassDoors(test(v, "canPassDoors"));
            e.setCanFloat(test(v, "canFloat"));
            return e;
        }

        static boolean testPos(Linked v, String what, BlockPos pos) {
            return (Boolean) edit(v, "PathNavigation#" + what, new NavEdit.TestPos(what, api(pos)));
        }

        static BlockPos targetPos(Linked v) {
            var p = (org.domi.furnace.api.world.BlockPos) edit(v, "PathNavigation#getTargetPos", new NavEdit.Get("getTargetPos"));
            return p == null ? null : new BlockPos(p.x(), p.y(), p.z());
        }

        static float maxDistanceToWaypoint(Linked v) { return (Float) edit(v, "PathNavigation#getMaxDistanceToWaypoint", new NavEdit.Get("getMaxDistanceToWaypoint")); }

        static Path createPath(Linked v, int form, List<BlockPos> targets, int range, int accuracy) {
            List<org.domi.furnace.api.world.BlockPos> out = new ArrayList<>(targets.size());
            for (BlockPos p : targets) out.add(api(p));
            return toNms(v, (ChunkInternals.PathValue) edit(v, "PathNavigation#createPath", new NavEdit.CreatePath(form, out, range, accuracy)));
        }

        static Path createPath(Linked v, net.minecraft.world.entity.Entity target, int accuracy) {
            return toNms(v, (ChunkInternals.PathValue) edit(v, "PathNavigation#createPath", new NavEdit.CreatePathToEntity(target.getUUID(), accuracy)));
        }

        static boolean moveTo(Linked v, double x, double y, double z, int accuracy, double speed) {
            return (Boolean) edit(v, "PathNavigation#moveTo", new NavEdit.MoveTo(x, y, z, accuracy, speed));
        }

        static boolean moveTo(Linked v, net.minecraft.world.entity.Entity target, double speed) {
            return (Boolean) edit(v, "PathNavigation#moveTo", new NavEdit.MoveToEntity(target.getUUID(), speed));
        }

        static boolean moveTo(Linked v, Path path, double speed) {
            return (Boolean) edit(v, "PathNavigation#moveTo", new NavEdit.MoveToPath(value(v, path), speed));
        }

        static Path getPath(Linked v) { return toNms(v, (ChunkInternals.PathValue) edit(v, "PathNavigation#getPath", new NavEdit.GetPath())); }

        private static org.domi.furnace.api.world.BlockPos api(BlockPos p) { return new org.domi.furnace.api.world.BlockPos(p.getX(), p.getY(), p.getZ()); }

        /** 서버 길 값 → 바닐라 길(같은 서버 길이면 같은 객체, 다음 노드 번호만 맞춘다). */
        static Path toNms(Linked v, ChunkInternals.PathValue value) {
            if (value == null) return null;
            Paths paths = v.furnacePaths();
            synchronized (paths) {
                Path known = value.token() == null ? null : paths.byToken.get(value.token());
                if (known != null && known.getNodeCount() == value.nodes().size()) {
                    known.setNextNodeIndex(value.nextNodeIndex());
                    return known;
                }
                Path path = fresh(value);
                if (value.token() != null) {
                    paths.byToken.put(value.token(), path);
                    paths.tokens.put(path, value.token());
                }
                return path;
            }
        }

        /** 노드 사본으로 만든 새 길. */
        static Path fresh(ChunkInternals.PathValue value) {
            List<Node> nodes = new ArrayList<>(value.nodes().size());
            for (ChunkInternals.PathNode n : value.nodes()) {
                Node node = new Node(n.x(), n.y(), n.z());
                WALKED.set(node, n.walkedDistance());
                MALUS.set(node, n.costMalus());
                CLOSED.set(node, n.closed());
                TYPE.set(node, TYPES[n.type()]);
                G.set(node, n.g());
                H.set(node, n.h());
                F.set(node, n.f());
                nodes.add(node);
            }
            var t = value.target();
            Path path = new Path(nodes, new BlockPos(t.x(), t.y(), t.z()), value.reached());
            path.setNextNodeIndex(value.nextNodeIndex());
            return path;
        }

        /** 바닐라 길 → 값(서버가 준 길이면 그 서버 길을 가리킨다). */
        static ChunkInternals.PathValue value(Linked v, Path path) {
            if (path == null) return null;
            Object token;
            Paths paths = v.furnacePaths();
            synchronized (paths) {
                token = paths.tokens.get(path);
            }
            List<ChunkInternals.PathNode> nodes = new ArrayList<>(path.getNodeCount());
            for (int i = 0; i < path.getNodeCount(); i++) {
                Node n = path.getNode(i);
                nodes.add(new ChunkInternals.PathNode((int) X.get(n), (int) Y.get(n), (int) Z.get(n), (float) WALKED.get(n), (float) MALUS.get(n), (boolean) CLOSED.get(n),
                        ((Enum<?>) TYPE.get(n)).ordinal(), (float) G.get(n), (float) H.get(n), (float) F.get(n)));
            }
            BlockPos t = path.getTarget();
            return new ChunkInternals.PathValue(token, nodes, api(t), path.canReach(), path.getNextNodeIndex());
        }
    }

    /** 서버 GroundPathNavigation 에 잇는 보기. */
    public static final class Ground extends net.minecraft.world.entity.ai.navigation.GroundPathNavigation implements Linked {
        private final Mob owner;
        private final Paths paths = new Paths();

        private final String heldAs;

        Ground(Mob mob, Level level) { this(mob, level, null); }

        Ground(Mob mob, Level level, String heldAs) {
            super(mob, level);
            this.owner = mob;
            this.heldAs = heldAs;
        }

        @Override
        public String furnaceHeldAs() { return heldAs; }

        @Override
        public Mob furnaceMob() { return owner; }

        @Override
        public Paths furnacePaths() { return paths; }

        @Override
        public void resetMaxVisitedNodesMultiplier() { L.run(this, "resetMaxVisitedNodesMultiplier"); }
        @Override
        public void setMaxVisitedNodesMultiplier(float m) { L.number(this, "setMaxVisitedNodesMultiplier", m); }
        @Override
        public BlockPos getTargetPos() { return L.targetPos(this); }
        @Override
        public void setSpeedModifier(double s) { L.number(this, "setSpeedModifier", s); }
        @Override
        public void recomputePath() { L.run(this, "recomputePath"); }
        @Override
        public Path createPath(java.util.stream.Stream<BlockPos> targets, int accuracy) { return L.createPath(this, 2, targets.toList(), -1, accuracy); }
        @Override
        public Path createPath(java.util.Set<BlockPos> targets, int accuracy) { return L.createPath(this, 2, java.util.List.copyOf(targets), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int range, int accuracy) { return L.createPath(this, 1, java.util.List.of(target), range, accuracy); }
        @Override
        public Path createPath(net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, entity, accuracy); }
        @Override
        public boolean moveTo(double x, double y, double z, double speed) { return L.moveTo(this, x, y, z, 1, speed); }
        @Override
        public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return L.moveTo(this, x, y, z, accuracy, speed); }
        @Override
        public boolean moveTo(net.minecraft.world.entity.Entity entity, double speed) { return L.moveTo(this, entity, speed); }
        @Override
        public boolean moveTo(Path path, double speed) { return L.moveTo(this, path, speed); }
        @Override
        public Path getPath() { return L.getPath(this); }
        @Override
        public void tick() { L.run(this, "tick"); }
        @Override
        public boolean isDone() { return L.test(this, "isDone"); }
        @Override
        public boolean isInProgress() { return L.test(this, "isInProgress"); }
        @Override
        public void stop() { L.run(this, "stop"); }
        @Override
        public boolean isStableDestination(BlockPos pos) { return L.testPos(this, "isStableDestination", pos); }
        @Override
        public void setCanFloat(boolean v) { L.flag(this, "setCanFloat", v); }
        @Override
        public boolean canFloat() { return L.test(this, "canFloat"); }

        @Override
        public net.minecraft.world.level.pathfinder.NodeEvaluator getNodeEvaluator() { return L.evaluator(this, super.getNodeEvaluator()); }
        @Override
        public boolean shouldRecomputePath(BlockPos pos) { return L.testPos(this, "shouldRecomputePath", pos); }
        @Override
        public float getMaxDistanceToWaypoint() { return L.maxDistanceToWaypoint(this); }
        @Override
        public boolean isStuck() { return L.test(this, "isStuck"); }
        @Override
        public void setCanOpenDoors(boolean v) { L.flag(this, "setCanOpenDoors", v); }
        @Override
        public void setAvoidSun(boolean v) { L.flag(this, "setAvoidSun", v); }
        @Override
        public void setCanWalkOverFences(boolean v) { L.flag(this, "setCanWalkOverFences", v); }
    }

    /** 서버 WallClimberNavigation 에 잇는 보기. */
    public static final class Climber extends net.minecraft.world.entity.ai.navigation.WallClimberNavigation implements Linked {
        private final Mob owner;
        private final Paths paths = new Paths();

        Climber(Mob mob, Level level) {
            super(mob, level);
            this.owner = mob;
        }

        @Override
        public Mob furnaceMob() { return owner; }

        @Override
        public Paths furnacePaths() { return paths; }

        @Override
        public void resetMaxVisitedNodesMultiplier() { L.run(this, "resetMaxVisitedNodesMultiplier"); }
        @Override
        public void setMaxVisitedNodesMultiplier(float m) { L.number(this, "setMaxVisitedNodesMultiplier", m); }
        @Override
        public BlockPos getTargetPos() { return L.targetPos(this); }
        @Override
        public void setSpeedModifier(double s) { L.number(this, "setSpeedModifier", s); }
        @Override
        public void recomputePath() { L.run(this, "recomputePath"); }
        @Override
        public Path createPath(java.util.stream.Stream<BlockPos> targets, int accuracy) { return L.createPath(this, 2, targets.toList(), -1, accuracy); }
        @Override
        public Path createPath(java.util.Set<BlockPos> targets, int accuracy) { return L.createPath(this, 2, java.util.List.copyOf(targets), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int range, int accuracy) { return L.createPath(this, 1, java.util.List.of(target), range, accuracy); }
        @Override
        public Path createPath(net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, entity, accuracy); }
        @Override
        public boolean moveTo(double x, double y, double z, double speed) { return L.moveTo(this, x, y, z, 1, speed); }
        @Override
        public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return L.moveTo(this, x, y, z, accuracy, speed); }
        @Override
        public boolean moveTo(net.minecraft.world.entity.Entity entity, double speed) { return L.moveTo(this, entity, speed); }
        @Override
        public boolean moveTo(Path path, double speed) { return L.moveTo(this, path, speed); }
        @Override
        public Path getPath() { return L.getPath(this); }
        @Override
        public void tick() { L.run(this, "tick"); }
        @Override
        public boolean isDone() { return L.test(this, "isDone"); }
        @Override
        public boolean isInProgress() { return L.test(this, "isInProgress"); }
        @Override
        public void stop() { L.run(this, "stop"); }
        @Override
        public boolean isStableDestination(BlockPos pos) { return L.testPos(this, "isStableDestination", pos); }
        @Override
        public void setCanFloat(boolean v) { L.flag(this, "setCanFloat", v); }
        @Override
        public boolean canFloat() { return L.test(this, "canFloat"); }

        @Override
        public net.minecraft.world.level.pathfinder.NodeEvaluator getNodeEvaluator() { return L.evaluator(this, super.getNodeEvaluator()); }
        @Override
        public boolean shouldRecomputePath(BlockPos pos) { return L.testPos(this, "shouldRecomputePath", pos); }
        @Override
        public float getMaxDistanceToWaypoint() { return L.maxDistanceToWaypoint(this); }
        @Override
        public boolean isStuck() { return L.test(this, "isStuck"); }
        @Override
        public void setCanOpenDoors(boolean v) { L.flag(this, "setCanOpenDoors", v); }
        @Override
        public void setAvoidSun(boolean v) { L.flag(this, "setAvoidSun", v); }
        @Override
        public void setCanWalkOverFences(boolean v) { L.flag(this, "setCanWalkOverFences", v); }
    }

    /** 서버 FlyingPathNavigation 에 잇는 보기. */
    public static final class Flying extends net.minecraft.world.entity.ai.navigation.FlyingPathNavigation implements Linked {
        private final Mob owner;
        private final Paths paths = new Paths();

        Flying(Mob mob, Level level) {
            super(mob, level);
            this.owner = mob;
        }

        @Override
        public Mob furnaceMob() { return owner; }

        @Override
        public Paths furnacePaths() { return paths; }

        @Override
        public void resetMaxVisitedNodesMultiplier() { L.run(this, "resetMaxVisitedNodesMultiplier"); }
        @Override
        public void setMaxVisitedNodesMultiplier(float m) { L.number(this, "setMaxVisitedNodesMultiplier", m); }
        @Override
        public BlockPos getTargetPos() { return L.targetPos(this); }
        @Override
        public void setSpeedModifier(double s) { L.number(this, "setSpeedModifier", s); }
        @Override
        public void recomputePath() { L.run(this, "recomputePath"); }
        @Override
        public Path createPath(java.util.stream.Stream<BlockPos> targets, int accuracy) { return L.createPath(this, 2, targets.toList(), -1, accuracy); }
        @Override
        public Path createPath(java.util.Set<BlockPos> targets, int accuracy) { return L.createPath(this, 2, java.util.List.copyOf(targets), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int range, int accuracy) { return L.createPath(this, 1, java.util.List.of(target), range, accuracy); }
        @Override
        public Path createPath(net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, entity, accuracy); }
        @Override
        public boolean moveTo(double x, double y, double z, double speed) { return L.moveTo(this, x, y, z, 1, speed); }
        @Override
        public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return L.moveTo(this, x, y, z, accuracy, speed); }
        @Override
        public boolean moveTo(net.minecraft.world.entity.Entity entity, double speed) { return L.moveTo(this, entity, speed); }
        @Override
        public boolean moveTo(Path path, double speed) { return L.moveTo(this, path, speed); }
        @Override
        public Path getPath() { return L.getPath(this); }
        @Override
        public void tick() { L.run(this, "tick"); }
        @Override
        public boolean isDone() { return L.test(this, "isDone"); }
        @Override
        public boolean isInProgress() { return L.test(this, "isInProgress"); }
        @Override
        public void stop() { L.run(this, "stop"); }
        @Override
        public boolean isStableDestination(BlockPos pos) { return L.testPos(this, "isStableDestination", pos); }
        @Override
        public void setCanFloat(boolean v) { L.flag(this, "setCanFloat", v); }
        @Override
        public boolean canFloat() { return L.test(this, "canFloat"); }

        @Override
        public net.minecraft.world.level.pathfinder.NodeEvaluator getNodeEvaluator() { return L.evaluator(this, super.getNodeEvaluator()); }
        @Override
        public boolean shouldRecomputePath(BlockPos pos) { return L.testPos(this, "shouldRecomputePath", pos); }
        @Override
        public float getMaxDistanceToWaypoint() { return L.maxDistanceToWaypoint(this); }
        @Override
        public boolean isStuck() { return L.test(this, "isStuck"); }
        @Override
        public void setCanOpenDoors(boolean v) { L.flag(this, "setCanOpenDoors", v); }
    }

    /** 서버 WaterBoundPathNavigation 에 잇는 보기. */
    public static final class Water extends net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation implements Linked {
        private final Mob owner;
        private final Paths paths = new Paths();

        private final String heldAs;

        Water(Mob mob, Level level) { this(mob, level, null); }

        Water(Mob mob, Level level, String heldAs) {
            super(mob, level);
            this.owner = mob;
            this.heldAs = heldAs;
        }

        @Override
        public String furnaceHeldAs() { return heldAs; }

        @Override
        public Mob furnaceMob() { return owner; }

        @Override
        public Paths furnacePaths() { return paths; }

        @Override
        public void resetMaxVisitedNodesMultiplier() { L.run(this, "resetMaxVisitedNodesMultiplier"); }
        @Override
        public void setMaxVisitedNodesMultiplier(float m) { L.number(this, "setMaxVisitedNodesMultiplier", m); }
        @Override
        public BlockPos getTargetPos() { return L.targetPos(this); }
        @Override
        public void setSpeedModifier(double s) { L.number(this, "setSpeedModifier", s); }
        @Override
        public void recomputePath() { L.run(this, "recomputePath"); }
        @Override
        public Path createPath(java.util.stream.Stream<BlockPos> targets, int accuracy) { return L.createPath(this, 2, targets.toList(), -1, accuracy); }
        @Override
        public Path createPath(java.util.Set<BlockPos> targets, int accuracy) { return L.createPath(this, 2, java.util.List.copyOf(targets), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int range, int accuracy) { return L.createPath(this, 1, java.util.List.of(target), range, accuracy); }
        @Override
        public Path createPath(net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, entity, accuracy); }
        @Override
        public boolean moveTo(double x, double y, double z, double speed) { return L.moveTo(this, x, y, z, 1, speed); }
        @Override
        public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return L.moveTo(this, x, y, z, accuracy, speed); }
        @Override
        public boolean moveTo(net.minecraft.world.entity.Entity entity, double speed) { return L.moveTo(this, entity, speed); }
        @Override
        public boolean moveTo(Path path, double speed) { return L.moveTo(this, path, speed); }
        @Override
        public Path getPath() { return L.getPath(this); }
        @Override
        public void tick() { L.run(this, "tick"); }
        @Override
        public boolean isDone() { return L.test(this, "isDone"); }
        @Override
        public boolean isInProgress() { return L.test(this, "isInProgress"); }
        @Override
        public void stop() { L.run(this, "stop"); }
        @Override
        public boolean isStableDestination(BlockPos pos) { return L.testPos(this, "isStableDestination", pos); }
        @Override
        public void setCanFloat(boolean v) { L.flag(this, "setCanFloat", v); }
        @Override
        public boolean canFloat() { return L.test(this, "canFloat"); }

        @Override
        public net.minecraft.world.level.pathfinder.NodeEvaluator getNodeEvaluator() { return L.evaluator(this, super.getNodeEvaluator()); }
        @Override
        public boolean shouldRecomputePath(BlockPos pos) { return L.testPos(this, "shouldRecomputePath", pos); }
        @Override
        public float getMaxDistanceToWaypoint() { return L.maxDistanceToWaypoint(this); }
        @Override
        public boolean isStuck() { return L.test(this, "isStuck"); }
    }

    /** 서버 AmphibiousPathNavigation 에 잇는 보기. */
    public static final class Amphibious extends net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation implements Linked {
        private final Mob owner;
        private final Paths paths = new Paths();

        Amphibious(Mob mob, Level level) {
            super(mob, level);
            this.owner = mob;
        }

        @Override
        public Mob furnaceMob() { return owner; }

        @Override
        public Paths furnacePaths() { return paths; }

        @Override
        public void resetMaxVisitedNodesMultiplier() { L.run(this, "resetMaxVisitedNodesMultiplier"); }
        @Override
        public void setMaxVisitedNodesMultiplier(float m) { L.number(this, "setMaxVisitedNodesMultiplier", m); }
        @Override
        public BlockPos getTargetPos() { return L.targetPos(this); }
        @Override
        public void setSpeedModifier(double s) { L.number(this, "setSpeedModifier", s); }
        @Override
        public void recomputePath() { L.run(this, "recomputePath"); }
        @Override
        public Path createPath(java.util.stream.Stream<BlockPos> targets, int accuracy) { return L.createPath(this, 2, targets.toList(), -1, accuracy); }
        @Override
        public Path createPath(java.util.Set<BlockPos> targets, int accuracy) { return L.createPath(this, 2, java.util.List.copyOf(targets), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, 0, java.util.List.of(target), -1, accuracy); }
        @Override
        public Path createPath(BlockPos target, int range, int accuracy) { return L.createPath(this, 1, java.util.List.of(target), range, accuracy); }
        @Override
        public Path createPath(net.minecraft.world.entity.Entity entity, int accuracy) { return L.createPath(this, entity, accuracy); }
        @Override
        public boolean moveTo(double x, double y, double z, double speed) { return L.moveTo(this, x, y, z, 1, speed); }
        @Override
        public boolean moveTo(double x, double y, double z, int accuracy, double speed) { return L.moveTo(this, x, y, z, accuracy, speed); }
        @Override
        public boolean moveTo(net.minecraft.world.entity.Entity entity, double speed) { return L.moveTo(this, entity, speed); }
        @Override
        public boolean moveTo(Path path, double speed) { return L.moveTo(this, path, speed); }
        @Override
        public Path getPath() { return L.getPath(this); }
        @Override
        public void tick() { L.run(this, "tick"); }
        @Override
        public boolean isDone() { return L.test(this, "isDone"); }
        @Override
        public boolean isInProgress() { return L.test(this, "isInProgress"); }
        @Override
        public void stop() { L.run(this, "stop"); }
        @Override
        public boolean isStableDestination(BlockPos pos) { return L.testPos(this, "isStableDestination", pos); }
        @Override
        public void setCanFloat(boolean v) { L.flag(this, "setCanFloat", v); }
        @Override
        public boolean canFloat() { return L.test(this, "canFloat"); }

        @Override
        public net.minecraft.world.level.pathfinder.NodeEvaluator getNodeEvaluator() { return L.evaluator(this, super.getNodeEvaluator()); }
        @Override
        public boolean shouldRecomputePath(BlockPos pos) { return L.testPos(this, "shouldRecomputePath", pos); }
        @Override
        public float getMaxDistanceToWaypoint() { return L.maxDistanceToWaypoint(this); }
        @Override
        public boolean isStuck() { return L.test(this, "isStuck"); }
    }
}
