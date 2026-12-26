// 생성됨: tools/compat/gen-bukkit-entity-classes.py — 손으로 고치려면 이 줄을 지운다.
package io.papermc.paper.entity;

/** Paper 1.21.1 PaperSchoolableFish 와 같은 자리의 중간 계층(T-264). */
public class PaperSchoolableFish extends org.bukkit.craftbukkit.entity.CraftFish implements io.papermc.paper.entity.SchoolableFish {

    public PaperSchoolableFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public void startFollowing(io.papermc.paper.entity.SchoolableFish leader) {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("SchoolableFish#startFollowing", "fish schools are not reachable from plugins yet");
    }

    @Override
    public void stopFollowing() {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("SchoolableFish#stopFollowing", "fish schools are not reachable from plugins yet");
    }

    @Override
    public int getSchoolSize() {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("SchoolableFish#getSchoolSize", "fish schools are not reachable from plugins yet");
    }

    @Override
    public io.papermc.paper.entity.SchoolableFish getSchoolLeader() {
        throw new org.domi.furnace.compat.paper.UnsupportedFeature("SchoolableFish#getSchoolLeader", "fish schools are not reachable from plugins yet");
    }

    /** 바닐라 AbstractSchoolingFish#getMaxSchoolSize: 연어 5, 나머지 8. */
    @Override
    public int getMaxSchoolSize() { return this instanceof org.bukkit.entity.Salmon ? 5 : 8; }
}
