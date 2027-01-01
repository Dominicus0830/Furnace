package org.bukkit.craftbukkit.entity;

/** Paper 1.21.1 CraftAbstractArrow 와 같은 자리의 중간 계층(T-264). */
public class CraftAbstractArrow extends org.bukkit.craftbukkit.entity.AbstractProjectile implements org.bukkit.entity.AbstractArrow {

    public CraftAbstractArrow(org.domi.furnace.api.entity.Entity handle) { super(handle); }

    /** Paper {@code CraftAbstractArrow(server, entity)}. */
    public CraftAbstractArrow(org.bukkit.craftbukkit.CraftServer server, net.minecraft.world.entity.projectile.AbstractArrow entity) { super(server, entity); }

    private static final Class<org.domi.furnace.api.entity.ProjectileState> P = org.domi.furnace.api.entity.ProjectileState.class;

    @Override public int getKnockbackStrength() { return 0; }

    @Override public void setKnockbackStrength(int knockbackStrength) { }

    @Override public double getDamage() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowBaseDamage, 2.0, "AbstractArrow#getDamage"); }

    @Override
    public void setDamage(double damage) {
        if (!(damage >= 0)) throw new IllegalArgumentException(String.format("Damage value (%s) must be positive", damage));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowBaseDamage(damage), "AbstractArrow#setDamage");
    }

    @Override public int getPierceLevel() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowPierceLevel, 0, "AbstractArrow#getPierceLevel"); }

    @Override
    public void setPierceLevel(int pierceLevel) {
        if (!(0 <= pierceLevel && pierceLevel <= 127)) throw new IllegalArgumentException(String.format("Pierce level (%s) out of range, expected 0 < level < 127", pierceLevel));
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowPierceLevel(pierceLevel), "AbstractArrow#setPierceLevel");
    }

    @Override public boolean isCritical() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowCritical, false, "AbstractArrow#isCritical"); }

    @Override public void setCritical(boolean critical) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowCritical(critical), "AbstractArrow#setCritical"); }

    @Override public boolean isInBlock() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowInBlock, false, "AbstractArrow#isInBlock"); }

    @Override
    public org.bukkit.block.Block getAttachedBlock() {
        if (!isInBlock()) return null;
        org.bukkit.Location l = getLocation();
        return getWorld().getBlockAt(l.getBlockX(), l.getBlockY(), l.getBlockZ());
    }

    @Override
    public org.bukkit.entity.AbstractArrow.PickupStatus getPickupStatus() {
        return org.bukkit.entity.AbstractArrow.PickupStatus.values()[org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowPickup, 0, "AbstractArrow#getPickupStatus")];
    }

    @Override
    public void setPickupStatus(org.bukkit.entity.AbstractArrow.PickupStatus status) {
        if (status == null) throw new IllegalArgumentException("PickupStatus cannot be null");
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowPickup(status.ordinal()), "AbstractArrow#setPickupStatus");
    }

    @Override public boolean isShotFromCrossbow() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowShotFromCrossbow, false, "AbstractArrow#isShotFromCrossbow"); }

    @Override public void setShotFromCrossbow(boolean shotFromCrossbow) { }

    /**
     * Paper: {@code CraftItemStack.asCraftMirror(handle.getPickupItem())} — 살아 있는 거울. 서버 줍는 아이템은 불변 스택이라 NMS 스택을 줄 수 없어,
     * 줍는 아이템에 묶인 NMS 스택 보기({@code liveContainerSlot})를 거울로 감싼다: 고치면 화살의 줍는 아이템에 되쓴다(그새 바뀌었으면 떨어진다).
     */
    @Override
    public org.bukkit.craftbukkit.inventory.CraftItemStack getItemStack() {
        org.domi.furnace.api.item.ItemStack now = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowPickupItem, org.domi.furnace.api.item.ItemStack.EMPTY, "AbstractArrow#getItemStack");
        var nms = net.minecraft.world.item.ItemStack.liveContainerSlot((expect, next) -> org.domi.furnace.compat.paper.EntityStates.change(furnaceHandle(), P, s -> s.replaceArrowPickupItem(expect, next), false, "AbstractArrow#getItemStack"), now);
        return org.bukkit.craftbukkit.inventory.CraftItemStack.asCraftMirror(nms);
    }

    @Override
    public void setItemStack(org.bukkit.inventory.ItemStack item) {
        if (item == null) throw new IllegalArgumentException("ItemStack cannot be null");
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowPickupItem(f), "AbstractArrow#setItemStack");
    }

    @Override
    public org.bukkit.inventory.ItemStack getItem() {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowPickupItem, org.domi.furnace.api.item.ItemStack.EMPTY, "AbstractArrow#getItem");
        return org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override public void setItem(org.bukkit.inventory.ItemStack item) { setItemStack(item); }

    @Override
    public org.bukkit.inventory.ItemStack getWeapon() {
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowWeapon, null, "AbstractArrow#getWeapon");
        return f == null ? null : org.domi.furnace.compat.paper.CompatItems.copyOf(f);
    }

    @Override
    public void setWeapon(org.bukkit.inventory.ItemStack item) {
        if (item == null) throw new IllegalArgumentException("ItemStack cannot be null");
        org.domi.furnace.api.item.ItemStack f = org.domi.furnace.compat.paper.CompatItems.toFurnace(item);
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowWeapon(f), "AbstractArrow#setWeapon");
    }

    @Override
    public org.bukkit.Sound getHitSound() {
        String key = org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowHitSound, "entity.arrow.hit", "AbstractArrow#getHitSound");
        return org.bukkit.Registry.SOUNDS.get(org.bukkit.NamespacedKey.minecraft(key));
    }

    @Override
    public void setHitSound(org.bukkit.Sound sound) {
        String key = sound.getKey().getKey();
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowHitSound(key), "AbstractArrow#setHitSound");
    }

    @Override public int getLifetimeTicks() { return org.domi.furnace.compat.paper.EntityStates.read(furnaceHandle(), P, org.domi.furnace.api.entity.ProjectileState::arrowLife, 0, "AbstractArrow#getLifetimeTicks"); }

    @Override public void setLifetimeTicks(int ticks) { org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowLife(ticks), "AbstractArrow#setLifetimeTicks"); }

    @Override
    public void setShooter(org.bukkit.projectiles.ProjectileSource source, boolean resetPickup) {
        java.util.UUID id = source instanceof org.bukkit.entity.Entity e ? e.getUniqueId() : null;
        org.domi.furnace.compat.paper.EntityStates.write(furnaceHandle(), P, s -> s.setArrowOwner(id, resetPickup), "AbstractArrow#setShooter");
    }

    /** Paper: 박힌 화살 둘레 0.06 안에서 충돌 모양이 닿는 블록들. */
    @Override
    public java.util.List<org.bukkit.block.Block> getAttachedBlocks() {
        if (!isInBlock()) return java.util.List.of();
        org.bukkit.Location at = getLocation();
        var box = org.bukkit.util.BoundingBox.of(at.toVector(), at.toVector()).expand(0.06);
        var out = com.google.common.collect.ImmutableList.<org.bukkit.block.Block>builder();
        for (int x = (int) Math.floor(box.getMinX()); x <= (int) Math.floor(box.getMaxX()); x++) {
            for (int y = (int) Math.floor(box.getMinY()) - 1; y <= (int) Math.floor(box.getMaxY()); y++) {   // 울타리·담은 위 칸까지 솟는다
                for (int z = (int) Math.floor(box.getMinZ()); z <= (int) Math.floor(box.getMaxZ()); z++) {
                    var block = getWorld().getBlockAt(x, y, z);
                    for (var part : block.getCollisionShape().getBoundingBoxes()) {
                        if (part.shift(x, y, z).overlaps(box)) {
                            out.add(block);
                            break;
                        }
                    }
                }
            }
        }
        return out.build();
    }
}
