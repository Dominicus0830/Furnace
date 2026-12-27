package io.papermc.paper.entity;

/** Paper 1.21.1 PaperSchoolableFish 와 같은 자리의 중간 계층(T-264). */
public class PaperSchoolableFish extends org.bukkit.craftbukkit.entity.CraftFish implements io.papermc.paper.entity.SchoolableFish {

    public PaperSchoolableFish(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code PaperSchoolableFish(server, entity)}: 같은 물고기를 가리키는 Bukkit 객체. */
    public PaperSchoolableFish(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.AbstractSchoolingFish entity) {
        this((org.domi.furnace.api.entity.Mob) ((org.bukkit.craftbukkit.entity.CraftEntity) entity.getBukkitEntity()).furnaceHandle());
    }

    private static final Class<org.domi.furnace.api.entity.MobState> S = org.domi.furnace.api.entity.MobState.class;

    /** Paper: null 이면 IllegalArgumentException. */
    @Override
    public void startFollowing(io.papermc.paper.entity.SchoolableFish leader) {
        com.google.common.base.Preconditions.checkArgument(leader != null, "leader cannot be null");
        var to = ((org.bukkit.craftbukkit.entity.CraftEntity) leader).furnaceHandle();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), S, s -> s.startFollowingFish(to), "SchoolableFish#startFollowing");
    }

    @Override
    public void stopFollowing() {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), S, org.domi.furnace.api.entity.MobState::stopFollowingFish, "SchoolableFish#stopFollowing");
    }

    @Override
    public int getSchoolSize() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), S, org.domi.furnace.api.entity.MobState::fishSchoolSize, 1, "SchoolableFish#getSchoolSize");
    }

    @Override
    public io.papermc.paper.entity.SchoolableFish getSchoolLeader() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), S, org.domi.furnace.api.entity.MobState::fishSchoolLeader, null, "SchoolableFish#getSchoolLeader");
        return id != null && org.bukkit.Bukkit.getEntity(id) instanceof io.papermc.paper.entity.SchoolableFish fish ? fish : null;
    }

    @Override
    public int getMaxSchoolSize() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), S, org.domi.furnace.api.entity.MobState::fishMaxSchoolSize, 8, "SchoolableFish#getMaxSchoolSize");
    }
}
