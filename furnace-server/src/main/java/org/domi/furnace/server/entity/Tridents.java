// 바닐라 TridentItem: 오래 쓰기(72000틱) 시작, 놓을 때 10틱 이상 당겼으면 던진다(속도 2.5, 흩어짐 1, 내구도 1).
// 급류: 물·비 안에서만 쓰고, 놓으면 돌진(서버 속도에 push) + 20틱 회전 공격(피해 8)과 riptide 소리.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.entity.ai.control.Mth;
import org.domi.furnace.server.block.BlockBreaking;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.item.ItemTools;

public final class Tridents {
    private Tridents() {}

    public static final int USE_TICKS = 72000, THROW_THRESHOLD = 10;
    public static final float SHOOT_POWER = 2.5F;

    public static boolean isTrident(ItemStack s) { return ItemTools.itemName(s).equals("minecraft:trident"); }

    /** isTooDamagedToUse: 피해 ≥ 최대 − 1. */
    static boolean tooDamaged(ItemStack s) { return ItemTools.damage(s) >= ItemTools.maxDamage(s) - 1; }

    static int riptide(ItemStack s) { return ItemTools.enchantmentLevel(s, "minecraft:riptide"); }

    /** startAutoSpinAttack(20, 8.0F, stack). */
    public static final int SPIN_TICKS = 20;

    /** Entity.isInWaterOrRain: 물에 닿았거나(지난 틱) 발 칸·머리 높이 칸에 비가 온다. */
    public static boolean isInWaterOrRain(ChunkLevel level, Player p) {
        if (p.wasTouchingWater) return true;
        if (level == null) return false;
        var pos = p.blockPosition();
        return level.isRainingAt(pos)
                || level.isRainingAt(new org.domi.furnace.server.block.Pos(pos.x(), (int) Math.floor(p.boundingBox().maxY()), pos.z()));
    }

    /** use: 너무 닳았거나 급류인데 물·비 밖이면 실패(false), 아니면 쓰기 시작(true). */
    static boolean use(ChunkLevel level, BlockActor actor, Player p, int hand) {
        ItemStack s = actor.itemInHand(hand);
        if (tooDamaged(s)) return false;
        if (riptide(s) > 0 && !isInWaterOrRain(level, p)) return false;
        RangedWeapons.start(p, hand, USE_TICKS);
        return true;
    }

