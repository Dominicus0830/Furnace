// 바닐라 CrossbowItem 의 몹 쪽 동작: 장전 시간·당긴 뒤 탄약 장전(Charged·ChargedProjectiles)·발사. 몹이 손에 든 화살·폭죽 로켓을 쓰고(없으면 일반 화살 하나),
// 다중 발사 마법이면 여러 발(퍼짐 각)을, 폭죽 로켓이면 로켓을 쏜다. 플레이어 쪽은 RangedWeapons.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

public final class Crossbow {
    private Crossbow() {}

    /** CrossbowItem.getChargeDuration: 25 − 5 × 빠른 장전 레벨(6 부터는 음수라 장전되지 않는다). */
    public static int chargeDuration(ItemStack crossbow) { return 25 - 5 * ItemTools.enchantmentLevel(crossbow, "minecraft:quick_charge"); }

    public static boolean isCharged(ItemStack crossbow) {
        return crossbow.tag().getBoolean("Charged");
    }

    /** setCharged: 장전 표시만 바꾼다. */
    public static ItemStack setCharged(ItemStack crossbow, boolean charged) { return crossbow.edit(t -> t.putBoolean("Charged", charged)); }

    /** addChargedProjectile 를 차례로(목록이 있으면 그 뒤에). */
    static void addChargedProjectiles(NbtCompound tag, List<ItemStack> ammo) {
        NbtList l = ItemTools.list(tag, "ChargedProjectiles", NbtIo.TAG_COMPOUND);
        for (ItemStack s : ammo) l.add(ItemStackNbt.write(s));
    }

    /** getChargedProjectiles. */
    static List<ItemStack> chargedProjectiles(ItemStack crossbow) {
        List<ItemStack> out = new ArrayList<>();
        NbtList l = crossbow.tag().getList("ChargedProjectiles", NbtIo.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) out.add(ItemStackNbt.read(l.getCompound(i)));
        return out;
    }

    /** clearChargedProjectiles: 목록을 비운다(빈 목록은 남는다). */
    static ItemStack clearChargedProjectiles(ItemStack crossbow) {
        return crossbow.tag().present() ? crossbow.edit(t -> t.putList("ChargedProjectiles", new NbtList(NbtIo.TAG_COMPOUND))) : crossbow;
    }

    private static boolean isArrowOrFirework(ItemStack s) {
        return !s.isEmpty() && (ItemContext.isInTag("minecraft:item", "minecraft:arrows", s.itemId()) || ItemTools.itemName(s).equals("minecraft:firework_rocket"));
    }

