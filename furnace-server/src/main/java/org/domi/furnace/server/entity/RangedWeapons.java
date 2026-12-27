// 플레이어의 활·쇠뇌(바닐라 BowItem·CrossbowItem·ArrowItem): 오래 쓰기 시작, 사용 중 틱(쇠뇌 장전 소리), 놓을 때 발사·장전. 쇠뇌의 공통 몫은 Crossbow.
package org.domi.furnace.server.entity;

import java.util.List;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.item.ItemContext;
import org.domi.furnace.server.item.ItemTools;

public final class RangedWeapons {
    private RangedWeapons() {}

    public static final int BOW_USE_TICKS = 72000;

    public static boolean isBow(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:bow"); }

    public static boolean isCrossbow(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:crossbow"); }

    public static boolean isRangedWeapon(ItemStack s) { return isBow(s) || isCrossbow(s); }

    /** 놓을 때 처리하는 오래 쓰기 아이템(활·쇠뇌·삼지창). */
    public static boolean usesRelease(ItemStack s) { return isRangedWeapon(s) || Tridents.isTrident(s); }

    private static boolean isArrow(ItemStack s) { return !s.isEmpty() && ItemContext.isInTag("minecraft:item", "minecraft:arrows", s.itemId()); }

    private static boolean isFirework(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:firework_rocket"); }

    /** getSupportedHeldProjectiles: 활은 화살, 쇠뇌는 화살 + 폭죽 로켓. */
    private static boolean heldProjectile(ItemStack weapon, ItemStack s) { return isArrow(s) || (isCrossbow(weapon) && isFirework(s)); }

    // ------------------------------------------------------------------ 탄약(Player.getProjectile)

    /** 탄약 칸: 창 칸 번호(-1 = 창조 모드의 새 화살)와 스택. */
    record Ammo(int windowSlot, ItemStack stack) {
        static final Ammo NONE = new Ammo(-1, ItemStack.EMPTY);
    }

    /** Player.getProjectile: 손(왼손 먼저)에 든 지원 탄약 → 인벤토리 순서(0..40)의 화살 → 창조면 새 화살. */
    static Ammo projectile(Player p, BlockActor actor, ItemStack weapon) {
        if (!isRangedWeapon(weapon)) return Ammo.NONE;
        ItemStack off = actor.itemInHand(BlockActor.OFF_HAND), main = actor.itemInHand(BlockActor.MAIN_HAND);
        if (heldProjectile(weapon, off) && ready(p, weapon, off)) return new Ammo(45, off);
        if (heldProjectile(weapon, main) && ready(p, weapon, main)) return new Ammo(p.inventory().heldWindowSlot(), main);
        for (int i = 0; i <= 40; i++) {
            int ws = PlayerInventory.windowSlot(i);
            ItemStack s = slot(p, actor, ws);
            if (isArrow(s) && ready(p, weapon, s)) return new Ammo(ws, s);
        }
        return p.hasInfiniteMaterials() ? new Ammo(-1, stack("arrow")) : Ammo.NONE;
    }

    /** Paper Player.tryReadyArrow: PlayerReadyArrowEvent. */
    private static boolean ready(Player p, ItemStack weapon, ItemStack arrow) { return p.vitals().env().gameEvents().playerReadyArrow(p, weapon, arrow); }

    private static ItemStack slot(Player p, BlockActor actor, int ws) {
        if (ws == 45) return actor.itemInHand(BlockActor.OFF_HAND);
        if (ws == p.inventory().heldWindowSlot()) return actor.itemInHand(BlockActor.MAIN_HAND);
        return p.inventory().get(ws);
    }

    private static void setSlot(Player p, BlockActor actor, int ws, ItemStack was, ItemStack s) {
        if (ws < 0) return;
        if (ws == 45) actor.setItemInHand(BlockActor.OFF_HAND, s);
        else if (ws == p.inventory().heldWindowSlot()) actor.setItemInHand(BlockActor.MAIN_HAND, s);
        else p.inventory().update(ws, was, s);
    }

    private static ItemStack stack(String item) { return new ItemStack(ItemContext.id("minecraft:item", item), 1); }

    // ------------------------------------------------------------------ 사용 시작(Item.use)

    /** 활·쇠뇌(그리고 낚싯대·삼지창) use: 처리했으면 true(시작·발사·실패 모두). 해당 아이템이 아니면 false. */
    public static boolean use(ChunkLevel level, BlockActor actor, Player p, int hand) {
        ItemStack weapon = actor.itemInHand(hand);
        if (FishingHook.isRod(weapon)) return FishingRods.use(level, actor, p, hand);
        return useResult(level, actor, p, hand) != null;
    }

    /**
     * 활·쇠뇌·삼지창의 바닐라 {@code Item#use} 결과(서버 쪽): 쓰기 시작했거나 장전된 쇠뇌를 쐈으면 "CONSUME", 아니면 "FAIL". 셋이 아니면
     * 아무것도 하지 않고 null(낚싯대 포함).
     */
    public static String useResult(ChunkLevel level, BlockActor actor, Player p, int hand) {
        ItemStack weapon = actor.itemInHand(hand);
        if (Tridents.isTrident(weapon)) return Tridents.use(level, actor, p, hand) ? "CONSUME" : "FAIL";
        if (isBow(weapon)) {   // BowItem#use: 탄약이 있거나 무한 재료면 시작, 아니면 fail
            boolean has = !projectile(p, actor, weapon).stack().isEmpty();
            if (!p.hasInfiniteMaterials() && !has && !p.vitals().env().gameEvents().bowWithoutArrow(p, hand)) return "FAIL";
            start(p, hand, BOW_USE_TICKS);
            return "CONSUME";
        }
        if (!isCrossbow(weapon)) return null;
        if (isCharged(weapon)) {   // CrossbowItem#use: 장전돼 있으면 쏘고 consume(플러그인이 모두 취소해도 consume)
            performShooting(level, actor, p, hand, Crossbow.containsFirework(weapon) ? 1.6F : 3.15F, 1.0F);
            return "CONSUME";
        }
        if (projectile(p, actor, weapon).stack().isEmpty()) return "FAIL";
        p.crossbowStartSound = false;
        p.crossbowMidSound = false;
        start(p, hand, crossbowUseDuration(weapon));
        return "CONSUME";
    }

    static void start(Player p, int hand, int ticks) {
        p.startUsingItem(hand, ticks);
    }

    // ------------------------------------------------------------------ 사용 중(LivingEntity.updateUsingItem)

    /** 틱마다: onUseTick(남은 틱) 후 하나 줄인다. 활은 72000틱이 다 되면 그냥 끝(쇠뇌는 놓을 때까지 계속). */
    public static void tick(Player p, ChunkLevel level, ItemStack stack) {
        onUseTick(p, level, stack, p.usingTicks);
        if (--p.usingTicks == 0 && (isBow(stack) || Tridents.isTrident(stack))) p.stopUsingItem();
    }

    /** CrossbowItem.onUseTick: 장전 진행 0.2·0.5 에서 시작·중간 소리(한 번씩). */
    static void onUseTick(Player p, ChunkLevel level, ItemStack stack, int remaining) {
        if (!isCrossbow(stack) || level == null) return;
        String[] sounds = chargingSounds(stack);
        float progress = (float) (crossbowUseDuration(stack) - remaining) / Crossbow.chargeDuration(stack);
        if (progress < 0.2F) {
            p.crossbowStartSound = false;
            p.crossbowMidSound = false;
        }
        if (progress >= 0.2F && !p.crossbowStartSound) {
            p.crossbowStartSound = true;
            level.playSound(null, p.x(), p.y(), p.z(), sounds[0], "players", 0.5F, 1.0F);
        }
        if (progress >= 0.5F && sounds[1] != null && !p.crossbowMidSound) {
            p.crossbowMidSound = true;
            level.playSound(null, p.x(), p.y(), p.z(), sounds[1], "players", 0.5F, 1.0F);
        }
    }

    // ------------------------------------------------------------------ 놓기(releaseUsing)

    /** ServerPlayer.releaseUsingItem: 쓰던 손의 활·쇠뇌에 releaseUsing(남은 틱), 쇠뇌는 한 번 더 사용 틱, 그리고 사용 끝. */
    public static void release(ChunkLevel level, BlockActor actor, Player p) {
        int hand = p.usingHand;
        if (hand < 0) return;
        ItemStack weapon = actor.itemInHand(hand);
        int remaining = p.usingTicks;
        if (isBow(weapon)) bowRelease(level, actor, p, hand, remaining);
        else if (Tridents.isTrident(weapon)) Tridents.release(level, actor, p, hand, remaining);
        else if (isCrossbow(weapon)) {
            crossbowRelease(level, actor, p, hand, remaining);
            tick(p, level, actor.itemInHand(hand));
        }
        p.stopUsingItem();
    }

    /** BowItem.getPowerForTime: (t² + 2t)/3, t = 틱/20, 최대 1. */
    public static float bowPower(int ticks) {
        float f = ticks / 20.0F;
        f = (f * f + f * 2.0F) / 3.0F;
        if (f > 1.0F) f = 1.0F;
        return f;
    }

    /**
     * BowItem.releaseUsing(Paper): 화살을 만들어 쏘고 힘·밀어내기·화염을 화살에 싣는다 → EntityShootBowEvent → 내구도 1 → 월드에 넣고 소리 →
     * 무한·창조가 아니면 화살을 하나 줄인다 → 통계. 취소하거나 월드에 못 넣으면 거기서 끝난다(화살은 줄지 않는다).
     */
    static void bowRelease(ChunkLevel level, BlockActor actor, Player p, int hand, int remaining) {
        ItemStack bow = actor.itemInHand(hand);
        boolean instabuild = p.hasInfiniteMaterials();
        boolean free = instabuild || ItemTools.enchantmentLevel(bow, "minecraft:infinity") > 0;
        Ammo found = projectile(p, actor, bow);
        float power = bowPower(BOW_USE_TICKS - remaining);
        if (found.stack().isEmpty() && !free) return;
        ItemStack ammo = found.stack().isEmpty() ? stack("arrow") : found.stack();
        if (power < 0.1) return;
        String name = ItemTools.itemName(ammo);
        boolean keep = free && name.equals("minecraft:arrow");
        AbstractArrow arrow = createArrow(level, p, ammo);
        arrow.shootFromRotation(p.pitch(), p.yaw(), 0.0F, power * 3.0F, 1.0F, p.motion().velocity(), p.onGround());
        if (power == 1.0F) arrow.setCritArrow(true);
        int powerLevel = ItemTools.enchantmentLevel(bow, "minecraft:power"), punch = ItemTools.enchantmentLevel(bow, "minecraft:punch");
        if (powerLevel > 0) arrow.setBaseDamage(arrow.getBaseDamage() + powerLevel * 0.5 + 0.5);
        if (punch > 0) arrow.setKnockback(punch);
        if (ItemTools.enchantmentLevel(bow, "minecraft:flame") > 0) arrow.igniteForSeconds(100.0F);
        var shot = level.gameEvents().entityShootBow(p, bow, ammo, arrow, hand, power, !keep);
        if (shot.cancelled()) {
            org.domi.furnace.server.plugin.ClientResync.inventory(p);   // 클라이언트는 화살을 이미 줄여 놓았다
            return;
        }
        keep = !shot.consume();
        BlockBreaking.hurtAndBreak(level, actor, hand, bow, 1, org.domi.furnace.api.event.entity.ItemDamageCause.RANGED_WEAPON, null);
        if (keep || instabuild && (name.equals("minecraft:spectral_arrow") || name.equals("minecraft:tipped_arrow"))) arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        if (!level.addFreshEntity(arrow)) {
            org.domi.furnace.server.plugin.ClientResync.inventory(p);
            return;
        }
        level.playSound(null, p.x(), p.y(), p.z(), "entity.arrow.shoot", "players", 1.0F,
                1.0F / (level.random().nextFloat() * 0.4F + 1.2F) + power * 0.5F);
        if (!keep && !instabuild) setSlot(p, actor, found.windowSlot(), ammo, ammo.withCount(ammo.count() - 1));
        p.awardStat("minecraft:used:minecraft:bow", 1);
    }

    // ------------------------------------------------------------------ 쇠뇌

    /** CrossbowItem.getUseDuration: 장전 시간 + 3. */
    public static int crossbowUseDuration(ItemStack crossbow) { return Crossbow.chargeDuration(crossbow) + 3; }

    /** {시작 소리, 중간 소리}: 빠른 장전 1~3 은 단계별 시작 소리, 중간 소리는 빠른 장전이 없을 때만. */
    private static String[] chargingSounds(ItemStack crossbow) {
        int q = ItemTools.enchantmentLevel(crossbow, "minecraft:quick_charge");
        return new String[] {q >= 1 && q <= 3 ? "item.crossbow.quick_charge_" + q : "item.crossbow.loading_start", q == 0 ? "item.crossbow.loading_middle" : null};
    }

    public static boolean isCharged(ItemStack crossbow) { return Crossbow.isCharged(crossbow); }

    /** CrossbowItem.releaseUsing: 다 당겼고 비었으면 장전하고 끝 소리. */
    static void crossbowRelease(ChunkLevel level, BlockActor actor, Player p, int hand, int remaining) {
        ItemStack weapon = actor.itemInHand(hand);
        int ticks = crossbowUseDuration(weapon) - remaining;
        float power = Math.min(1.0F, (float) ticks / Crossbow.chargeDuration(weapon));
        if (power >= 1.0F && !isCharged(weapon)) {
            int load = level.gameEvents().loadCrossbow(p, weapon, hand);   // Paper EntityLoadCrossbowEvent
            if (load < 0 || !tryLoad(actor, p, hand, load == 1)) {   // 클라이언트가 먼저 장전한 것을 되돌린다
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return;
            }
            level.playSound(null, p.x(), p.y(), p.z(), "item.crossbow.loading_end", "players", 1.0F, 1.0F / (level.random().nextFloat() * 0.5F + 1.0F) + 0.2F);
        }
    }

    /** CrossbowItem.tryLoadProjectiles 와 setCharged: 탄약을 쇠뇌에 담고 장전 표시를 켠다. consume 이 거짓이면(플러그인) 창조 모드처럼 줄이지 않는다. */
    private static boolean tryLoad(BlockActor actor, Player p, int hand, boolean consume) {
        Ammo ammo = projectile(p, actor, actor.itemInHand(hand));
        boolean creative = !consume || p.hasInfiniteMaterials();
        ItemStack stack = ammo.stack().isEmpty() && creative ? stack("arrow") : ammo.stack();
        if (stack.isEmpty()) return false;
        if (!creative) setSlot(p, actor, ammo.windowSlot(), stack, stack.withCount(stack.count() - 1));
        actor.setItemInHand(hand, Crossbow.load(actor.itemInHand(hand), stack, creative));
        return true;
    }

    /**
     * CrossbowItem.performShooting(Paper): 소리 높이를 먼저 뽑고 가운데·왼쪽 10도·오른쪽 10도로 쏜다. 발마다 EntityShootBowEvent → 내구도(폭죽 3, 화살 1) →
     * 월드에 넣기 → 소리이고, 취소되거나 못 넣으면 그 발만 빠진다. 끝나면 shot_crossbow·사용 통계를 올리고 장전을 비운다.
     */
    static void performShooting(ChunkLevel level, BlockActor actor, Player p, int hand, float speed, float inaccuracy) {
        List<ItemStack> list = Crossbow.chargedProjectiles(actor.itemInHand(hand));
        float[] pitches = Crossbow.shotPitches(p.random());
        for (int i = 0; i < list.size() && i < Crossbow.ANGLES.length; i++) {
            ItemStack ammo = list.get(i);
            if (ammo.isEmpty()) continue;
            float angle = Crossbow.ANGLES[i];
            Projectile proj = Crossbow.projectile(level, p, actor.itemInHand(hand), ammo, p.hasInfiniteMaterials() || angle != 0.0F);
            float[] up = viewVector(p.pitch() - 90.0F, p.yaw());
            float[] d = rotate(viewVector(p.pitch(), p.yaw()), angle * (float) (Math.PI / 180.0), up);
            proj.shoot(d[0], d[1], d[2], speed, inaccuracy);
            if (level.gameEvents().entityShootBow(p, actor.itemInHand(hand), ammo, proj, hand, pitches[i], true).cancelled()) continue;
            BlockBreaking.hurtAndBreak(level, actor, hand, actor.itemInHand(hand), Crossbow.isFirework(ammo) ? 3 : 1, org.domi.furnace.api.event.entity.ItemDamageCause.RANGED_WEAPON, null);
            if (!level.addFreshEntity(proj)) {
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                continue;
            }
            level.playSound(null, p.x(), p.y(), p.z(), "item.crossbow.shoot", "players", 1.0F, pitches[i]);
        }
        ItemStack after = actor.itemInHand(hand);   // 부서졌으면 빈 스택(바닐라도 줄어든 같은 스택을 본다)
        var shotItem = org.domi.furnace.server.ServerCore.lootStackOf(after);
        p.triggerAdvancement(a -> a.triggerItem("minecraft:shot_crossbow", shotItem));
        p.awardStat("minecraft:used:" + ItemTools.itemName(after), 1);
        if (!after.isEmpty()) actor.setItemInHand(hand, Crossbow.setCharged(Crossbow.clearChargedProjectiles(after), false));
    }

    // ------------------------------------------------------------------ 화살 만들기

    /** ArrowItem·SpectralArrowItem.createArrow: 쏜 쪽 눈 − 0.1 에서 시작. 화살이 아닌 것은 보통 화살로, 물약 화살은 효과를 싣는다. */
    static AbstractArrow createArrow(ChunkLevel level, Targetable owner, ItemStack ammo) {
        if (ItemTools.itemName(ammo).equals("minecraft:spectral_arrow")) {
            SpectralArrow spectral = new SpectralArrow(level, level.nextEntityId());
            spectral.startAt(owner);
            return spectral;
        }
        Arrow arrow = new Arrow(level, level.nextEntityId());
        arrow.startAt(owner);
        arrow.setEffectsFromItem(ammo);
        return arrow;
    }

    /**
     * ProjectileUtil.getMobArrow(mob, mob.getProjectile(활), power, 활): 다른 손에 든 화살(없으면 보통 화살)로 만들고, 피해량은 난이도와 power 로 정한 뒤
     * 몹 장비의 힘·밀어내기·화염을 더한다. 몹은 든 화살을 쓰지 않는다.
     */
    static AbstractArrow mobBowArrow(Mob mob, float power) {
        ItemStack main = mob.getItemBySlot(EquipmentSlot.MAINHAND), off = mob.getItemBySlot(EquipmentSlot.OFFHAND);
        ItemStack ammo = isArrow(off) ? off : isArrow(main) ? main : new ItemStack(ItemContext.id("minecraft:item", "arrow"), 1);
        AbstractArrow arrow = createArrow(mob.level(), mob, ammo);
        arrow.setEnchantmentEffectsFromEntity(mob, power);
        return arrow;
    }

    /** Entity.calculateViewVector(xRot, yRot) — float 성분. */
    static float[] viewVector(float xRot, float yRot) {
        float f = xRot * (float) (Math.PI / 180.0), g = -yRot * (float) (Math.PI / 180.0);
        float h = Mth.cos(g), i = Mth.sin(g), j = Mth.cos(f), k = Mth.sin(f);
        return new float[] {i * j, -k, h * j};
    }

    /** JOML: new Quaternionf().setAngleAxis(angle, ax, ay, az)(double 판) 후 Vector3f.rotate(q). */
    static float[] rotate(float[] v, float angle, float[] axis) {
        double half = angle * 0.5;
        double s = Math.sin(half);
        float qx = (float) (axis[0] * s), qy = (float) (axis[1] * s), qz = (float) (axis[2] * s);
        float qw = (float) cosFromSin(s, half);
        float xx = qx * qx, yy = qy * qy, zz = qz * qz, ww = qw * qw;
        float xy = qx * qy, xz = qx * qz, yz = qy * qz, xw = qx * qw, zw = qz * qw, yw = qy * qw;
        float k = 1 / (xx + yy + zz + ww);
        float x = v[0], y = v[1], z = v[2];
        return new float[] {
            Math.fma((xx - yy - zz + ww) * k, x, Math.fma(2 * (xy - zw) * k, y, (2 * (xz + yw) * k) * z)),
            Math.fma(2 * (xy + zw) * k, x, Math.fma((yy - xx - zz + ww) * k, y, (2 * (yz - xw) * k) * z)),
            Math.fma(2 * (xz - yw) * k, x, Math.fma(2 * (yz + xw) * k, y, ((zz - xx - yy + ww) * k) * z))};
    }

    /**
     * JOML Vector3f.rotateAxis(angle, ax, ay, az) 제자리 판(1.10.x): 단위 사원수 (axis × sin(angle/2), cos) 로 v 를 돌린다.
     * 몹 쇠뇌의 getProjectileShotVector 가 쓴다.
     */
    static float[] rotateAxis(float[] v, float angle, float ax, float ay, float az) {
        float hangle = angle / 2.0F;
        float sinAngle = (float) Math.sin(hangle);
        float qx = ax * sinAngle, qy = ay * sinAngle, qz = az * sinAngle;
        float qw = cosFromSinF(sinAngle, hangle);
        float w2 = qw * qw, x2 = qx * qx, y2 = qy * qy, z2 = qz * qz, zw = qz * qw, xy = qx * qy, xz = qx * qz, yw = qy * qw, yz = qy * qz, xw = qx * qw;
        float x = v[0], y = v[1], z = v[2];
        return new float[] {
            (w2 + x2 - z2 - y2) * x + (-zw + xy - zw + xy) * y + (yw + xz + xz + yw) * z,
            (xy + zw + zw + xy) * x + (y2 - z2 + w2 - x2) * y + (yz + yz - xw - xw) * z,
            (xz - yw + xz - yw) * x + (yz + yz + xw + xw) * y + (z2 - y2 - x2 + w2) * z};
    }

    /** JOML Math.cosFromSin(float, float)(빠른 수학 꺼짐). */
    private static float cosFromSinF(float sin, float angle) {
        float cos = (float) Math.sqrt(1.0F - sin * sin);
        float a = angle + (float) (Math.PI * 0.5);
        float b = a - (int) (a / (float) (Math.PI * 2)) * (float) (Math.PI * 2);
        if (b < 0.0F) b = (float) (Math.PI * 2) + b;
        if (b >= (float) Math.PI) return -cos;
        return cos;
    }

    /** JOML Math.cosFromSin(double, double)(빠른 수학 꺼짐). */
    private static double cosFromSin(double sin, double angle) {
        double cos = Math.sqrt(1.0 - sin * sin);
        double a = angle + Math.PI * 0.5;
        double b = a - (int) (a / (Math.PI * 2)) * (Math.PI * 2);
        if (b < 0.0) b = Math.PI * 2 + b;
        if (b >= Math.PI) return -cos;
        return cos;
    }
}