    /**
     * releaseUsing(Paper): 10틱 이상이고 급류가 아니거나 물·비 안이면 — 급류가 아니면 ThrownTrident 를 shootFromRotation(0, 2.5, 1)로 던지고(월드에 넣은 뒤
     * 내구도 1, 손에서 뺀다), 급류면 내구도 1 을 쓰고 보는 쪽으로 밀며 회전 공격을 시작한다. 땅에서 1.2 띄우는 move 는 서버 속도 그림자에 한다.
     */
    static void release(ChunkLevel level, BlockActor actor, Player p, int hand, int remaining) {
        if (USE_TICKS - remaining < THROW_THRESHOLD) return;
        ItemStack s = actor.itemInHand(hand);
        int riptide = riptide(s);
        if (riptide > 0 && !isInWaterOrRain(level, p)) return;
        if (riptide == 0) {
            var t = new ThrownTrident(level, level.nextEntityId(), p, s);
            t.shootFromRotation(p.pitch(), p.yaw(), 0.0F, SHOOT_POWER, 1.0F, p.motion().velocity(), p.onGround());
            if (p.hasInfiniteMaterials()) t.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            var launch = level.gameEvents().playerLaunchProjectile(p, s, t);   // Paper PlayerLaunchProjectileEvent: 월드에 넣기 전
            if (launch.cancelled() || !level.addFreshEntity(t)) {
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return;
            }
            if (launch.consume()) BlockBreaking.hurtAndBreak(level, actor, hand, s, 1, org.domi.furnace.api.event.entity.ItemDamageCause.RANGED_WEAPON, null);
            t.setTridentItem(actor.itemInHand(hand));   // Paper: 닳은 뒤의 삼지창이 날아간다
            level.playSound(null, t, "item.trident.throw", "players", 1.0F, 1.0F);
            if (launch.consume() && !p.hasInfiniteMaterials()) actor.setItemInHand(hand, ItemStack.EMPTY);
        } else {
            BlockBreaking.hurtAndBreak(level, actor, hand, s, 1, org.domi.furnace.api.event.entity.ItemDamageCause.RANGED_WEAPON, null);
        }
        p.awardStat("minecraft:used:minecraft:trident", 1);
        if (riptide > 0) {
            float g = p.yaw(), h = p.pitch();
            float j = -Mth.sin(g * (float) (Math.PI / 180.0)) * Mth.cos(h * (float) (Math.PI / 180.0));
            float k = -Mth.sin(h * (float) (Math.PI / 180.0));
            float l = Mth.cos(g * (float) (Math.PI / 180.0)) * Mth.cos(h * (float) (Math.PI / 180.0));
            float len = (float) Math.sqrt(j * j + k * k + l * l);
            float strength = 3.0F * ((1.0F + riptide) / 4.0F);
            j *= strength / len;
            k *= strength / len;
            l *= strength / len;
            level.gameEvents().playerRiptide(p, actor.itemInHand(hand), j, k, l);   // Paper PlayerRiptideEvent: 밀기 전
            p.addDeltaMovement((double) j, (double) k, (double) l);
            p.startAutoSpinAttack(SPIN_TICKS);
            if (p.onGround()) p.runOnOwnerOrNow(() -> p.motion().moveOnce(level, 0.0, 1.1999999F, 0.0));   // TridentItem: 땅이면 move(SELF, (0, 1.2, 0))
            level.playSound(null, p, "item.trident.riptide_" + Math.min(riptide, 3), "players", 1.0F, 1.0F);
        }
    }

    /**
     * LivingEntity.aiStep 의 회전 공격: 남은 틱을 하나 줄이고 checkAutoSpinAttack(이동 전·후 상자를 합친 곳)에서 처음 만난 생물을
     * doAutoAttackOnTouch(= Player.attack) 하고 끝낸다. 끝나면 회전 비트를 끈다.
     * 맞히면 속도 × -0.2, 상자에 아무것도 없는데 옆으로 막혔으면 거기서 끝난다.
     */
    public static void tickSpin(PlayerMelee.World w, Player p, java.util.function.Consumer<Targetable> attack) {
        if (p.autoSpinAttackTicks <= 0) return;
        p.autoSpinAttackTicks--;
        var m = p.motion();
        double dx = m.shadowMoved() ? m.shadowX() - p.x() : 0.0, dy = m.shadowMoved() ? m.shadowY() - p.y() : 0.0, dz = m.shadowMoved() ? m.shadowZ() - p.z() : 0.0;
        var now = p.boundingBox();
        var box = new org.domi.furnace.server.entity.AABB(now.minX() + Math.min(0.0, dx), now.minY() + Math.min(0.0, dy), now.minZ() + Math.min(0.0, dz),
                now.maxX() + Math.max(0.0, dx), now.maxY() + Math.max(0.0, dy), now.maxZ() + Math.max(0.0, dz));
        Targetable hit = null;
        boolean any = false;
        if (w.level() != null) {
            for (Entity e : w.level().getEntities(null, box, e -> true)) {
                any = true;
                if (e instanceof LivingEntity le) { hit = le; break; }
            }
        }
        if (hit == null) {
            for (Player o : w.players()) if (o != p && o.isAlive() && o.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && o.boundingBox().intersects(box)) { hit = o; break; }
        }
        if (hit != null) {
            attack.accept(hit);
            p.autoSpinAttackTicks = 0;
            m.setVelocity(m.vx() * -0.2, m.vy() * -0.2, m.vz() * -0.2);
        } else if (!any && m.horizontalCollision()) {
            p.autoSpinAttackTicks = 0;
        }
    }
}
