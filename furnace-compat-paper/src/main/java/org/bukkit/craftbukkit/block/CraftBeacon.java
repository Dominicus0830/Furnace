package org.bukkit.craftbukkit.block;

import java.util.ArrayList;
import java.util.Collection;
import org.bukkit.entity.LivingEntity;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.domi.furnace.api.nbt.NbtCompound;
import org.domi.furnace.api.nbt.NbtType;
import org.domi.furnace.compat.paper.Compat;

/**
 * Paper CraftBeacon: 신호기 블록 상태. 값은 사본 NBT(바닐라 BeaconBlockEntity 저장 꼴: Levels·Primary·Secondary(효과 번호, 없으면 0), Paper 는
 * Paper.Range)에서 읽고 쓴다. 효과 지속·증폭은 Paper 식(지속 (9+단*2)*20, 4단에서 첫째와 둘째가 같으면 증폭 1).
 */
public class CraftBeacon extends CraftBlockEntityState implements org.bukkit.block.Beacon {

    private static final String RANGE = "Paper.Range";

    public CraftBeacon(String dimension, org.domi.furnace.api.world.BlockPos pos, org.bukkit.block.data.BlockData data) { super(dimension, pos, data); }

    /** Paper: world 의 이 블록 엔티티를 떠 온 상태. */
    public CraftBeacon(org.bukkit.World world, net.minecraft.world.level.block.entity.BeaconBlockEntity tileEntity) {
        this(dimensionOf(world), positionOf(tileEntity), adopt(tileEntity));
    }

    /** Paper getEntitiesInRange: 월드의 신호기 값(단·범위)으로 범위 안 플레이어를 센다. 신호기가 아니면 빈 목록. */
    @Override
    public Collection<LivingEntity> getEntitiesInRange() {
        Collection<LivingEntity> out = new ArrayList<>();
        if (!isPlaced()) return out;
        var now = Compat.furnace().world(dimension()).blockEntityNbtNow(position());
        if (now.isEmpty() || !"minecraft:beacon".equals(now.get().getString("id"))) return out;
        int levels = now.get().getInt("Levels");
        double range = now.get().contains(RANGE, NbtType.DOUBLE) && now.get().getDouble(RANGE) >= 0 ? now.get().getDouble(RANGE) : levels * 10 + 10;
        var w = getWorld();
        var p = position();
        var box = new org.bukkit.util.BoundingBox(p.x() - range, p.y() - range, p.z() - range, p.x() + 1 + range, p.y() + 1 + range + (w.getMaxHeight() - w.getMinHeight()), p.z() + 1 + range);
        for (org.bukkit.entity.Entity e : w.getNearbyEntities(box)) {
            if (!(e instanceof org.bukkit.entity.Player pl)) continue;
            if (range > 128.0 && pl.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;   // Paper: 넓은 범위는 관전자를 뺀다
            out.add(pl);
        }
        return out;
    }

    @Override
    public int getTier() { return snapshotNbt().getInt("Levels"); }

    private static int duration(int levels) { return (9 + levels * 2) * 20; }

    /** Paper getAmplification: 4단 이상이고 첫째와 둘째가 같으면 1. */
    private static int amplification(int levels, PotionEffectType primary, PotionEffectType secondary) {
        return levels >= 4 && java.util.Objects.equals(primary, secondary) ? 1 : 0;
    }

    /** 저장된 효과(1.20.1 은 번호, 없으면 0). */
    @SuppressWarnings("deprecation")
    private PotionEffectType power(String key) {
        int id = snapshotNbt().getInt(key);
        return id <= 0 ? null : PotionEffectType.getById(id);
    }

    @Override
    public PotionEffect getPrimaryEffect() {
        PotionEffectType primary = power("Primary");
        if (primary == null) return null;
        int levels = getTier();
        return new PotionEffect(primary, duration(levels), amplification(levels, primary, power("Secondary")), true, true);
    }

    /** Paper hasSecondaryEffect: 4단 이상, 첫째와 둘째가 다르고 둘째가 있어야 둘째 효과가 있다. */
    @Override
    public PotionEffect getSecondaryEffect() {
        PotionEffectType primary = power("Primary");
        PotionEffectType secondary = power("Secondary");
        int levels = getTier();
        if (!(levels >= 4 && !java.util.Objects.equals(primary, secondary) && secondary != null)) return null;
        return new PotionEffect(secondary, duration(levels), amplification(levels, primary, secondary), true, true);
    }

    @Override
    public void setPrimaryEffect(PotionEffectType effect) { setPower("Primary", effect); }

    @Override
    public void setSecondaryEffect(PotionEffectType effect) { setPower("Secondary", effect); }

    @SuppressWarnings("deprecation")
    private void setPower(String key, PotionEffectType effect) {
        snapshotNbt().putInt(key, effect == null ? 0 : effect.getId());
    }

    /** Paper getEffectRange: 범위를 정했으면(0 이상) 그것, 아니면 단*10+10. */
    @Override
    public double getEffectRange() {
        NbtCompound n = snapshotNbt();
        double r = n.contains(RANGE, NbtType.DOUBLE) ? n.getDouble(RANGE) : -1;
        return r < 0 ? getTier() * 10 + 10 : r;
    }

    @Override
    public void setEffectRange(double range) { snapshotNbt().putDouble(RANGE, range); }

    @Override
    public void resetEffectRange() { snapshotNbt().remove(RANGE); }
}
