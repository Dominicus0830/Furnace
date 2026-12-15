package com.destroystokyo.paper.event.block;

import org.bukkit.Material;
import org.bukkit.block.data.BlockData;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.inventory.InventoryEvent;
import org.bukkit.inventory.AnvilInventory;
import org.bukkit.inventory.InventoryView;

/** 모루를 쓰다가 모루 블록이 손상될 때(Paper). Furnace 서버 AnvilDamagedEvent 에서 온다. */
public class AnvilDamagedEvent extends InventoryEvent implements Cancellable {

    private static final HandlerList HANDLER_LIST = new HandlerList();

    private DamageState damageState;
    private boolean cancelled;

    public AnvilDamagedEvent(InventoryView inventory, BlockData blockData) {
        super(inventory);
        this.damageState = DamageState.getState(blockData);
    }

    @Override
    public AnvilInventory getInventory() { return (AnvilInventory) super.getInventory(); }

    public DamageState getDamageState() { return this.damageState; }

    public void setDamageState(DamageState damageState) { this.damageState = damageState; }

    public boolean isBreaking() { return this.damageState == DamageState.BROKEN; }

    public void setBreaking(boolean breaking) {
        if (breaking) {
            this.damageState = DamageState.BROKEN;
        } else if (this.damageState == DamageState.BROKEN) {
            this.damageState = DamageState.DAMAGED;
        }
    }

    @Override
    public boolean isCancelled() { return this.cancelled; }

    @Override
    public void setCancelled(boolean cancel) { this.cancelled = cancel; }

    @Override
    public HandlerList getHandlers() { return HANDLER_LIST; }

    public static HandlerList getHandlerList() { return HANDLER_LIST; }

    /** 모루 블록의 손상 정도. */
    public enum DamageState {
        FULL(Material.ANVIL),
        CHIPPED(Material.CHIPPED_ANVIL),
        DAMAGED(Material.DAMAGED_ANVIL),
        BROKEN(Material.AIR);

        private final Material material;

        DamageState(Material material) { this.material = material; }

        public Material getMaterial() { return this.material; }

        public static DamageState getState(BlockData blockData) {
            return blockData == null ? BROKEN : getState(blockData.getMaterial());
        }

        public static DamageState getState(Material material) {
            if (material == null) return BROKEN;
            for (DamageState state : values()) {
                if (state.getMaterial() == material) return state;
            }
            throw new IllegalArgumentException("Material is not an anvil state");
        }
    }
}
