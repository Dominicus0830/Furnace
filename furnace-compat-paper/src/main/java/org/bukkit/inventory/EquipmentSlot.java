package org.bukkit.inventory;

import java.util.function.Supplier;

/** 장비 칸(Paper 1.21.1 — BODY 는 말·늑대 갑옷 칸). */
public enum EquipmentSlot {
    HAND,
    OFF_HAND,
    FEET,
    LEGS,
    CHEST,
    HEAD;







    public boolean isHand() { return this == HAND || this == OFF_HAND; }



    /**
     * Checks whether this equipment slot
     * is one of the armor slots:
     * {@link #HEAD}, {@link #CHEST},
     * {@link #LEGS}, or {@link #FEET}
     *
     * @return whether this is an armor slot
     */
    public boolean isArmor() {
        return this == HEAD || this == CHEST || this == LEGS || this == FEET;
    }
}
