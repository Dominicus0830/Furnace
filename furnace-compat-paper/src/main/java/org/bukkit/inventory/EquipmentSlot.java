package org.bukkit.inventory;

import java.util.function.Supplier;

/** 장비 칸(Paper 1.21.8 — BODY 는 말·늑대 갑옷 칸, SADDLE 은 안장 칸). */
public enum EquipmentSlot {
    HAND(() -> EquipmentSlotGroup.MAINHAND),
    OFF_HAND(() -> EquipmentSlotGroup.OFFHAND),
    FEET(() -> EquipmentSlotGroup.FEET),
    LEGS(() -> EquipmentSlotGroup.LEGS),
    CHEST(() -> EquipmentSlotGroup.CHEST),
    HEAD(() -> EquipmentSlotGroup.HEAD),
    BODY(() -> EquipmentSlotGroup.BODY),
    SADDLE(() -> EquipmentSlotGroup.SADDLE);

    private final Supplier<EquipmentSlotGroup> group;

    EquipmentSlot(Supplier<EquipmentSlotGroup> group) { this.group = group; }

    /** 이 칸만 담는 묶음. */
    public EquipmentSlotGroup getGroup() { return group.get(); }

    public boolean isHand() { return this == HAND || this == OFF_HAND; }

    /** 반대 손. 손이 아니면 IllegalArgumentException. */
    public EquipmentSlot getOppositeHand() {
        return switch (this) {
            case HAND -> OFF_HAND;
            case OFF_HAND -> HAND;
            default -> throw new IllegalArgumentException("Unable to determine an opposite hand for equipment slot: " + name());
        };
    }

    public boolean isArmor() { return this == HEAD || this == CHEST || this == LEGS || this == FEET || this == BODY; }
}
