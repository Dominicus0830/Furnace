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

    /** getTridentSpinAttackStrength: 급류 1.5 + 0.75 × (레벨 − 1). */
    static float spinStrength(ItemStack s) {
        int lvl = ItemTools.enchantmentLevel(s, "minecraft:riptide");
        return lvl > 0 ? 1.5F + 0.75F * (lvl - 1) : 0.0F;
    }

    /** startAutoSpinAttack(20, 8.0F, stack). */
    public static final int SPIN_TICKS = 20;
    public static final float SPIN_DAMAGE = 8.0F;

    /** Entity.isInWaterOrRain: 물에 닿았거나(지난 틱) 발 칸·머리 높이 칸에 비가 온다. */
    public static boolean isInWaterOrRain(ChunkLevel level, Player p) {
        if (p.wasTouchingWater) return true;
        if (level == null) return false;
        var pos = p.blockPosition();
        return level.isRainingAt(pos)
                || level.isRainingAt(new org.domi.furnace.server.block.Pos(pos.x(), (int) Math.floor(p.boundingBox().maxY()), pos.z()));
    }

    /** 급류 레벨별 소리(trident_sound 효과: riptide_1..3). 급류가 없으면 던지는 소리. */
    static String sound(ItemStack s) {
        int lvl = ItemTools.enchantmentLevel(s, "minecraft:riptide");
        if (lvl <= 0) return "item.trident.throw";
        return "item.trident.riptide_" + Math.min(lvl, 3);
    }

    /** use: 너무 닳았거나 급류인데 물·비 밖이면 실패(false), 아니면 쓰기 시작(true). */
    static boolean use(ChunkLevel level, BlockActor actor, Player p, int hand) {
        ItemStack s = actor.itemInHand(hand);
        if (ItemTools.nextDamageWillBreak(s)) return false;
        if (spinStrength(s) > 0.0F && !isInWaterOrRain(level, p)) return false;
        RangedWeapons.start(p, hand, USE_TICKS);
        return true;
    }

    /**
     * releaseUsing: 10틱 이상이고 (급류가 아니거나 물·비 안)이고 너무 닳지 않았으면 내구도 1. 급류가 아니면 ThrownTrident 를
     * shootFromRotation(0, 2.5, 1)·창조 전용 줍기·소리·손에서 뺀다. 급류면 통계, 회전 공격을 시작하고 그 레벨 소리. 쏘거나 돌진했으면 true.
     * 돌진 밀기(push)와 땅에서 1.2 띄우기 move 를 서버 속도 그림자에도 한다(위치는 다음 이동 패킷이 덮지만 천장 충돌의 속도 영향은 반영).
     */
    static boolean release(ChunkLevel level, BlockActor actor, Player p, int hand, int remaining) {
        int ticks = USE_TICKS - remaining;
        if (ticks < THROW_THRESHOLD) return false;
        ItemStack s = actor.itemInHand(hand);
        float spin = spinStrength(s);
        if (spin > 0.0F && !isInWaterOrRain(level, p)) return false;
        if (ItemTools.nextDamageWillBreak(s)) return false;
        String sound = sound(s);
        ItemStack original = s;
        BlockBreaking.hurtWithoutBreaking(level, actor, hand, s, 1, org.domi.furnace.api.event.entity.ItemDamageCause.RANGED_WEAPON);
        ItemStack cur = actor.itemInHand(hand);
        if (spin == 0.0F) {
            ItemStack one = cur.withCount(1);   // consumeAndReturn(1): 겹친 삼지창도 하나만 던진다
            var t = new ThrownTrident(level, level.nextEntityId(), p, one);
            t.shootFromRotation(p.pitch(), p.yaw(), 0.0F, SHOOT_POWER, 1.0F, p.knownMovement(), p.onGround());
            if (p.hasInfiniteMaterials()) t.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            var launch = level.gameEvents().playerLaunchProjectile(p, original, t);   // Paper PlayerLaunchProjectileEvent: 월드에 넣기 전
            if (launch.cancelled() || !t.spawnInto(level, one)) {   // 플러그인이 던지기를 취소: 내구도도 쓰지 않는다
                actor.setItemInHand(hand, original);
                org.domi.furnace.server.plugin.ClientResync.inventory(p);
                return false;
            }
            level.playSound(null, t, sound, "players", 1.0F, 1.0F);
            if (!launch.consume()) actor.setItemInHand(hand, original);   // consumeItem 을 끄면 내구도도 쓰지 않고 손에 그대로
            else if (!p.hasInfiniteMaterials()) actor.setItemInHand(hand, cur.count() > 1 ? cur.withCount(cur.count() - 1) : ItemStack.EMPTY);
            return true;   // 1.21.3: 던지면 사용 통계가 오르지 않는다
        }
        p.awardStat("minecraft:used:minecraft:trident", 1);
        // 돌진 밀기: 바닐라 서버도 player.push(방향 × 세기) 를 한다(속도만 — 패킷 없음). 땅에서 1.2 띄우는 move 는 아래에서 그림자로
        float g = p.yaw(), h = p.pitch();
        float j = -Mth.sin(g * (float) (Math.PI / 180.0)) * Mth.cos(h * (float) (Math.PI / 180.0));
        float k = -Mth.sin(h * (float) (Math.PI / 180.0));
        float l = Mth.cos(g * (float) (Math.PI / 180.0)) * Mth.cos(h * (float) (Math.PI / 180.0));
        float mm = (float) Math.sqrt(j * j + k * k + l * l);
        j *= spin / mm;
        k *= spin / mm;
        l *= spin / mm;
        level.gameEvents().playerRiptide(p, cur, j, k, l);   // Paper PlayerRiptideEvent: 밀기 전
        p.addDeltaMovement((double) j, (double) k, (double) l);
        p.startAutoSpinAttack(SPIN_TICKS, SPIN_DAMAGE, cur);
        if (p.onGround()) p.runOnOwnerOrNow(() -> p.motion().moveOnce(level, 0.0, 1.1999999F, 0.0));   // TridentItem: 땅이면 move(SELF, (0, 1.2, 0))
        level.playSound(null, p, sound, "players", 1.0F, 1.0F);
        return true;
    }

    /**
     * LivingEntity.aiStep 의 회전 공격: 남은 틱을 하나 줄이고 checkAutoSpinAttack(이동 전·후 상자를 합친 곳)에서 처음 만난 생물을
     * doAutoAttackOnTouch(= Player.attack, 피해는 autoSpinAttackDmg) 하고 끝낸다. 끝나면 회전 비트를 끈다.
     * 되튕김(속도 × -0.2)과 벽 충돌로 끝나는 것은 클라이언트 이동이라 서버는 보지 않는다.
     */
    public static void tickSpin(PlayerMelee.World w, Player p, java.util.function.Consumer<Targetable> attack) {
        if (p.autoSpinAttackTicks <= 0) return;
        p.autoSpinAttackTicks--;
        double[] mv = p.knownMovement();
        var now = p.boundingBox();
        var box = new org.domi.furnace.server.entity.AABB(Math.min(now.minX(), now.minX() - mv[0]), Math.min(now.minY(), now.minY() - mv[1]),
                Math.min(now.minZ(), now.minZ() - mv[2]), Math.max(now.maxX(), now.maxX() - mv[0]), Math.max(now.maxY(), now.maxY() - mv[1]),
                Math.max(now.maxZ(), now.maxZ() - mv[2]));
        Targetable hit = null;
        if (w.level() != null) {
            for (Entity e : w.level().getEntities(null, box, e -> true)) if (e instanceof LivingEntity le) { hit = le; break; }
        }
        if (hit == null) {
            for (Player o : w.players()) if (o != p && o.isAlive() && o.gameMode() != org.domi.furnace.server.world.GameMode.SPECTATOR && o.boundingBox().intersects(box)) { hit = o; break; }
        }
        if (hit != null) {
            attack.accept(hit);
            p.autoSpinAttackTicks = 0;
        }
        if (p.autoSpinAttackTicks <= 0) {
            p.autoSpinAttackDmg = 0.0F;
            p.autoSpinAttackItem = null;
        }
    }
}
