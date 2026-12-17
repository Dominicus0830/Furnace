package org.bukkit.entity;

/** Paper 1.21.1 Interaction. */
public interface Interaction extends Entity {

    float getInteractionWidth();

    void setInteractionWidth(float width);

    float getInteractionHeight();

    void setInteractionHeight(float height);

    boolean isResponsive();

    void setResponsive(boolean response);

    /** Gets the last attack on this interaction, or null. */
    @org.jetbrains.annotations.Nullable
    PreviousInteraction getLastAttack();

    /** Gets the last interaction (use) on this interaction, or null. */
    @org.jetbrains.annotations.Nullable
    PreviousInteraction getLastInteraction();

    /** A previous interaction: who and when. */
    interface PreviousInteraction {

        @org.jetbrains.annotations.NotNull
        org.bukkit.OfflinePlayer getPlayer();

        long getTimestamp();
    }
}
