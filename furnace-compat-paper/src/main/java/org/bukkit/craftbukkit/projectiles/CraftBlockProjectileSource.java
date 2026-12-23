package org.bukkit.craftbukkit.projectiles;

import java.util.function.Consumer;
import org.bukkit.block.Block;
import org.bukkit.entity.Projectile;
import org.bukkit.projectiles.BlockProjectileSource;
import org.bukkit.util.Vector;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Egg;
import org.bukkit.entity.SmallFireball;
import org.bukkit.entity.Firework;
import org.bukkit.entity.LingeringPotion;
import org.bukkit.entity.Snowball;
import org.bukkit.entity.SpectralArrow;
import org.bukkit.entity.ThrownExpBottle;
import org.bukkit.entity.ThrownPotion;
import org.bukkit.entity.TippedArrow;
import org.bukkit.entity.WindCharge;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.compat.paper.Compat;

/** 발사기 블록을 쏜 쪽으로 다루는 객체(Paper CraftBlockProjectileSource 이름). */
public class CraftBlockProjectileSource implements BlockProjectileSource {

    private final Block block;

    public CraftBlockProjectileSource(Block block) { this.block = block; }

    /** Paper 모양: 발사기 블록 엔티티로 만든다(플러그인의 ProjectileDispenseBehavior 가 지나는 길). */
    public CraftBlockProjectileSource(net.minecraft.world.level.block.entity.DispenserBlockEntity dispenser) {
        this(org.bukkit.craftbukkit.block.CraftBlock.at(dispenser.getLevel(), dispenser.getBlockPos()));
    }

    @Override
    public Block getBlock() { return block; }

    @Override
    public <T extends Projectile> T launchProjectile(Class<? extends T> projectile, Vector velocity, Consumer<? super T> function) {
        String item = item(projectile);
        double[] v = velocity == null ? null : new double[] {velocity.getX(), velocity.getY(), velocity.getZ()};
        var world = ((org.bukkit.craftbukkit.CraftWorld) block.getWorld()).furnaceHandle();
        @SuppressWarnings("unchecked")
        T out = (T) Compat.entity(world.shootFromDispenserNow(new BlockPos(block.getX(), block.getY(), block.getZ()), item, v,
                function == null ? null : e -> function.accept((T) Compat.entity(e))));
        return out;
    }

    /** Paper 가 그 투사체 형으로 고르는 발사 아이템. */
    private static String item(Class<? extends Projectile> type) {
        String name;
        if (Snowball.class.isAssignableFrom(type)) name = "snowball";
        else if (Egg.class.isAssignableFrom(type)) name = "egg";
        else if (ThrownExpBottle.class.isAssignableFrom(type)) name = "experience_bottle";
        else if (ThrownPotion.class.isAssignableFrom(type)) name = LingeringPotion.class.isAssignableFrom(type) ? "lingering_potion" : "splash_potion";
        else if (AbstractArrow.class.isAssignableFrom(type)) {
            if (TippedArrow.class.isAssignableFrom(type)) name = "tipped_arrow";
            else if (SpectralArrow.class.isAssignableFrom(type)) name = "spectral_arrow";
            else if (Arrow.class.isAssignableFrom(type)) name = "arrow";
            else throw unsupported(type);   // 삼지창·AbstractArrow 자체는 발사기 아이템이 없다
        } else if (WindCharge.class.isAssignableFrom(type)) name = "wind_charge";
        else if (SmallFireball.class.isAssignableFrom(type)) name = "fire_charge";
        else if (Firework.class.isAssignableFrom(type)) name = "firework_rocket";
        else throw unsupported(type);
        return "minecraft:" + name;
    }

    private static IllegalArgumentException unsupported(Class<?> type) {
        return new IllegalArgumentException("Projectile '" + type.getSimpleName() + "' not supported");
    }

    @Override
    public boolean equals(Object o) { return o instanceof CraftBlockProjectileSource other && block.equals(other.block); }

    @Override
    public int hashCode() { return block.hashCode(); }
}
