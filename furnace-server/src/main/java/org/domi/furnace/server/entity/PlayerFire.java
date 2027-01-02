// 바닐라 Entity.baseTick / move 의 불 부분을 플레이어에게: 불붙은 동안 20틱마다 1 피해, 물에 닿으면 꺼짐, 용암에 닿으면 15초 불 + 4 피해,
// 불·용암이 없으면 면역 틱(−20)으로 되돌리고, 비·물·가루눈·거품 기둥에서 불이 꺼지면 소리가 난다. 공유 플래그 0(불)은 Player.sharedFlags 가 isOnFire 로 만든다.
// 모두 소유 region 스레드에서 부른다. tick 은 매 틱(baseTick), afterBlocks 는 매 틱 칸 순회의 끝.
package org.domi.furnace.server.entity;

import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.ChunkLevel;
import org.domi.furnace.server.block.FluidTicker;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.world.GameMode;

public final class PlayerFire {
    private PlayerFire() {}

    private static final int BUBBLE_COLUMN = B.id("bubble_column");

    /** baseTick: 물에 닿으면 끄고, 불붙었으면 피해·감소, 용암 속이면 lavaHurt. s_inWater 는 이번 틱에 잰 물 접촉. */
    public static void tick(Player p, ChunkLevel level, boolean inWater) {
        if (p.vitals().isDeadOrDying() || p.gameMode() == GameMode.SPECTATOR) return;
        if (inWater) p.clearFire();   // updateInWaterStateAndDoWaterCurrentPushing: 물에 닿으면 clearFire
        boolean inLava = level != null && isInLava(level, p);
        int rem = p.remainingFireTicks();
        if (rem > 0) {
            if (rem % 20 == 0 && !inLava) p.vitals().hurt(DamageType.byKey("on_fire"), 1.0F);
            p.setRemainingFireTicks(rem - 1);
            // Entity.baseTick: 불붙어 있으면 얼음이 녹는다(레벨 이벤트 1009 = 불 꺼지는 소리)
            if (p.vitals().thawByFire() && level != null) level.levelEvent(null, 1009, p.blockPosition(), 1);
        }
        if (inLava) {
            p.vitals().thawByFire();   // LavaFluid.entityInside(1.21.9): 용암 속에서는 언 틱이 곧바로 0(소리 없음)
            lavaHurt(p, level);
            p.vitals().setFallDistance(p.vitals().fallDistance() * 0.5F);
        } else {
            p.lastLavaContact = null;   // Paper Entity.baseTick
        }
    }

    /** Entity.lavaHurt: 15초 불붙이고 용암 피해 4(피해가 들어갔으면 타는 소리). */
    public static void lavaHurt(Player p, ChunkLevel level) {
        // Paper: 아직 불붙지 않았으면 EntityCombustByBlockEvent(용암 칸, 15초), 아니면 이벤트 없이 15초
        if (p.remainingFireTicks() <= 0) {
            float d = Combust.event(p.gameEvents(), p, 15.0F, null, p.lastLavaContact, true);
            if (!Float.isNaN(d)) p.igniteForSeconds(d, false);
        } else {
            p.igniteForSeconds(15.0F, false);
        }
        // Paper: lava().directBlock(level, lastLavaContact) — 칸을 모르면(용암 가마솥) 블록 없는 EntityDamageByBlockEvent
        Pos at = p.lastLavaContact;
        boolean hurt = at == null ? p.vitals().hurt(DamageType.byKey("lava"), 4.0F)
                : org.domi.furnace.server.entity.damage.DamageContext.run(org.domi.furnace.server.entity.damage.DamageContext.Extras.block(at), () -> p.vitals().hurt(DamageType.byKey("lava"), 4.0F));
        if (hurt && level != null) {
            Shields.playSoundExceptSelf(p, level, "minecraft:entity.generic.burn", 0.4F, 2.0F + level.random().nextFloat() * 0.4F);
        }
    }

