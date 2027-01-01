package org.bukkit.craftbukkit.entity;

/** LLAMA 의 감싸개(Paper CraftLlama 이름·상위). */
public class CraftLlama extends org.bukkit.craftbukkit.entity.CraftChestedHorse implements org.bukkit.entity.Llama, com.destroystokyo.paper.entity.CraftRangedEntity {

    public CraftLlama(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftLlama(server, entity)}. */
    public CraftLlama(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.animal.horse.Llama entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public org.bukkit.entity.Llama.Color getColor() { return org.bukkit.entity.Llama.Color.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaColor, 0, "Llama#getColor")]; }

    @Override
    public void setColor(org.bukkit.entity.Llama.Color color) {
        if (color == null) throw new IllegalArgumentException("color");
        int v = color.ordinal();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setLlamaColor(v), "Llama#setColor");
    }

    @Override public int getStrength() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaStrength, 1, "Llama#getStrength"); }

    @Override
    public void setStrength(int strength) {
        if (!(1 <= strength && strength <= 5)) throw new IllegalArgumentException("strength must be [1,5]");
        if (strength == getStrength()) return;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setLlamaStrength(strength), "Llama#setStrength");
    }

    @Override public boolean inCaravan() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaInCaravan, false, "Llama#inCaravan"); }

    @Override public boolean hasCaravanTail() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaHasCaravanTail, false, "Llama#hasCaravanTail"); }

    @Override
    public void joinCaravan(org.bukkit.entity.Llama llama) {
        java.util.UUID id = llama.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setLlamaCaravanHead(id), "Llama#joinCaravan");
    }

    @Override public void leaveCaravan() { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setLlamaCaravanHead(null), "Llama#leaveCaravan"); }

    @Override
    public org.bukkit.entity.Llama getCaravanHead() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaCaravanHead, null, "Llama#getCaravanHead");
        return id == null ? null : (org.bukkit.entity.Llama) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public org.bukkit.entity.Llama getCaravanTail() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::llamaCaravanTail, null, "Llama#getCaravanTail");
        return id == null ? null : (org.bukkit.entity.Llama) org.bukkit.Bukkit.getEntity(id);
    }

    @Override
    public org.bukkit.inventory.LlamaInventory getInventory() { return org.domi.furnace.compat.paper.EntityInventories.llama(this, furnaceHandle()); }
}
