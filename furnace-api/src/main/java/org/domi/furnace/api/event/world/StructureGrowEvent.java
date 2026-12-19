// 묘목이 자연스럽게 나무로 자랄 때, 놓일 블록을 다 정한 뒤 적용 전에 그 칸 region 스레드에서 불린다(Paper/Bukkit StructureGrowEvent).
// 취소하면 아무것도 놓이지 않고 묘목이 그대로다. blocks 에서 항목을 빼거나 바꾸면 남은 것만 놓인다.
package org.domi.furnace.api.event.world;

import java.util.ArrayList;
import java.util.List;
import org.domi.furnace.api.entity.Player;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.event.Event;
import org.domi.furnace.api.world.BlockPos;
import org.domi.furnace.api.world.BlockSnapshot;

public final class StructureGrowEvent extends Event implements Cancellable {

    private final String world;
    private final BlockPos origin;
    private final String treeType;
    private final boolean bonemeal;
    private final Player player;
    private List<BlockSnapshot> blocks;
    private boolean cancelled;

    public StructureGrowEvent(String world, BlockPos origin, String treeType, boolean bonemeal, Player player, List<BlockSnapshot> blocks) {
        this.world = world;
        this.origin = origin;
        this.treeType = treeType;
        this.bonemeal = bonemeal;
        this.player = player;
        this.blocks = new ArrayList<>(blocks);
    }

    public String world() { return world; }

    /** 묘목(구조물 기준) 칸. */
    public BlockPos origin() { return origin; }

    /** Bukkit TreeType 상수 이름(TREE, BIG_TREE, REDWOOD …). */
    public String treeType() { return treeType; }

    public boolean bonemeal() { return bonemeal; }

    /** 뼛가루를 쓴 플레이어(자연 성장이면 null). */
    public Player player() { return player; }

    /** 놓일 블록들(복사본). */
    public List<BlockSnapshot> blocks() { return List.copyOf(blocks); }

    public void setBlocks(List<BlockSnapshot> blocks) { this.blocks = new ArrayList<>(blocks); }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