    /**
     * isInLava: 몸 상자(0.001 줄임)와 겹치는 용암 칸의 윗면이 상자 아래보다 높다(updateFluidHeightAndDoFluidPushing 의 높이 &gt; 0).
     * 같은 훑기에서 윗면이 상자 아래 이상인 마지막 용암 칸을 Paper lastLavaContact 로 남긴다(찾았을 때만).
     */
    static boolean isInLava(ChunkLevel level, Player p) {
        AABB box = p.boundingBox().deflate(0.001);
        int x0 = Entity.floor(box.minX()), x1 = (int) Math.ceil(box.maxX()), y0 = Entity.floor(box.minY()), y1 = (int) Math.ceil(box.maxY());
        int z0 = Entity.floor(box.minZ()), z1 = (int) Math.ceil(box.maxZ());
        if (!level.hasChunksAt(x0, z0, x1 - 1, z1 - 1)) return false;
        boolean in = false;
        for (int bx = x0; bx < x1; bx++) for (int by = y0; by < y1; by++) for (int bz = z0; bz < z1; bz++) {
            Pos pos = new Pos(bx, by, bz);
            int fluid = level.getFluidState(pos);
            if (!Fluids.isLava(fluid)) continue;
            double top = (float) by + FluidTicker.height(fluid, level, pos);
            if (top >= box.minY()) {
                p.lastLavaContact = pos;
                if (top - box.minY() > 0.0) in = true;
            }
        }
        return in;
    }

    /** BaseFireBlock.entityInside(플레이어): 불 틱 +1(0 이 되면 8초 붙임)과 불 속 피해(불 1, 영혼 불 2). */
    public static void fireInside(Player p, float fireDamage, Pos at, org.domi.furnace.server.block.RandomSource levelRandom) {
        // 플레이어는 이미 타는 중이면 레벨 난수로 1~2 를 더한다(BaseFireBlock.entityInside)
        p.setRemainingFireTicks(p.remainingFireTicks() + (p.remainingFireTicks() < 0 ? 1 : 1 + levelRandom.nextInt(2)));
        if (p.remainingFireTicks() >= 0) {
            // Paper EntityCombustByBlockEvent(불 칸, 8초): 취소면 1 을 뺀다
            float d = Combust.event(p.gameEvents(), p, 8.0F, null, at, true);
            if (Float.isNaN(d)) p.setRemainingFireTicks(p.remainingFireTicks() - 1);
            else p.igniteForSeconds(d, false);
        }
        p.vitals().hurt(DamageType.byKey("in_fire"), fireDamage);
    }

    /**
     * 칸 순회의 끝(Entity.applyEffectsFromBlocks): 지나온 칸에 불·용암이 없었으면 불 틱을 면역 값(−20)으로 두고, 불붙은 채 비·물·가루눈·거품 기둥에
     * 있으면 꺼진다(순회 앞의 move 때부터 타고 있었으면 소리).
     */
    public static void afterBlocks(Player p, ChunkLevel level, boolean burning, boolean wasOnFire, boolean inWater, double px, double py, double pz) {
        boolean fire = !burning && !p.vitals().isDeadOrDying();
        if (fire && p.remainingFireTicks() <= 0) p.setRemainingFireTicks(-Player.FIRE_IMMUNE_TICKS);
        if (!(fire && wasOnFire) && !p.isOnFire()) return;
        boolean wet = p.inPowderSnowThisTick() || inWater || isInRain(level, p, px, py, pz)
                || B.is(level.getBlockState(new Pos(Entity.floor(px), Entity.floor(py), Entity.floor(pz))), BUBBLE_COLUMN);
        if (!wet) return;
        if (fire && wasOnFire) extinguishedSound(p, level);
        if (p.isOnFire()) p.setRemainingFireTicks(-Player.FIRE_IMMUNE_TICKS);
    }

    /** Entity.isInRain: 발 칸이나 머리 위 칸에 비가 내린다. */
    public static boolean isInRain(ChunkLevel level, Player p) { return isInRain(level, p, p.x(), p.y(), p.z()); }

    /** Entity.isInBubbleColumn: 발 칸(inBlockState)이 거품 기둥. */
    public static boolean isInBubbleColumn(ChunkLevel level, Player p) {
        return B.is(level.getBlockState(new Pos(Entity.floor(p.x()), Entity.floor(p.y()), Entity.floor(p.z()))), BUBBLE_COLUMN);
    }

    static boolean isInRain(ChunkLevel level, Player p, double px, double py, double pz) {
        return level.isRainingAt(new Pos(Entity.floor(px), Entity.floor(py), Entity.floor(pz)))
                || level.isRainingAt(new Pos(Entity.floor(px), Entity.floor(p.boundingBox().maxY() + (py - p.y())), Entity.floor(pz)));
    }

    private static void extinguishedSound(Player p, ChunkLevel level) {
        var r = level.random();
        Shields.playSoundExceptSelf(p, level, "minecraft:entity.generic.extinguish_fire", 0.7F, 1.6F + (r.nextFloat() - r.nextFloat()) * 0.4F);
    }
}
