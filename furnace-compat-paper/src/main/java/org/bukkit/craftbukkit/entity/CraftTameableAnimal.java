package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftTameableAnimal 와 같은 자리의 중간 계층(T-264). 주인·길들임 몸통은 Paper 그대로. */
public class CraftTameableAnimal extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Tameable, org.bukkit.entity.Creature {

    public CraftTameableAnimal(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftTameableAnimal(server, entity)}. */
    public CraftTameableAnimal(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.TamableAnimal entity) { super(server, entity); }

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

    /** Paper CraftTameableAnimal: 앉은 자세(Sittable 을 구현한 하위 클래스가 쓴다). */
    public boolean isSitting() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sitting, false, "Tameable#isSitting"); }

    /** 자세(이벤트) 뒤 명령 — Paper 와 같은 차례. */
    public void setSitting(boolean sitting) {
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSitting(sitting), "Tameable#setSitting");
    }
}
