package org.bukkit.craftbukkit.entity;

/** HORSE 의 감싸개(Paper CraftHorse 이름·상위). */
public class CraftHorse extends org.bukkit.craftbukkit.entity.CraftAbstractHorse implements org.bukkit.entity.Horse {

    public CraftHorse(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftHorse(server, entity)}. */
    public CraftHorse(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.Horse entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public org.bukkit.entity.Horse.Color getColor() { return org.bukkit.entity.Horse.Color.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseColor, 0, "Horse#getColor")]; }

    @Override
    public void setColor(org.bukkit.entity.Horse.Color color) {
        if (color == null) throw new IllegalArgumentException("Color cannot be null");
        int v = color.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseColor(v), "Horse#setColor");
    }

    @Override public org.bukkit.entity.Horse.Style getStyle() { return org.bukkit.entity.Horse.Style.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::horseStyle, 0, "Horse#getStyle")]; }

    @Override
    public void setStyle(org.bukkit.entity.Horse.Style style) {
        if (style == null) throw new IllegalArgumentException("Style cannot be null");
        int v = style.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setHorseStyle(v), "Horse#setStyle");
    }

    @Override public boolean isCarryingChest() { return false; }

    @Override public void setCarryingChest(boolean carryingChest) { throw new UnsupportedOperationException("Not supported."); }

    @Override
    public org.bukkit.inventory.HorseInventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.horse(this, furnaceHandle()); }
}
