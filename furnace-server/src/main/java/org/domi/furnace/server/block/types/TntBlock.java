// 바닐라 TntBlock: 신호를 받거나 불·부싯돌로 점화되면 점화된 TNT 엔티티가 된다. unstable 이면 부수기만 해도 점화.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockBehavior;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Hit;
import org.domi.furnace.server.block.InteractionResult;
import org.domi.furnace.server.block.Orientation;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.entity.ItemStack;

@VanillaPort("net.minecraft.world.level.block.TntBlock")
public class TntBlock extends BlockBehavior {

    private static final Prop UNSTABLE = B.prop("unstable");

    public TntBlock(int block) { super(block); }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (!B.is(oldState, B.block(state)) && level.hasNeighborSignal(pos) && allow(level, pos, "REDSTONE", null, null)
                && prime(level, pos, redstone(level, pos, state))) {
            level.removeBlock(pos, false);
        }
    }

    @Override
    public void neighborChanged(int state, BlockLevel level, Pos pos, int sourceBlock, Orientation orientation, boolean moved) {
        if (level.hasNeighborSignal(pos) && allow(level, pos, "REDSTONE", null, null) && prime(level, pos, redstone(level, pos, state))) {
            level.removeBlock(pos, false);
        }
    }

    /** 플러그인 TNTPrimeEvent. who 는 플레이어·엔티티(없으면 null). */
    public static boolean allow(BlockLevel level, Pos pos, String cause, Object who, Pos source) {
        return level.gameEvents().tntPrime(level.dimension(), pos, cause, who, source);
    }

    /** 원인 사슬 [이 TNT 칸 redstone](추적이 꺼져 있으면 null). 신호를 낸 칸은 따라가지 않는다. */
    private static org.domi.furnace.api.event.cause.CauseChain redstone(BlockLevel level, Pos pos, int state) {
        return org.domi.furnace.server.plugin.Causes.tracking(level) ? org.domi.furnace.server.plugin.Causes.block(level.dimension(), pos, state, org.domi.furnace.api.event.cause.CauseEntry.REDSTONE, null) : null;
    }

    @Override
    public int playerWillDestroy(BlockLevel level, Pos pos, int state, BlockActor player) {
        if (!player.instabuild() && UNSTABLE.is(state) && allow(level, pos, "BLOCK_BREAK", player.handle(), null)) prime(level, pos, org.domi.furnace.server.plugin.Causes.tracking(level) ? org.domi.furnace.server.plugin.Causes.of(player.handle(), org.domi.furnace.api.event.cause.CauseEntry.BREAK) : null);   // 주인은 바닐라처럼 없음
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * TntBlock.wasExploded: 폭발에 휘말리면 짧은 도화선(10~29틱)의 점화된 TNT(생성 난수는 레벨 난수).
     * 주인은 폭발의 간접 원인(Explosion.getIndirectSourceEntity — 앞 TNT 의 주인, 터진 몹, 투사체를 쏜 생물).
     */
    @Override
    public void wasExploded(BlockLevel level, Pos pos, org.domi.furnace.server.block.Explosion explosion) {
        if (!level.gameRule("tntExplodes")) return;
        if (!allow(level, pos, "EXPLODED", explosion.indirectSourceEntity(), null)) return;
        level.spawnPrimedTntOwned(pos, explosion.indirectSourceEntity(), -2, org.domi.furnace.server.plugin.Causes.tracking(level) ? explosion.cause() : null);
    }

    /** 원인 모를 점화(바닐라 TntBlock.prime). */
    public static boolean prime(BlockLevel level, Pos pos) { return explode(level, pos, null, null); }

    /** why: 켠 원인 사슬(추적이 꺼져 있으면 null). */
    public static boolean prime(BlockLevel level, Pos pos, org.domi.furnace.api.event.cause.CauseChain why) { return explode(level, pos, null, why); }

    /** explode: 점화된 TNT 엔티티(생성 때 레벨 난수 1회 — 처음 튀는 방향) + 소리 + PRIME_FUSE. 게임 규칙 tntExplodes 가 꺼져 있으면 false. */
    private static boolean explode(BlockLevel level, Pos pos, BlockActor igniter, org.domi.furnace.api.event.cause.CauseChain why) {
        if (!level.gameRule("tntExplodes")) return false;
        level.spawnPrimedTnt(pos, igniter, -1, why);
        level.playSound(null, pos.x() + 0.5, pos.y(), pos.z() + 0.5, "minecraft:entity.tnt.primed", "blocks", 1.0F, 1.0F);
        level.gameEvent("minecraft:prime_fuse", pos, igniter, -1);
        return true;
    }

    @Override
    public InteractionResult useItemOn(ItemStack stack, int state, BlockLevel level, Pos pos, BlockActor player, int hand, Hit hit) {
        if (!B.holds(stack, "minecraft:flint_and_steel") && !B.holds(stack, "minecraft:fire_charge")) {
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        }
        if (!allow(level, pos, "PLAYER", player.handle(), null)) return InteractionResult.CONSUME;
        if (!explode(level, pos, player, org.domi.furnace.server.plugin.Causes.tracking(level) ? org.domi.furnace.server.plugin.Causes.of(player.handle(), org.domi.furnace.api.event.cause.CauseEntry.IGNITE) : null)) {
            if (!level.gameRule("tntExplodes")) {
                level.sendActionBar(player, org.domi.furnace.api.text.Text.translatable("block.minecraft.tnt.disabled"));
                return InteractionResult.PASS;
            }
            return InteractionResult.SUCCESS;
        }
        level.setBlock(pos, B.defaultState("air"), 11);
        // 부싯돌은 내구도 1, 화염구는 1개 소모(크리에이티브는 둘 다 그대로), 어느 쪽이든 통계 used
        if (B.holds(stack, "minecraft:flint_and_steel")) {
            org.domi.furnace.server.block.BlockBreaking.hurtAndBreak(level, player, hand, stack, 1);
        } else if (!player.instabuild()) {
            player.setItemInHand(hand, stack.withCount(stack.count() - 1));
        }
        player.awardStat("minecraft:used:" + org.domi.furnace.server.item.ItemTools.itemName(stack));
        return InteractionResult.SUCCESS;
    }

    /** onProjectileHit: 불붙은 투사체이고 mayInteract 면 쏜 쪽(생물일 때)을 주인으로 점화하고 블록을 없앤다. */
    @Override
    public void onProjectileHit(BlockLevel level, int state, org.domi.furnace.server.entity.Projectile.Hit hit,
                                org.domi.furnace.server.entity.Projectile projectile) {
        Pos pos = hit.blockPos();
        org.domi.furnace.server.entity.Targetable owner = projectile.getOwner();
        if (projectile.isOnFire() && projectile.mayInteract(level, pos)) {
            // CraftBukkit(+Paper 새 상태): EntityChangeBlockEvent 를 막으면 점화하지 않는다
            if (!org.domi.furnace.server.block.B.entityChange(level, projectile, pos, org.domi.furnace.server.block.B.fluidLeftover(state))) return;
            boolean living = owner instanceof org.domi.furnace.server.entity.LivingEntity || owner instanceof org.domi.furnace.server.entity.Player;
            org.domi.furnace.server.entity.Targetable igniter = living ? owner : null;
            if (!level.gameRule("tntExplodes") || !allow(level, pos, "PROJECTILE", projectile, null)) return;
            level.spawnPrimedTntOwned(pos, igniter, -1, org.domi.furnace.server.plugin.Causes.tracking(level) ? org.domi.furnace.server.plugin.Causes.of(projectile, org.domi.furnace.api.event.cause.CauseEntry.HIT) : null);
            level.playSound(null, pos.x() + 0.5, pos.y(), pos.z() + 0.5, "minecraft:entity.tnt.primed", "blocks", 1.0F, 1.0F);
            level.gameEventFrom("minecraft:prime_fuse", pos, igniter, -1);
            level.removeBlock(pos, false);
        }
    }
}
