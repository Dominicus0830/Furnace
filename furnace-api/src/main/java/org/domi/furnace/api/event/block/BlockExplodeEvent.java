// 엔티티가 아닌 블록이 일으킨 폭발(다른 차원의 침대, 오버월드 리스폰 정박기 등)이 블록을 부수기 직전에 폭발 region 스레드에서 불린다.
// pos 는 폭발 중심 칸이고 blockType 은 터지기 전 블록이다. 나머지 규칙은 EntityExplodeEvent 와 같다.
package org.domi.furnace.api.event.block;

import java.util.List;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockPos;

public final class BlockExplodeEvent extends BlockEvent implements Cancellable, org.domi.furnace.api.event.cause.Caused {

    private final String blockType;
    private final List<BlockPos> blocks;
    private boolean cancelled;
    private org.domi.furnace.api.event.cause.CauseChain cause;
    private float yield = 1.0F;
    private String result = "DESTROY";

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }

    public BlockExplodeEvent(String world, BlockPos pos, String blockType, List<BlockPos> blocks) {
        super(world, pos);
        this.blockType = blockType;
        this.blocks = blocks;
    }

    /** cause 는 블록을 터뜨린 쪽(침대를 쓴 플레이어 등, 없으면 NONE 이나 null)이다. 사슬은 [터진 블록 explode] ← cause 가 된다. */
    public BlockExplodeEvent(String world, BlockPos pos, String blockType, List<BlockPos> blocks, org.domi.furnace.api.event.cause.CauseChain cause) {
        this(world, pos, blockType, blocks);
        this.cause = org.domi.furnace.api.event.cause.CauseChain.of(org.domi.furnace.api.event.cause.CauseEntry.block(blockType, world, pos, org.domi.furnace.api.event.cause.CauseEntry.EXPLODE), cause);
    }

    /** 서버가 폭발 위력(드롭 확률 1/yield)과 블록 처리 방식(KEEP, DESTROY, DESTROY_WITH_DECAY, TRIGGER_BLOCK)까지 알리는 생성자. */
    public BlockExplodeEvent(String world, BlockPos pos, String blockType, List<BlockPos> blocks, org.domi.furnace.api.event.cause.CauseChain cause,
                             float yield, String result) {
        this(world, pos, blockType, blocks, cause);
        this.yield = yield;
        this.result = result;
    }

    /** 블록이 부서질 때 남는 비율(DESTROY_WITH_DECAY 는 1/반지름, 그 밖은 1). 1 아래면 부서진 블록 드롭이 1/yield 반경 폭발처럼 줄어든다(Paper). */
    public float yield() { return yield; }

    /** Paper setYield: 서버가 이 값으로 드롭을 정한다(1 이상이면 줄지 않는다). */
    public void setYield(float yield) { this.yield = yield; }

    /** 폭발이 블록을 다루는 방식 이름(KEEP, DESTROY, DESTROY_WITH_DECAY, TRIGGER_BLOCK). */
    public String result() { return result; }

    /** [터진 블록 explode] ← 그 블록을 쓴 플레이어(알 때만). */
    @Override
    public org.domi.furnace.api.event.cause.CauseChain causeChain() {
        if (cause == null) cause = org.domi.furnace.api.event.cause.CauseChain.of(org.domi.furnace.api.event.cause.CauseEntry.block(blockType, world(), pos(), org.domi.furnace.api.event.cause.CauseEntry.EXPLODE));
        return cause;
    }

    /** 터진 블록 종류(minecraft:red_bed 등, 이미 사라졌으면 minecraft:air). */
    public String blockType() { return blockType; }

    public List<BlockPos> blocks() { return blocks; }
}
