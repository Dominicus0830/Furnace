// Paper InternalAPIBridge 의 몸(서버 내부가 필요한 공개 API 의 팩토리).
package org.domi.furnace.compat.paper;

import io.papermc.paper.InternalAPIBridge;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.world.damagesource.CombatEntry;
import io.papermc.paper.world.damagesource.FallLocationType;
import java.util.function.Predicate;
import org.bukkit.Material;
import org.bukkit.craftbukkit.damage.CraftDamageEffect;
import org.bukkit.damage.DamageEffect;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.LivingEntity;

public final class CraftInternalAPIBridge implements InternalAPIBridge {

    @Override
    public DamageEffect getDamageEffect(String key) { return CraftDamageEffect.getById(key); }

    private record Entry(DamageSource getDamageSource, float getDamage, FallLocationType getFallLocationType, float getFallDistance) implements CombatEntry {}

    @Override
    public CombatEntry createCombatEntry(LivingEntity entity, DamageSource damageSource, float damage) {
        return createCombatEntry(damageSource, damage, fallLocation(entity), entity.getFallDistance());
    }

    @Override
    public CombatEntry createCombatEntry(DamageSource damageSource, float damage, FallLocationType fallLocationType, float fallDistance) {
        return new Entry(damageSource, damage, fallLocationType, fallDistance);
    }

    /** 바닐라 FallLocation#getCurrentFallLocation: 타고 있는 블록, 아니면 물, 아니면 없음. */
    private static FallLocationType fallLocation(LivingEntity entity) {
        if (!entity.isClimbing()) return entity.isInWater() ? FallLocationType.WATER : null;
        Material type = entity.getLocation().getBlock().getType();
        if (type == Material.LADDER || type.name().endsWith("TRAPDOOR")) return FallLocationType.LADDER;
        if (type == Material.VINE) return FallLocationType.VINES;
        if (type == Material.WEEPING_VINES || type == Material.WEEPING_VINES_PLANT) return FallLocationType.WEEPING_VINES;
        if (type == Material.TWISTING_VINES || type == Material.TWISTING_VINES_PLANT) return FallLocationType.TWISTING_VINES;
        if (type == Material.SCAFFOLDING) return FallLocationType.SCAFFOLDING;
        return FallLocationType.OTHER_CLIMBABLE;
    }

    /** 서버의 명령 트리에는 "제한" 표시가 아직 없어 조건만 그대로 옮긴다. */
    private record Restricted(Predicate<CommandSourceStack> delegate) implements Predicate<CommandSourceStack> {
        @Override
        public boolean test(CommandSourceStack source) { return delegate.test(source); }
    }

    @Override
    public Predicate<CommandSourceStack> restricted(Predicate<CommandSourceStack> predicate) { return new Restricted(predicate); }
}
