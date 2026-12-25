package org.bukkit.entity;

/** Paper 1.21.3 Salmon — 크기 변종. */
public interface Salmon extends io.papermc.paper.entity.SchoolableFish {

    Variant getVariant();

    void setVariant(Variant variant);

    enum Variant { SMALL, MEDIUM, LARGE }
}
