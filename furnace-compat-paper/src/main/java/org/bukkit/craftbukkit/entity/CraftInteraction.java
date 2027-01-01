package org.bukkit.craftbukkit.entity;

import com.google.common.base.Preconditions;
import org.domi.furnace.api.entity.DisplayState;
import org.domi.furnace.compat.paper.EntityStates;

/** INTERACTION 의 감싸개(Paper CraftInteraction). */
public class CraftInteraction extends org.bukkit.craftbukkit.entity.CraftEntity implements org.bukkit.entity.Interaction {

    private static final Class<DisplayState> S = DisplayState.class;

    public CraftInteraction(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftInteraction(server, entity)}. */
    public CraftInteraction(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.Interaction entity) { super(server, entity); }

    @Override
    public String toString() { return "CraftInteraction"; }

    @Override public float getInteractionWidth() { return EntityStates.read(furnaceHandle(), S, DisplayState::interactionWidth, 1.0F, "Interaction#getInteractionWidth"); }

    @Override public void setInteractionWidth(float width) { EntityStates.write(furnaceHandle(), S, s -> s.setInteractionWidth(width), "Interaction#setInteractionWidth"); }

    @Override public float getInteractionHeight() { return EntityStates.read(furnaceHandle(), S, DisplayState::interactionHeight, 1.0F, "Interaction#getInteractionHeight"); }

    @Override public void setInteractionHeight(float height) { EntityStates.write(furnaceHandle(), S, s -> s.setInteractionHeight(height), "Interaction#setInteractionHeight"); }

    @Override public boolean isResponsive() { return EntityStates.read(furnaceHandle(), S, DisplayState::interactionResponsive, false, "Interaction#isResponsive"); }

    @Override public void setResponsive(boolean response) { EntityStates.write(furnaceHandle(), S, s -> s.setInteractionResponsive(response), "Interaction#setResponsive"); }

    private static class CraftPreviousInteraction implements org.bukkit.entity.Interaction.PreviousInteraction {
        private final java.util.UUID uuid;
        private final long timestamp;

        public CraftPreviousInteraction(java.util.UUID uuid, long timestamp) { this.uuid = uuid; this.timestamp = timestamp; }

        @Override public org.bukkit.OfflinePlayer getPlayer() { return org.bukkit.Bukkit.getOfflinePlayer(uuid); }

        @Override public long getTimestamp() { return timestamp; }
    }

    @Override
    public org.bukkit.entity.Interaction.PreviousInteraction getLastAttack() {
        java.util.UUID p = EntityStates.read(furnaceHandle(), S, DisplayState::interactionLastAttackPlayer, null, "Interaction#getLastAttack");
        if (p == null) return null;
        return new CraftPreviousInteraction(p, EntityStates.read(furnaceHandle(), S, DisplayState::interactionLastAttackTime, 0L, "Interaction#getLastAttack"));
    }

    @Override
    public org.bukkit.entity.Interaction.PreviousInteraction getLastInteraction() {
        java.util.UUID p = EntityStates.read(furnaceHandle(), S, DisplayState::interactionLastInteractionPlayer, null, "Interaction#getLastInteraction");
        if (p == null) return null;
        return new CraftPreviousInteraction(p, EntityStates.read(furnaceHandle(), S, DisplayState::interactionLastInteractionTime, 0L, "Interaction#getLastInteraction"));
    }
}
