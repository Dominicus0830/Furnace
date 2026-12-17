package org.bukkit.craftbukkit.damage;

import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Entity;

/** Paper CraftDamageSource: 피해 유형 + 원인 엔티티(causing)·직접 엔티티(direct)·명시 위치. */
public class CraftDamageSource implements DamageSource {

    private final DamageType damageType;
    private final Entity causing;
    private final Entity direct;
    private final Location damageLocation;

    public CraftDamageSource(DamageType damageType, Entity causing, Entity direct, Location damageLocation) {
        this.damageType = damageType;
        this.causing = causing;
        this.direct = direct;
        this.damageLocation = damageLocation;
    }

    public World getCausingEntityWorld() { return causing != null ? causing.getWorld() : null; }

    @Override public DamageType getDamageType() { return damageType; }

    @Override public Entity getCausingEntity() { return causing; }

    @Override public Entity getDirectEntity() { return direct; }

    /** Paper: 명시 위치만(없으면 null), 월드는 원인 엔티티의 월드. */
    @Override
    public Location getDamageLocation() {
        if (damageLocation == null) return null;
        Location l = damageLocation.clone();
        l.setWorld(getCausingEntityWorld());
        return l;
    }

    /** 바닐라 getSourcePosition: 명시 위치, 없으면 직접 엔티티 위치. */
    @Override
    public Location getSourceLocation() {
        if (damageLocation != null) return getDamageLocation();
        if (direct == null) return null;
        Location l = direct.getLocation();
        l.setWorld(getCausingEntityWorld());
        return l;
    }

    /** 바닐라 !isDirect(): 원인과 직접 엔티티가 다르면 간접. */
    @Override public boolean isIndirect() { return causing != direct; }

    @Override public float getFoodExhaustion() { return damageType.getExhaustion(); }

    /** 바닐라 scalesWithDifficulty: always, 또는 when_caused_by_living_non_player 이고 원인이 플레이어 아닌 생물. */
    @Override
    public boolean scalesWithDifficulty() {
        return switch (damageType.getDamageScaling()) {
            case NEVER -> false;
            case ALWAYS -> true;
            case WHEN_CAUSED_BY_LIVING_NON_PLAYER -> causing instanceof org.bukkit.entity.LivingEntity && !(causing instanceof org.bukkit.entity.Player);
        };
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) return true;
        if (!(obj instanceof DamageSource other)) return false;
        return Objects.equals(getDamageType(), other.getDamageType()) && Objects.equals(getCausingEntity(), other.getCausingEntity())
                && Objects.equals(getDirectEntity(), other.getDirectEntity()) && Objects.equals(getDamageLocation(), other.getDamageLocation());
    }

    @Override
    public int hashCode() {
        int h = getDamageType().hashCode();
        h = 31 * h + (causing != null ? causing.hashCode() : 0);
        h = 31 * h + (direct != null ? direct.hashCode() : 0);
        return 31 * h + (damageLocation != null ? damageLocation.hashCode() : 0);
    }

    @Override
    public String toString() { return "CraftDamageSource(damageType=" + getDamageType() + ", causingEntity=" + getCausingEntity() + ", directEntity=" + getDirectEntity() + ", damageLocation=" + getDamageLocation() + ")"; }
}
