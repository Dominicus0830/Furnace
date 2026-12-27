package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.MobState;
import org.domi.furnace.compat.paper.EntityStates;

public class CraftCat extends org.bukkit.craftbukkit.entity.CraftTameableAnimal implements org.bukkit.entity.Cat {

    private static final Class<MobState> M = MobState.class;

    public CraftCat(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftCat(server, entity)}. */
    public CraftCat(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.Cat entity) { super(server, entity); }

    @Override
    public Type getCatType() {
        String key = EntityStates.read(furnaceHandle(), M, MobState::catVariant, "minecraft:tabby", "Cat#getCatType");
        return Type.valueOf(key.substring(key.indexOf(':') + 1).toUpperCase(java.util.Locale.ROOT));
    }

    @Override
    public void setCatType(Type type) {
        Preconditions.checkArgument(type != null, "Cannot have null Type");
        String key = type.getKey().toString();
        EntityStates.write(furnaceHandle(), M, s -> s.setCatVariant(key), "Cat#setCatType");
    }

    @Override
    public org.bukkit.DyeColor getCollarColor() {
        return org.bukkit.DyeColor.getByWoolData((byte) (int) EntityStates.read(furnaceHandle(), M, MobState::collarColor, 14, "Cat#getCollarColor"));
    }

    @Override
    public void setCollarColor(org.bukkit.DyeColor color) {
        int id = color.getWoolData();
        EntityStates.write(furnaceHandle(), M, s -> s.setCollarColor(id), "Cat#setCollarColor");
    }

    @Override
    public void setLyingDown(boolean lyingDown) { EntityStates.write(furnaceHandle(), M, s -> s.setCatLying(lyingDown), "Cat#setLyingDown"); }

    @Override
    public boolean isLyingDown() { return EntityStates.read(furnaceHandle(), M, MobState::catLying, false, "Cat#isLyingDown"); }

    @Override
    public void setHeadUp(boolean headUp) { EntityStates.write(furnaceHandle(), M, s -> s.setCatHeadUp(headUp), "Cat#setHeadUp"); }

    @Override
    public boolean isHeadUp() { return EntityStates.read(furnaceHandle(), M, MobState::catHeadUp, false, "Cat#isHeadUp"); }

}
