// 가마솥의 내용물(물·가루눈·용암 양이나 종류)이 바뀌기 직전에 그 블록의 region 스레드에서 불린다(Bukkit CauldronLevelChangeEvent).
// reason 은 바뀐 까닭(BUCKET_FILL, BUCKET_EMPTY, BOTTLE_FILL, BOTTLE_EMPTY, BANNER_WASH, ARMOR_WASH, SHULKER_WASH, EXTINGUISH, EVAPORATE, NATURAL_FILL, UNKNOWN)이다.
// 취소하면 그대로이고, newData 를 바꾸면 그 상태로 바뀐다. entity 는 바꾼 개체(자연스러운 변화면 null).
package org.domi.furnace.api.event.block;

import org.domi.furnace.api.entity.Entity;
import org.domi.furnace.api.event.Cancellable;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public final class BlockCauldronLevelChangeEvent extends BlockEvent implements Cancellable {

    private final BlockData oldData;
    private BlockData newData;
    private final Entity entity;
    private final String reason;
    private boolean cancelled;

    public BlockCauldronLevelChangeEvent(String world, BlockPos pos, BlockData oldData, BlockData newData, Entity entity, String reason) {
        super(world, pos);
        this.oldData = oldData;
        this.newData = newData;
        this.entity = entity;
        this.reason = reason;
    }

    public BlockData oldData() { return oldData; }

    public BlockData newData() { return newData; }

    public void setNewData(BlockData newData) { this.newData = newData; }

    /** 바꾼 개체. 없으면 null. */
    public Entity entity() { return entity; }

    public String reason() { return reason; }

    @Override
    public boolean isCancelled() { return cancelled; }

    @Override
    public void setCancelled(boolean cancelled) { this.cancelled = cancelled; }
}
