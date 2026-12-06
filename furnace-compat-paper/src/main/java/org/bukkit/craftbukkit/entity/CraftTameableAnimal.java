package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftTameableAnimal 와 같은 자리의 중간 계층(T-264). 주인·길들임 몸통은 Paper 그대로. */
public class CraftTameableAnimal extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Tameable, org.bukkit.entity.Creature {

    public CraftTameableAnimal(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    @Override
    public boolean isTamed() { return org.domi.furnace.compat.paper.EntityReads.tamed(furnaceHandle()); }

    @Override
    public void setTamed(boolean tame) { org.domi.furnace.compat.paper.TameableOps.setTamed(furnaceHandle(), tame, true); }

    @Override
    public java.util.UUID getOwnerUniqueId() { return org.domi.furnace.compat.paper.TameableOps.owner(furnaceHandle()); }

    @Override
    public org.bukkit.entity.AnimalTamer getOwner() { return org.domi.furnace.compat.paper.TameableOps.tamer(getOwnerUniqueId(), true); }

    /** Paper: 주인이 있으면 길들이고 공격 대상을 이벤트 없이 지운 뒤 주인 UUID, 없으면 길들임을 풀고 주인을 지운다. */
    @Override
    public void setOwner(org.bukkit.entity.AnimalTamer tamer) {
        if (tamer != null) {
            setTamed(true);
            setTarget(null);
            org.domi.furnace.compat.paper.TameableOps.setOwnerUuid(furnaceHandle(), tamer.getUniqueId());
        } else {
            setTamed(false);
            org.domi.furnace.compat.paper.TameableOps.setOwnerUuid(furnaceHandle(), null);
        }
    }
}
