// Paper PaperPathfinder: 몹의 길찾기를 상태 손잡이(MobState 길찾기 멤버)로 넘긴다. 읽기·길 만들기는 몹을 든 region 스레드에서만.
package com.destroystokyo.paper.entity;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Mob;
import org.domi.furnace.api.entity.MobPath;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.EntityStates;

public class PaperPathfinder implements Pathfinder {

    private static final Class<MobState> M = MobState.class;

    private org.bukkit.craftbukkit.entity.CraftMob entity;

    public PaperPathfinder(org.bukkit.craftbukkit.entity.CraftMob entity) { this.entity = entity; }

    /** Paper {@code PaperPathfinder(Mob)}: 플러그인이 NMS 몹으로 직접 만든다. */
    public PaperPathfinder(net.minecraft.world.entity.Mob entity) { this.entity = (org.bukkit.craftbukkit.entity.CraftMob) entity.furnaceCraft(); }

    /** Paper {@code setHandle}: 다른 몹의 길찾기를 보게 한다. */
    public void setHandle(net.minecraft.world.entity.Mob entity) { this.entity = (org.bukkit.craftbukkit.entity.CraftMob) entity.furnaceCraft(); }

    private org.domi.furnace.api.entity.Entity handle() { return entity.furnaceHandle(); }

    private <T> T read(java.util.function.Function<MobState, T> op, T gone, String what) { return EntityStates.read(handle(), M, op, gone, what); }

    @Override
    public Mob getEntity() { return entity; }

    @Override
    public void stopPathfinding() { EntityStates.write(handle(), M, MobState::stopPathfinding, "Pathfinder#stopPathfinding"); }

    @Override
    public boolean hasPath() { return read(MobState::currentPath, null, "Pathfinder#hasPath") != null; }

    @Override
    public PathResult getCurrentPath() { return result(read(MobState::currentPath, null, "Pathfinder#getCurrentPath")); }

    @Override
    public PathResult findPath(Location loc) {
        if (loc == null) throw new IllegalArgumentException("Location can not be null");
        double x = loc.getX(), y = loc.getY(), z = loc.getZ();
        return result(read(s -> s.findPath(x, y, z), null, "Pathfinder#findPath"));
    }

    @Override
    public PathResult findPath(LivingEntity target) {
        if (target == null) throw new IllegalArgumentException("Target can not be null");
        java.util.UUID id = target.getUniqueId();
        return result(read(s -> s.findPathTo(id), null, "Pathfinder#findPath"));
    }

    @Override
    public boolean moveTo(PathResult path, double speed) {
        if (path == null) throw new IllegalArgumentException("PathResult can not be null");
        MobPath p = ((PaperPathResult) path).path;
        return EntityStates.change(handle(), M, s -> s.followPath(p, speed), false, "Pathfinder#moveTo");
    }

    private boolean option(int o) { return read(s -> s.pathOption(o), false, "Pathfinder#option"); }

    private void option(int o, boolean v) { EntityStates.write(handle(), M, s -> s.setPathOption(o, v), "Pathfinder#setOption"); }

    @Override public boolean canOpenDoors() { return option(0); }
    @Override public void setCanOpenDoors(boolean canOpenDoors) { option(0, canOpenDoors); }
    @Override public boolean canPassDoors() { return option(1); }
    @Override public void setCanPassDoors(boolean canPassDoors) { option(1, canPassDoors); }
    @Override public boolean canFloat() { return option(2); }
    @Override public void setCanFloat(boolean canFloat) { option(2, canFloat); }

    private PathResult result(MobPath p) { return p == null ? null : new PaperPathResult(p); }

    /** Paper toLoc: 칸 좌표 그대로(가운데로 옮기지 않는다), 몹의 월드. */
    private Location loc(BlockPos p) { return new Location(entity.getWorld(), p.x(), p.y(), p.z()); }

    /** Paper PaperPathResult: 서버 길을 그대로 본다. */
    public class PaperPathResult implements PathResult {

        private final MobPath path;

        PaperPathResult(MobPath path) { this.path = path; }

        @Override
        public Location getFinalPoint() {
            BlockPos end = path.endNode();
            return end != null ? loc(end) : null;
        }

        @Override
        public boolean canReachFinalPoint() { return path.canReach(); }

        @Override
        public List<Location> getPoints() {
            List<Location> out = new ArrayList<>();
            for (BlockPos p : path.nodes()) out.add(loc(p));
            return out;
        }

        @Override
        public int getNextPointIndex() { return path.nextIndex(); }

        @Override
        public Location getNextPoint() {
            List<BlockPos> nodes = path.nodes();
            int i = path.nextIndex();
            return i < nodes.size() ? loc(nodes.get(i)) : null;
        }
    }
}
