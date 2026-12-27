package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftAbstractHorse 와 같은 자리의 중간 계층(T-264). 주인·길들임 몸통은 Paper 그대로. */
public abstract class CraftAbstractHorse extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.AbstractHorse {

    protected CraftAbstractHorse(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftAbstractHorse(server, entity)}. */
    public CraftAbstractHorse(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.AbstractHorse entity) { super(server, entity); }

    @Override
    public boolean isTamed() { return org.domi.furnace.compat.paper.EntityReads.tamed(furnaceHandle()); }

    @Override
    public void setTamed(boolean tame) { org.domi.furnace.compat.paper.TameableOps.setTamed(furnaceHandle(), tame, false); }

    @Override
    public java.util.UUID getOwnerUniqueId() { return org.domi.furnace.compat.paper.TameableOps.owner(furnaceHandle()); }

    @Override
    public org.bukkit.entity.AnimalTamer getOwner() { return org.domi.furnace.compat.paper.TameableOps.tamer(getOwnerUniqueId(), false); }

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

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    private int horseMax() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseMaxTemper, 100, "AbstractHorse#getMaxDomestication"); }

    @Override public int getDomestication() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseTemper, 0, "AbstractHorse#getDomestication"); }

    @Override
    public void setDomestication(int level) {
        if (!(0 <= level && level <= getMaxDomestication())) throw new IllegalArgumentException(String.format("Domestication level (%s) need to be between %s and %s (max domestication)", level, 0, getMaxDomestication()));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseTemper(level), "AbstractHorse#setDomestication");
    }

    @Override public int getMaxDomestication() { return horseMax(); }

    @Override
    public void setMaxDomestication(int level) {
        if (level <= 0) throw new IllegalArgumentException(String.format("Max domestication (%s) cannot be zero or less", level));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseMaxTemper(level), "AbstractHorse#setMaxDomestication");
    }

    @Override public double getJumpStrength() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseJumpStrength, 0.7, "AbstractHorse#getJumpStrength"); }

    @Override
    public void setJumpStrength(double strength) {
        if (!(strength >= 0)) throw new IllegalArgumentException(String.format("Jump strength (%s) cannot be less than zero", strength));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseJumpStrength(strength), "AbstractHorse#setJumpStrength");
    }

    @Override public boolean isEatingGrass() { return isHorseEating(); }

    @Override public void setEatingGrass(boolean eatingGrass) { setHorseEating(eatingGrass); }

    @Override public boolean isEatingHaystack() { return isHorseEating(); }

    @Override public void setEatingHaystack(boolean eatingHaystack) { setHorseEating(eatingHaystack); }

    private boolean isHorseEating() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseEating, false, "AbstractHorse#isEatingGrass"); }

    private void setHorseEating(boolean v) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseEating(v), "AbstractHorse#setEatingGrass"); }

    /** Paper: isEating 은 입을 벌렸는가(isMouthOpen), setEating 은 입 벌림(setMouthOpen). */
    @Override public boolean isEating() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseMouthOpen, false, "AbstractHorse#isEating"); }

    @Override public void setEating(boolean eating) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseMouthOpen(eating), "AbstractHorse#setEating"); }

    @Override public boolean isRearing() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseRearing, false, "AbstractHorse#isRearing"); }

    @Override public void setRearing(boolean rearing) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseRearing(rearing), "AbstractHorse#setRearing"); }

    @Override
    public org.bukkit.entity.Horse.Variant getVariant() {
        return switch (furnaceHandle().type()) {
            case "minecraft:horse" -> org.bukkit.entity.Horse.Variant.HORSE;
            case "minecraft:donkey" -> org.bukkit.entity.Horse.Variant.DONKEY;
            case "minecraft:mule" -> org.bukkit.entity.Horse.Variant.MULE;
            case "minecraft:zombie_horse" -> org.bukkit.entity.Horse.Variant.UNDEAD_HORSE;
            case "minecraft:skeleton_horse" -> org.bukkit.entity.Horse.Variant.SKELETON_HORSE;
            case "minecraft:llama", "minecraft:trader_llama" -> org.bukkit.entity.Horse.Variant.LLAMA;
            default -> org.bukkit.entity.Horse.Variant.CAMEL;
        };
    }

    @Override public void setVariant(org.bukkit.entity.Horse.Variant variant) { throw new UnsupportedOperationException("Not supported."); }

    @Override
    public org.bukkit.inventory.AbstractHorseInventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.abstractHorse(this, furnaceHandle()); }
}
