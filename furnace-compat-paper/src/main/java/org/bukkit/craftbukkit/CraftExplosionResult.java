package org.bukkit.craftbukkit;

import com.google.common.base.Preconditions;
import net.minecraft.world.level.Explosion;
import org.bukkit.ExplosionResult;

/** Paper CraftExplosionResult: 바닐라 폭발의 블록 상호작용을 Bukkit 폭발 결과로(바이트코드와 같은 매핑). */
public final class CraftExplosionResult {

    private CraftExplosionResult() {}

    public static ExplosionResult toBukkit(Explosion.BlockInteraction effect) {
        Preconditions.checkArgument(effect != null, "explosion effect cannot be null");
        return switch (effect) {
            case KEEP -> ExplosionResult.KEEP;
            case DESTROY -> ExplosionResult.DESTROY;
            case DESTROY_WITH_DECAY -> ExplosionResult.DESTROY_WITH_DECAY;
            case TRIGGER_BLOCK -> ExplosionResult.TRIGGER_BLOCK;
        };
    }
}
