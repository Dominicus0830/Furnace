// 바닐라 CrossbowItem: 장전 시간·탄약 담기(Charged·ChargedProjectiles)·쏘는 각도와 소리 높이·발사체 만들기, 그리고 몹의 장전·발사.
// 몹은 손에 든 화살·폭죽 로켓을 쓴다(없으면 보통 화살). 플레이어 쪽 흐름은 RangedWeapons.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.net.io.nbt.NbtList;
import org.domi.furnace.server.net.io.nbt.NbtIo;
import org.domi.furnace.server.net.io.nbt.NbtCompound;
import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

public final class Crossbow {
    private Crossbow() {}

    /** performShooting 의 발 순서별 각도: 가운데, 왼쪽 10도, 오른쪽 10도. */
    static final float[] ANGLES = {0.0F, -10.0F, 10.0F};

    /** CrossbowItem.getChargeDuration: 25틱 − 빠른 장전 단계마다 5틱(5단계를 넘으면 음수다 — 바닐라 그대로). */
    public static int chargeDuration(ItemStack crossbow) { return 25 - 5 * ItemTools.enchantmentLevel(crossbow, "minecraft:quick_charge"); }

    /** getShotPitches: 가운데는 1, 양옆은 높은 쪽·낮은 쪽을 난수로 고른다(다중 발사가 아니어도 뽑는다). */
    static float[] shotPitches(org.domi.furnace.server.block.RandomSource random) {
        boolean high = random.nextBoolean();
        return new float[] {1.0F, shotPitch(high, random), shotPitch(!high, random)};
    }

    private static float shotPitch(boolean high, org.domi.furnace.server.block.RandomSource random) {
        return 1.0F / (random.nextFloat() * 0.5F + 1.8F) + (high ? 0.63F : 0.43F);
    }

    /**
     * tryLoadProjectiles 의 담기와 setCharged(true): 다중 발사면 3발. creative 가 아니면 첫 발은 떼어 낸 1개, 나머지와 creative 는 스택 통째의 사본이다
     * (수량까지 저장된다 — 바닐라 그대로).
     */
    static ItemStack load(ItemStack crossbow, ItemStack ammo, boolean creative) {
        List<ItemStack> list = new ArrayList<>(3);
        list.add(creative ? ammo : ammo.withCount(1));
        if (ItemTools.enchantmentLevel(crossbow, "minecraft:multishot") > 0) {
            list.add(ammo);
            list.add(ammo);
        }
        return crossbow.edit(t -> {
            addChargedProjectiles(t, list);
            t.putBoolean("Charged", true);
        });
    }

    /** containsChargedProjectile(폭죽 로켓). */
    static boolean containsFirework(ItemStack crossbow) {
        for (ItemStack s : chargedProjectiles(crossbow)) if (isFirework(s)) return true;
        return false;
    }

    /** shootProjectile 의 발사체 만들기: 폭죽은 눈 − 0.15 에서 비스듬히 쏜 로켓, 나머지는 getArrow(맞는 소리·쇠뇌 표시·관통, 플레이어면 치명타). */
    static Projectile projectile(ChunkLevel level, Targetable shooter, ItemStack crossbow, ItemStack ammo, boolean creativeOnly) {
        if (isFirework(ammo)) {
            var rocket = new FireworkRocketEntity(level, level.nextEntityId(), shooter.x(), shooter.eyeY() - 0.15F, shooter.z(), ammo);
            rocket.setOwner(shooter);
            rocket.spawnedBy(NeutralMob.uuidOf(shooter));
            rocket.setShotAtAngle(true);
            return rocket;
        }
        AbstractArrow arrow = RangedWeapons.createArrow(level, shooter, ammo);
        if (shooter instanceof Player) arrow.setCritArrow(true);
        arrow.setSoundEvent("item.crossbow.hit");
        arrow.setShotFromCrossbow(true);
        int pierce = ItemTools.enchantmentLevel(crossbow, "minecraft:piercing");
        if (pierce > 0) arrow.setPierceLevel((byte) pierce);
        if (creativeOnly) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        return arrow;
    }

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

