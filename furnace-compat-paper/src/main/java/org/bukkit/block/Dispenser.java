package org.bukkit.block;

/** Paper 1.21.1 Dispenser 의 형(종류 가르기용). */
public interface Dispenser extends Container, org.bukkit.Nameable, com.destroystokyo.paper.loottable.LootableBlockInventory {

    /** 이 발사기를 쏜 쪽으로 다루는 객체. 그 자리가 더는 발사기가 아니면 null. */
    org.bukkit.projectiles.BlockProjectileSource getBlockProjectileSource();

    /** 지금 한 번 쏜다. 그 자리가 더는 발사기가 아니면 false. */
    boolean dispense();
}
