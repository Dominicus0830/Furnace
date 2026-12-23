// 칸에 불이 붙기 직전에(불붙은 화살이 초·모닥불을 켜기 직전도) 그 칸의 region 스레드에서 불린다. 취소하면 불이 생기지 않는다(초·모닥불은 꺼진 채).
// 부싯돌은 그래도 닳고, 화염구도 그래도 쓴다.
// 이미 불인 칸으로 번질 때는 부르지 않는다.
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BlockIgniteEvent extends BlockEvent implements Cancellable, org.domi.furnace.api.event.cause.Caused {

    public enum Cause {
        /** 불이 번졌다(ignitingPos 는 번지는 불). */
        SPREAD,
        /** 용암 무작위 틱이다(ignitingPos 는 용암). */
        LAVA,
        /** 부싯돌과 부시(player). */
        FLINT_AND_STEEL,
        /** 화염구 아이템을 블록에 썼다(player). */
        FIREBALL,
        /** 번개가 떨어진 자리(ignitingEntity 는 번개). */
        LIGHTNING,
        /** 엔더 드래곤 싸움 중인 엔드 수정이 제 칸에 붙이는 불(ignitingEntity 는 수정). */
        ENDER_CRYSTAL,
        /** 불을 내는 폭발(ignitingEntity 는 터진 엔티티, 없으면 null). */
        EXPLOSION,
        /** 불붙은 화살이 초·모닥불을 켠다(ignitingEntity 는 쏜 쪽, 없으면 화살). */
        ARROW
    }

    private final Cause cause;
    private final BlockPos ignitingPos;
    private final Entity ignitingEntity;
    private boolean cancelled;

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public BlockIgniteEvent(String world, BlockPos pos, Cause cause, BlockPos ignitingPos, Player player) {
        this(world, pos, cause, ignitingPos, (Entity) player);
    }

    public BlockIgniteEvent(String world, BlockPos pos, Cause cause, BlockPos ignitingPos, Entity ignitingEntity) {
        super(world, pos);
        this.cause = cause;
        this.ignitingPos = ignitingPos;
        this.ignitingEntity = ignitingEntity;
    }

    public Cause cause() { return cause; }

    /** 불을 붙인 블록 칸(없으면 null). */
    public BlockPos ignitingPos() { return ignitingPos; }

    /** 불을 붙인 플레이어(없으면 null). */
    public Player player() { return ignitingEntity instanceof Player p ? p : null; }

    /** 불을 붙인 엔티티(플레이어·번개·엔드 수정·터진 엔티티, 투사체면 쏜 쪽 — 쏜 쪽이 없으면 투사체). 없으면 null. */
    public Entity ignitingEntity() { return ignitingEntity; }

    /** 플레이어면 [플레이어 ignite], 다른 엔티티면 [엔티티 ignite], 번짐이면 [불 칸 fire], 용암이면 [용암 칸 lava]. */
    @Override
    public org.domi.furnace.api.event.cause.CauseChain causeChain() {
        if (ignitingEntity != null) return org.domi.furnace.api.event.cause.CauseChain.of(ignitingEntity, org.domi.furnace.api.event.cause.CauseEntry.IGNITE);
        if (ignitingPos == null) return org.domi.furnace.api.event.cause.CauseChain.NONE;
        return switch (cause) {
            case SPREAD -> org.domi.furnace.api.event.cause.CauseChain.of(org.domi.furnace.api.event.cause.CauseEntry.block("minecraft:fire", world(), ignitingPos, org.domi.furnace.api.event.cause.CauseEntry.FIRE));
            case LAVA -> org.domi.furnace.api.event.cause.CauseChain.of(org.domi.furnace.api.event.cause.CauseEntry.block("minecraft:lava", world(), ignitingPos, org.domi.furnace.api.event.cause.CauseEntry.LAVA));
            default -> org.domi.furnace.api.event.cause.CauseChain.NONE;
        };
    }
}
