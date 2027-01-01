package org.bukkit.craftbukkit.entity;

/** PIGLIN 의 감싸개(Paper CraftPiglin 이름·상위). */
public class CraftPiglin extends org.bukkit.craftbukkit.entity.CraftPiglinAbstract implements org.bukkit.entity.Piglin, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftPiglin(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftPiglin(server, entity)}. */
    public CraftPiglin(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.monster.piglin.Piglin entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public org.bukkit.inventory.Inventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.of(this, furnaceHandle()); }

    @Override public boolean isAbleToHunt() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::piglinAbleToHunt, true, "Piglin#isAbleToHunt"); }

    @Override public void setIsAbleToHunt(boolean flag) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setPiglinAbleToHunt(flag), "Piglin#setIsAbleToHunt"); }

    private static String key(org.bukkit.Material material) {
        com.google.common.base.Preconditions.checkArgument(material != null, "material cannot be null");
        return material.getKey().toString();
    }

    @Override public boolean addBarterMaterial(org.bukkit.Material material) { String k = key(material); return org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), M, s -> s.piglinAddBarterItem(k), false, "Piglin#addBarterMaterial"); }

    @Override public boolean removeBarterMaterial(org.bukkit.Material material) { String k = key(material); return org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), M, s -> s.piglinRemoveBarterItem(k), false, "Piglin#removeBarterMaterial"); }

    @Override public boolean addMaterialOfInterest(org.bukkit.Material material) { String k = key(material); return org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), M, s -> s.piglinAddInterestItem(k), false, "Piglin#addMaterialOfInterest"); }

    @Override public boolean removeMaterialOfInterest(org.bukkit.Material material) { String k = key(material); return org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), M, s -> s.piglinRemoveInterestItem(k), false, "Piglin#removeMaterialOfInterest"); }

    private static java.util.Set<org.bukkit.Material> materials(java.util.Set<String> keys) {
        java.util.Set<org.bukkit.Material> out = new java.util.HashSet<>();
        for (String k : keys) { org.bukkit.Material m = org.domi.furnace.compat.paper.CompatItems.material(k); if (m != null) out.add(m); }
        return java.util.Collections.unmodifiableSet(out);
    }

    @Override public java.util.Set<org.bukkit.Material> getInterestList() { return materials(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::piglinInterestItems, java.util.Set.<String>of(), "Piglin#getInterestList")); }

    @Override public java.util.Set<org.bukkit.Material> getBarterList() { return materials(org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::piglinBarterItems, java.util.Set.<String>of(), "Piglin#getBarterList")); }

    @Override public void setChargingCrossbow(boolean chargingCrossbow) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setPiglinChargingCrossbow(chargingCrossbow), "Piglin#setChargingCrossbow"); }

    @Override public boolean isChargingCrossbow() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::piglinChargingCrossbow, false, "Piglin#isChargingCrossbow"); }

    @Override public void setDancing(boolean dancing) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.piglinDance(dancing), "Piglin#setDancing"); }

    @Override public void setDancing(long ticks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.piglinDanceFor(ticks), "Piglin#setDancing"); }

    @Override public boolean isDancing() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::piglinDancing, false, "Piglin#isDancing"); }
}
