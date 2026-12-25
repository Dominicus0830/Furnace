package net.minecraft.world.entity.boss.enderdragon;

/**
 * 엔더 드래곤 shim 조각(2026-12-19). {@code getPhaseManager} 는 서버 드래곤의 단계 관리자에 묶인 보기를 한 번 만들어 돌려준다(바닐라처럼 같은 객체).
 * 월드 밖 드래곤은 서버 단계가 없어 보기의 호출이 UnsupportedNmsCall 이다.
 */
class EnderDragon {

    private volatile net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager furnacePhaseManager;

    public net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager getPhaseManager() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "EnderDragon#getPhaseManager");
        var m = furnacePhaseManager;
        if (m == null) {
            synchronized (this) {
                m = furnacePhaseManager;
                if (m == null) furnacePhaseManager = m = net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhaseManager.furnaceLinked(this);
            }
        }
        return m;
    }

    private volatile net.minecraft.world.entity.boss.EnderDragonPart[] furnaceSubEntities;

    /**
     * 바닐라 subEntities(같은 배열 객체): 서버 부위 여덟에 묶인 부위 객체(Bukkit getParts 의 부위마다 getHandle). 부위가 아직 없는(월드 밖) 드래곤은 UnsupportedNmsCall.
     */
    public net.minecraft.world.entity.boss.EnderDragonPart[] getSubEntities() {
        org.domi.furnace.compat.nms.NmsEntityOwner.read(this, "EnderDragon#getSubEntities");
        var s = furnaceSubEntities;
        if (s != null) return s;
        synchronized (this) {
            s = furnaceSubEntities;
            if (s != null) return s;
            var parts = ((org.bukkit.entity.EnderDragon) getBukkitEntity()).getParts();
            if (parts.size() != 8) {
                throw new org.domi.furnace.compat.nms.UnsupportedNmsCall("EnderDragon#getSubEntities", "the dragon has no server parts (not in a world)");
            }
            s = new net.minecraft.world.entity.boss.EnderDragonPart[8];
            int i = 0;
            for (var p : parts) s[i++] = (net.minecraft.world.entity.boss.EnderDragonPart) ((org.bukkit.craftbukkit.entity.CraftEntity) p).getHandle();
            furnaceSubEntities = s;
            return s;
        }
    }

    // ------------------------------------------------------------------ 길 노드·벽(2026-12-22): 노드 24개와 그 순간의 A* 상태는 서버 드래곤이 든다

    public int findClosestNode() {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "EnderDragon#findClosestNode");
        return (Integer) furnaceDragonPhaseEdit("EnderDragon#findClosestNode", "closestNode", 0);
    }

    public int findClosestNode(double x, double y, double z) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "EnderDragon#findClosestNode");
        return (Integer) furnaceDragonPhaseEdit("EnderDragon#findClosestNode", "closestNode", 0, null, new double[] {x, y, z});
    }

    public net.minecraft.world.level.pathfinder.Path findPath(int from, int to, net.minecraft.world.level.pathfinder.Node pathNode) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "EnderDragon#findPath");
        double[] last = pathNode == null ? null : org.domi.furnace.compat.nms.NmsLinkedNavigation.at(pathNode);
        double[] end = last == null ? new double[] {to} : new double[] {to, last[0], last[1], last[2]};
        return org.domi.furnace.compat.nms.NmsLinkedNavigation.path(
                (org.domi.furnace.api.internal.ChunkInternals.PathValue) furnaceDragonPhaseEdit("EnderDragon#findPath", "findPath", from, null, end));
    }

    private boolean checkWalls(net.minecraft.server.level.ServerLevel level, net.minecraft.world.phys.AABB box) {
        org.domi.furnace.compat.nms.NmsEntityOwner.write(this, "EnderDragon#checkWalls");
        return (Boolean) furnaceDragonPhaseEdit("EnderDragon#checkWalls", "checkWalls", 0, null, new double[] {box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ});
    }
}
