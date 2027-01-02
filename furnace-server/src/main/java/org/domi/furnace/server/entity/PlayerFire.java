// 바닐라 Entity.baseTick·applyEffectsFromBlocks 의 불·얼기 부분을 플레이어에게: 불붙은 동안 20틱마다 1 피해, 칸 순회의 효과(불·용암·물·가루눈),
// 비에 꺼짐, 타지 않게 되면 면역 틱(−20)으로 되돌리고 꺼지는 소리. 공유 플래그 0(불)은 Player.sharedFlags 가 isOnFire 로 만든다.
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

    /** baseTick: 불붙었으면 피해·감소, 용암 속이면 낙하 거리 절반. */
    public static void tick(Player p, ChunkLevel level) {
        if (p.vitals().isDeadOrDying() || p.gameMode() == GameMode.SPECTATOR) return;
        boolean inLava = level != null && isInLava(level, p);
        int rem = p.remainingFireTicks();
        if (rem > 0) {
            if (rem % 20 == 0 && !inLava) p.vitals().hurt(DamageType.byKey("on_fire"), 1.0F);
            p.setRemainingFireTicks(rem - 1);
        }
        if (inLava) {
            p.vitals().setFallDistance(p.vitals().fallDistance() * 0.5F);
        } else {
            p.lastLavaContact = null;   // Paper Entity.baseTick
        }
    }

    /** 칸 순회의 효과 하나(바닐라 InsideBlockEffectType). */
    public static void apply(Player p, InsideBlockEffectApplier.Type type, Pos at, org.domi.furnace.server.block.RandomSource levelRandom) {
        switch (type) {
            case FREEZE -> {
                p.markInPowderSnow();
                p.vitals().freezeStep();
            }
            case FIRE_IGNITE -> fireIgnite(p, at, levelRandom);
            case LAVA_IGNITE -> lavaIgnite(p);
            case EXTINGUISH -> p.clearFire();
        }
    }

    /** Entity.lavaIgnite: 15초 불붙이기. */
    static void lavaIgnite(Player p) {
        // Paper: 아직 불붙지 않았으면 EntityCombustByBlockEvent(용암 칸, 15초), 아니면 이벤트 없이 15초
        if (p.remainingFireTicks() <= 0) {
            float d = Combust.event(p.gameEvents(), p, 15.0F, null, p.lastLavaContact, true);
            if (!Float.isNaN(d)) p.igniteForSeconds(d, false);
        } else {
            p.igniteForSeconds(15.0F, false);
        }
    }

    /** Entity.lavaHurt: 용암 피해 4(피해가 들어갔으면 타는 소리). */
    public static void lavaHurt(Player p, ChunkLevel level) {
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

    /** BaseFireBlock.fireIgnite(플레이어): 불 틱 +1(이미 타면 레벨 난수로 1~2), 0 이상이면 8초 불붙이기. */
    private static void fireIgnite(Player p, Pos at, org.domi.furnace.server.block.RandomSource levelRandom) {
        p.setRemainingFireTicks(p.remainingFireTicks() + (p.remainingFireTicks() < 0 ? 1 : 1 + levelRandom.nextInt(2)));
        if (p.remainingFireTicks() >= 0) {
            // Paper EntityCombustByBlockEvent(불 칸, 8초): 취소면 1 을 뺀다
            float d = Combust.event(p.gameEvents(), p, 8.0F, null, at, true);
            if (Float.isNaN(d)) p.setRemainingFireTicks(p.remainingFireTicks() - 1);
            else p.igniteForSeconds(d, false);
        }
    }

    /**
     * 칸 순회의 끝(Entity.applyEffectsFromBlocks): 비를 맞으면 끄고, 순회 앞에 타거나 얼어 있다가 풀렸으면 소리, 타지 않고 불 틱이 늘지도 않았으면
     * 면역 값(−20)으로 둔다.
     */
    public static void afterBlocks(Player p, ChunkLevel level, boolean wasOnFire, boolean wasFreezing, int fireBefore, double px, double py, double pz) {
        if (p.vitals().isDeadOrDying()) return;
        if (isInRain(level, p, px, py, pz)) p.clearFire();
        if (wasOnFire && !p.isOnFire() || wasFreezing && p.vitals().ticksFrozen() <= 0) extinguishedSound(p, level);
        if (!p.isOnFire() && p.remainingFireTicks() <= fireBefore) p.setRemainingFireTicks(-Player.FIRE_IMMUNE_TICKS);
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

    /** Entity.extinguishFire: 타고 있었으면 소리를 내고 끈다. */
    static void extinguishFire(Player p, ChunkLevel level) {
        if (p.isOnFire()) extinguishedSound(p, level);
        p.clearFire();
    }

    private static void extinguishedSound(Player p, ChunkLevel level) {
        var r = level.random();
        Shields.playSoundExceptSelf(p, level, "minecraft:entity.generic.extinguish_fire", 0.7F, 1.6F + (r.nextFloat() - r.nextFloat()) * 0.4F);
    }
}
