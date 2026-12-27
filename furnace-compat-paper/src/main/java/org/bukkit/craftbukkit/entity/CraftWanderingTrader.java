package org.bukkit.craftbukkit.entity;

/** WANDERING_TRADER 의 감싸개(Paper CraftWanderingTrader 이름·상위). */
public class CraftWanderingTrader extends org.bukkit.craftbukkit.entity.CraftAbstractVillager implements org.bukkit.entity.WanderingTrader {

    public CraftWanderingTrader(org.domi.furnace.api.entity.Mob handle) { super(handle); }

    /** Paper {@code CraftWanderingTrader(server, entity)}. */
    public CraftWanderingTrader(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.npc.WanderingTrader entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.MobState> M = org.domi.furnace.api.entity.MobState.class;

    @Override public int getDespawnDelay() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wanderingTraderDespawnDelay, 0, "WanderingTrader#getDespawnDelay"); }

    @Override public void setDespawnDelay(int despawnDelay) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWanderingTraderDespawnDelay(despawnDelay), "WanderingTrader#setDespawnDelay"); }

    @Override
    public org.bukkit.Location getWanderingTowards() {
        org.domi.furnace.api.world.BlockPos p = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wanderingTraderWanderTarget, null, "WanderingTrader#getWanderingTowards");
        return p == null ? null : new org.bukkit.Location(getWorld(), p.x(), p.y(), p.z());
    }

    @Override
    public void setWanderingTowards(org.bukkit.Location location) {
        org.domi.furnace.api.world.BlockPos p = location == null ? null : new org.domi.furnace.api.world.BlockPos(location.getBlockX(), location.getBlockY(), location.getBlockZ());
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWanderingTraderWanderTarget(p), "WanderingTrader#setWanderingTowards");
    }

    @Override public boolean canDrinkPotion() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wanderingTraderCanDrinkPotion, true, "WanderingTrader#canDrinkPotion"); }

    @Override public void setCanDrinkPotion(boolean drinkPotion) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWanderingTraderCanDrinkPotion(drinkPotion), "WanderingTrader#setCanDrinkPotion"); }

    @Override public boolean canDrinkMilk() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), M, org.domi.furnace.api.entity.MobState::wanderingTraderCanDrinkMilk, true, "WanderingTrader#canDrinkMilk"); }

    @Override public void setCanDrinkMilk(boolean drinkMilk) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), M, s -> s.setWanderingTraderCanDrinkMilk(drinkMilk), "WanderingTrader#setCanDrinkMilk"); }
}
