package org.bukkit.craftbukkit.entity;

/** MOOSHROOM 의 감싸개(Paper CraftMushroomCow 이름·상위). */
public class CraftMushroomCow extends org.bukkit.craftbukkit.entity.CraftCow implements org.bukkit.entity.MushroomCow {

    public CraftMushroomCow(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override
    public org.bukkit.entity.MushroomCow.Variant getVariant() {
        return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::mushroomCowBrown, false, "MushroomCow#getVariant")
                ? org.bukkit.entity.MushroomCow.Variant.BROWN : org.bukkit.entity.MushroomCow.Variant.RED;
    }

    @Override
    public void setVariant(org.bukkit.entity.MushroomCow.Variant variant) {
        com.google.common.base.Preconditions.checkArgument(variant != null, "Variant cannot be null");
        boolean brown = variant == org.bukkit.entity.MushroomCow.Variant.BROWN;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setMushroomCowBrown(brown), "MushroomCow#setVariant");
    }
}