    private static boolean isFirework(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:firework_rocket"); }

    /** ProjectileWeaponItem.getHeldProjectile: 왼손(보조) 먼저, 없으면 주 손의 화살·폭죽 로켓. 없으면 null. */
    private static EquipmentSlot heldProjectileSlot(Mob mob) {
        if (isArrowOrFirework(mob.getItemBySlot(EquipmentSlot.OFFHAND))) return EquipmentSlot.OFFHAND;
        if (isArrowOrFirework(mob.getItemBySlot(EquipmentSlot.MAINHAND))) return EquipmentSlot.MAINHAND;
        return null;
    }

    /**
     * CrossbowItem.tryLoadProjectiles: 손에 든 화살·폭죽(없으면 일반 화살 하나)을 장전한다. 다중 발사면 셋 — 첫 발만 손의 탄약을 하나 쓰고,
     * 나머지는 쓰기 전 묶음의 사본(개수까지)이다. consume 이 거짓(플러그인)이면 첫 발도 사본이다. 장전 표시도 켠다(releaseUsing 의 setCharged).
     */
    private static boolean tryLoadProjectiles(Mob mob, EquipmentSlot slot, ItemStack crossbow, boolean consume) {
        EquipmentSlot ammoSlot = heldProjectileSlot(mob);
        ItemStack ammo = ammoSlot != null ? mob.getItemBySlot(ammoSlot) : new ItemStack(ItemContext.id("minecraft:item", "arrow"), 1);   // Mob.getProjectile
        int n = ItemTools.enchantmentLevel(crossbow, "minecraft:multishot") == 0 ? 1 : 3;
        List<ItemStack> loaded = new ArrayList<>();
        for (int k = 0; k < n; k++) {
            boolean split = k == 0 && consume;
            loaded.add(split ? ammo.withCount(1) : ammo);
            if (split && ammoSlot != null) mob.updateItemSlot(ammoSlot, ammo.withCount(ammo.count() - 1));
        }
        mob.updateItemSlot(slot, mob.getItemBySlot(slot).edit(t -> {   // 장전은 스택을 그 자리에서 고친다
            addChargedProjectiles(t, loaded);
            t.putBoolean("Charged", true);
        }));
        return true;
    }

    /** CrossbowItem.releaseUsing: 충분히 당겼고 비었으면 탄약을 장전하고 소리를 낸다. */
    public static void releaseUsing(Mob mob, EquipmentSlot slot, int ticksUsed) {
        ItemStack crossbow = mob.getItemBySlot(slot);
        float power = (float) ticksUsed / chargeDuration(crossbow);
        if (power >= 1.0F && !isCharged(crossbow)) {
            int load = mob.level().gameEvents().loadCrossbow(mob, crossbow, slot == EquipmentSlot.OFFHAND ? 1 : 0);   // Paper EntityLoadCrossbowEvent
            if (load < 0 || !tryLoadProjectiles(mob, slot, crossbow, load == 1) || load == 0) return;   // Paper: 화살을 쓰지 않으면 소리도 없다
            mob.level().playSound(null, mob.x(), mob.y(), mob.z(), "item.crossbow.loading_end", "hostile", 1.0F,
                    1.0F / (mob.level().random().nextFloat() * 0.5F + 1.0F) + 0.2F);
        }
    }

    /**
     * CrossbowItem.performShooting: 음높이 셋을 먼저 뽑고, 장전된 것을 가운데·왼쪽(-10°)·오른쪽(+10°) 순서로 쏜 뒤 장전을 비운다.
     * 발마다 쇠뇌 내구도(폭죽 3, 화살 1)를 깎고, 도중에 부서져도 남은 발은 나간다.
     */
    public static void performShooting(Mob shooter, int hand, float speed, float inaccuracy, Targetable target) {
        EquipmentSlot slot = hand == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        ItemStack crossbow = shooter.getItemBySlot(slot);
        List<ItemStack> list = chargedProjectiles(crossbow);
        boolean flag = shooter.random().nextBoolean();
        float[] pitches = {1.0F, randomShotPitch(shooter, flag), randomShotPitch(shooter, !flag)};
        for (int i = 0; i < list.size() && i < 3; i++) {
            if (!list.get(i).isEmpty()) shootProjectile(shooter, hand, slot, crossbow, list.get(i), pitches[i], speed, inaccuracy, i == 0 ? 0.0F : i == 1 ? -10.0F : 10.0F, target);
        }
        ItemStack left = shooter.getItemBySlot(slot);
        if (!left.isEmpty()) shooter.updateItemSlot(slot, clearChargedProjectiles(left));   // onCrossbowShot(장전 표시는 부른 목표가 끈다)
    }

    /** CrossbowItem.getRandomShotPitch. */
    private static float randomShotPitch(Mob shooter, boolean high) { return 1.0F / (shooter.random().nextFloat() * 0.5F + 1.8F) + (high ? 0.63F : 0.43F); }

    /** CrossbowItem.shootProjectile → CrossbowAttackMob.shootCrossbowProjectile: 대상 쪽(+ 포물선 보정) 방향을 각도만큼 돌려 쏜다. */
    private static void shootProjectile(Mob shooter, int hand, EquipmentSlot slot, ItemStack crossbow, ItemStack ammo, float pitch, float speed, float inaccuracy, float angle, Targetable target) {
        boolean firework = isFirework(ammo);
        Projectile proj;
        if (firework) {
            var rocket = new FireworkRocketEntity(shooter.level(), shooter.level().nextEntityId(), shooter.x(), shooter.eyeY() - 0.15F, shooter.z(), ammo);
            rocket.setOwner(shooter);
            rocket.spawnedBy(shooter.uuid());
            rocket.setShotAtAngle(true);
            proj = rocket;
        } else {
            AbstractArrow arrow = RangedWeapons.createArrow(shooter.level(), shooter, shooter.x(), shooter.eyeY() - 0.1F, shooter.z(), ammo, crossbow);
            arrow.setSoundEvent("item.crossbow.hit");
            if (angle != 0.0F) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            proj = arrow;
        }
        double dx = target.x() - shooter.x();
        double dz = target.z() - shooter.z();
        double dy = target.y() + target.bbHeight() * 0.3333333333333333 - proj.y() + Math.sqrt(dx * dx + dz * dz) * 0.2F;
        float[] v = projectileShotVector(shooter, (float) dx, (float) dy, (float) dz, angle);
        proj.shoot(v[0], v[1], v[2], speed, inaccuracy);
        shooter.playSound("item.crossbow.shoot", 1.0F, 1.0F / (shooter.random().nextFloat() * 0.4F + 0.8F));
        // Paper CrossbowItem.shootProjectile: EntityShootBowEvent 가 취소되면 이 발만 사라지고 남은 발은 계속 쏜다
        if (!shooter.level().gameEvents().mobShootBow(shooter, crossbow, ammo, proj, hand, speed)) return;
        shooter.hurtEquipped(slot, firework ? 3 : 1);
        if (!shooter.level().addFreshEntity(proj)) return;
        shooter.level().playSound(null, shooter.x(), shooter.y(), shooter.z(), "item.crossbow.shoot", "players", 1.0F, pitch);
    }

    /**
     * CrossbowItem.getProjectileShotVector: 방향을 정규화하고, (방향 × 위)에 수직인 축으로 90° 돌려 만든 축 둘레로 angle 만큼 돌린다.
     * 방향이 위/아래와 거의 나란하면 몹의 위쪽 벡터와 외적한다. 각 0 이면 정규화 방향 그대로다.
     */
    private static float[] projectileShotVector(Mob shooter, float dx, float dy, float dz, float angle) {
        float inv = 1.0F / (float) Math.sqrt(dx * dx + (dy * dy + dz * dz));   // JOML 기본값은 FMA 없이 a*b+c
        float[] n = {dx * inv, dy * inv, dz * inv};
        float[] c = cross(n, 0.0F, 1.0F, 0.0F);
        if ((double) (c[0] * c[0] + (c[1] * c[1] + c[2] * c[2])) <= 1.0E-7) {
            float[] up = RangedWeapons.viewVector(shooter.xRot() - 90.0F, shooter.getViewYRot(1.0F));
            c = cross(n, up[0], up[1], up[2]);
        }
        float[] axis = RangedWeapons.rotateAxis(n.clone(), (float) (Math.PI / 2.0), c[0], c[1], c[2]);
        return RangedWeapons.rotateAxis(n.clone(), angle * (float) (Math.PI / 180.0), axis[0], axis[1], axis[2]);
    }

    /** JOML Vector3f.cross(x, y, z). */
    private static float[] cross(float[] v, float x, float y, float z) {
        return new float[] {v[1] * z - v[2] * y, v[2] * x - v[0] * z, v[0] * y - v[1] * x};
    }
}