    static boolean isFirework(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:firework_rocket"); }

    /** ProjectileWeaponItem.getHeldProjectile: 왼손(보조) 먼저, 없으면 주 손의 화살·폭죽 로켓. 없으면 null. */
    private static EquipmentSlot heldProjectileSlot(Mob mob) {
        if (isArrowOrFirework(mob.getItemBySlot(EquipmentSlot.OFFHAND))) return EquipmentSlot.OFFHAND;
        if (isArrowOrFirework(mob.getItemBySlot(EquipmentSlot.MAINHAND))) return EquipmentSlot.MAINHAND;
        return null;
    }

    /** tryLoadProjectiles: 손에 든 화살·폭죽을 하나 떼어(없으면 보통 화살) 장전한다. consume 이 거짓이면(플러그인) 줄이지 않는다. */
    private static void tryLoad(Mob mob, EquipmentSlot slot, boolean consume) {
        EquipmentSlot ammoSlot = heldProjectileSlot(mob);
        ItemStack ammo = ammoSlot != null ? mob.getItemBySlot(ammoSlot) : new ItemStack(ItemContext.id("minecraft:item", "arrow"), 1);   // Mob.getProjectile
        if (consume && ammoSlot != null) mob.updateItemSlot(ammoSlot, ammo.withCount(ammo.count() - 1));
        mob.updateItemSlot(slot, load(mob.getItemBySlot(slot), ammo, !consume));   // 장전은 스택을 그 자리에서 고친다
    }

    /** CrossbowItem.releaseUsing: 충분히 당겼고 비었으면 탄약을 장전하고 소리를 낸다. */
    public static void releaseUsing(Mob mob, EquipmentSlot slot, int ticksUsed) {
        ItemStack crossbow = mob.getItemBySlot(slot);
        float power = Math.min(1.0F, (float) ticksUsed / chargeDuration(crossbow));
        if (power >= 1.0F && !isCharged(crossbow)) {
            int load = mob.level().gameEvents().loadCrossbow(mob, crossbow, slot == EquipmentSlot.OFFHAND ? 1 : 0);   // Paper EntityLoadCrossbowEvent
            if (load < 0) return;
            tryLoad(mob, slot, load == 1);
            mob.level().playSound(null, mob.x(), mob.y(), mob.z(), "item.crossbow.loading_end", "hostile", 1.0F,
                    1.0F / (mob.level().random().nextFloat() * 0.5F + 1.0F) + 0.2F);
        }
    }

    /**
     * CrossbowItem.performShooting(Paper): 가운데·왼쪽·오른쪽으로 쏘고 장전을 비운다. 발마다 EntityShootBowEvent → 쇠뇌 내구도(폭죽 3, 화살 1) →
     * 월드에 넣기 → 소리이고, 취소되거나 못 넣으면 그 발만 빠진다.
     */
    public static void performShooting(Mob shooter, int hand, float speed, float inaccuracy, Targetable target) {
        EquipmentSlot slot = hand == 0 ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND;
        ChunkLevel level = shooter.level();
        List<ItemStack> list = chargedProjectiles(shooter.getItemBySlot(slot));
        float[] pitches = shotPitches(shooter.random());
        for (int i = 0; i < list.size() && i < ANGLES.length; i++) {
            ItemStack ammo = list.get(i);
            if (ammo.isEmpty()) continue;
            Projectile proj = projectile(level, shooter, shooter.getItemBySlot(slot), ammo, ANGLES[i] != 0.0F);
            shootAt(shooter, proj, speed, inaccuracy, ANGLES[i], target);
            if (!level.gameEvents().mobShootBow(shooter, shooter.getItemBySlot(slot), ammo, proj, hand, pitches[i])) continue;
            shooter.hurtEquipped(slot, isFirework(ammo) ? 3 : 1);
            if (!level.addFreshEntity(proj)) continue;
            level.playSound(null, shooter.x(), shooter.y(), shooter.z(), "item.crossbow.shoot", "players", 1.0F, pitches[i]);
        }
        ItemStack after = shooter.getItemBySlot(slot);
        if (!after.isEmpty()) shooter.updateItemSlot(slot, clearChargedProjectiles(after));
    }

    /** CrossbowAttackMob.shootCrossbowProjectile: 대상의 1/3 높이(+ 거리 보정)로 각도만큼 돌려 쏘고 몹이 쏘는 소리를 낸다. 대상이 없으면 보는 쪽으로. */
    private static void shootAt(Mob shooter, Projectile proj, float velocity, float inaccuracy, float angle, Targetable target) {
        float[] v;
        if (target != null) {
            double dx = target.x() - shooter.x();
            double dz = target.z() - shooter.z();
            double h = Math.sqrt(dx * dx + dz * dz);
            double dy = target.y() + target.bbHeight() * 0.3333333333333333 - proj.y() + h * 0.2F;
            v = projectileShotVector(shooter, (float) dx, (float) dy, (float) dz, angle);
        } else {
            float[] up = RangedWeapons.viewVector(shooter.xRot() - 90.0F, shooter.yRot());
            v = RangedWeapons.rotate(RangedWeapons.viewVector(shooter.xRot(), shooter.yRot()), angle * (float) (Math.PI / 180.0), up);
        }
        proj.shoot(v[0], v[1], v[2], velocity, inaccuracy);
        shooter.playSound("item.crossbow.shoot", 1.0F, 1.0F / (shooter.random().nextFloat() * 0.4F + 0.8F));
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
