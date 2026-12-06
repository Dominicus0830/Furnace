package org.bukkit.inventory;

import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;

/** 아이템 희귀도(minecraft:rarity) — 이름 색은 바닐라 Rarity 와 같다. */
public enum ItemRarity {
    COMMON(NamedTextColor.WHITE),
    UNCOMMON(NamedTextColor.YELLOW),
    RARE(NamedTextColor.AQUA),
    EPIC(NamedTextColor.LIGHT_PURPLE);

    private final NamedTextColor color;

    ItemRarity(NamedTextColor color) { this.color = color; }

    public TextColor color() { return color; }
}
