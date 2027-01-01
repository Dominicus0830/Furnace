package io.papermc.paper.entity;

/** Paper PaperLeashable: Craft 몹·보트가 목줄을 상태 손잡이로 넘기는 공통 몸통. */
public interface PaperLeashable extends Leashable {

    private org.domi.furnace.api.entity.Entity handle() { return ((org.bukkit.craftbukkit.entity.CraftEntity) this).furnaceHandle(); }

    @Override
    default boolean isLeashed() {
        return org.domi.furnace.compat.paper.EntityStates.read(handle(), org.domi.furnace.api.entity.LeashableState.class, org.domi.furnace.api.entity.LeashableState::leashHolder, null, "Leashable#isLeashed") != null;
    }

    @Override
    default org.bukkit.entity.Entity getLeashHolder() throws IllegalStateException {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(handle(), org.domi.furnace.api.entity.LeashableState.class, org.domi.furnace.api.entity.LeashableState::leashHolder, null, "Leashable#getLeashHolder");
        com.google.common.base.Preconditions.checkState(id != null, "Entity not leashed");
        return org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    default boolean setLeashHolder(org.bukkit.entity.Entity holder) {
        if (holder == null) return unleash();
        if (holder.isDead()) return false;
        java.util.UUID id = holder.getUniqueId();
        return org.domi.furnace.compat.paper.EntityStates.change(handle(), org.domi.furnace.api.entity.LeashableState.class, s -> s.leashTo(id), false, "Leashable#setLeashHolder");
    }

    private boolean unleash() {
        return org.domi.furnace.compat.paper.EntityStates.change(handle(), org.domi.furnace.api.entity.LeashableState.class, org.domi.furnace.api.entity.LeashableState::unleash, false, "Leashable#setLeashHolder");
    }
}
