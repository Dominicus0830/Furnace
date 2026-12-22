package org.bukkit.craftbukkit.projectiles;

import java.util.function.Consumer;
import org.bukkit.block.Block;
import org.bukkit.entity.Projectile;
import org.bukkit.projectiles.BlockProjectileSource;
import org.bukkit.util.Vector;
import org.domi.furnace.compat.paper.UnsupportedFeature;

/** 발사기 블록을 쏜 쪽으로 다루는 객체(Paper CraftBlockProjectileSource 이름). */
public class CraftBlockProjectileSource implements BlockProjectileSource {

    private final Block block;

    public CraftBlockProjectileSource(Block block) { this.block = block; }

    @Override
    public Block getBlock() { return block; }

    @Override
    public <T extends Projectile> T launchProjectile(Class<? extends T> projectile, Vector velocity, Consumer<? super T> function) {
        throw new UnsupportedFeature("BlockProjectileSource#launchProjectile", "the Furnace server has no way yet to shoot from a dispenser on request");
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftBlockProjectileSource other && block.equals(other.block); }

    @Override
    public int hashCode() { return block.hashCode(); }
}
