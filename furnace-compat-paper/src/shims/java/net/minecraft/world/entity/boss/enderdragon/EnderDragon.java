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
}
