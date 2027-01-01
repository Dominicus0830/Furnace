package org.bukkit.craftbukkit.entity;

/** LIGHTNING_BOLT 의 감싸개(Paper CraftLightningStrike 이름·상위). */
public class CraftLightningStrike extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.LightningStrike {

    public CraftLightningStrike(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftLightningStrike(server, entity)}. */
    public CraftLightningStrike(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.LightningBolt entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.LightningState> L = org.domi.furnace.api.entity.LightningState.class;

    private final org.bukkit.entity.LightningStrike.Spigot spigot = new org.bukkit.entity.LightningStrike.Spigot() {
        @Override
        public boolean isSilent() { return CraftLightningStrike.this.isSilent(); }
    };

    @Override public boolean isEffect() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LightningState::effect, false, "LightningStrike#isEffect"); }

    @Override public int getFlashes() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LightningState::flashes, 0, "LightningStrike#getFlashes"); }

    @Override public void setFlashes(int flashes) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), L, s -> s.setFlashes(flashes), "LightningStrike#setFlashes"); }

    @Override public int getFlashCount() { return getFlashes(); }

    @Override
    public void setFlashCount(int flashes) {
        if (flashes < 0) throw new IllegalArgumentException("Flashes has to be a positive number!");
        setFlashes(flashes);
    }

    @Override public int getLifeTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LightningState::life, 0, "LightningStrike#getLifeTicks"); }

    @Override public void setLifeTicks(int lifeTicks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), L, s -> s.setLife(lifeTicks), "LightningStrike#setLifeTicks"); }

    @Override
    public org.bukkit.entity.Player getCausingPlayer() {
        java.util.UUID id = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), L, org.domi.furnace.api.entity.LightningState::causingPlayer, null, "LightningStrike#getCausingPlayer");
        return id == null ? null : org.bukkit.Bukkit.getPlayer(id);
    }

    @Override public org.bukkit.entity.Entity getCausingEntity() { return getCausingPlayer(); }

    @Override
    public void setCausingPlayer(org.bukkit.entity.Player player) {
        java.util.UUID id = player == null ? null : player.getUniqueId();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), L, s -> s.setCausingPlayer(id), "LightningStrike#setCausingPlayer");
    }

    @Override public org.bukkit.entity.LightningStrike.Spigot spigot() { return spigot; }
}
