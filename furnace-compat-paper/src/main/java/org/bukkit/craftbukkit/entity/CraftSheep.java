package org.bukkit.craftbukkit.entity;

/** SHEEP 의 감싸개(Paper CraftSheep 이름·상위). */
public class CraftSheep extends org.bukkit.craftbukkit.entity.CraftAnimals implements org.bukkit.entity.Sheep, io.papermc.paper.entity.PaperShearable {

    public CraftSheep(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftSheep(server, entity)}. */
    public CraftSheep(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.sheep.Sheep entity) { super(server, entity); }

    @Override
    public boolean isSheared() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::shearSheared, false, "Shearable#isSheared"); }

    @Override
    public void setSheared(boolean flag) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setShearSheared(flag), "Shearable#setSheared"); }

    @Override
    public org.bukkit.DyeColor getColor() { return org.bukkit.DyeColor.getByWoolData((byte) (int) org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, org.domi.furnace.api.entity.MobState::sheepColor, 0, "Sheep#getColor")); }

    @Override
    public void setColor(org.bukkit.DyeColor color) {
        int id = color.getWoolData();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), org.domi.furnace.api.entity.MobState.class, s -> s.setSheepColor(id), "Sheep#setColor");
    }
}
