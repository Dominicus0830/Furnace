// 바닐라 1.20.1 JukeboxBlockEntity: 음반 한 장(RecordItem)과 재생 시각(IsPlaying·RecordStartTick·TickCount).
// Container(ContainerSingleItem) 이다: 칸 1개, 넣기는 #music_discs 이고 빈 칸일 때, 빼기는 받는 쪽에 빈 칸이 있을 때, 빼면 음반 통째로 나오고 재생이 멈춘다.
// 재생 중 1초마다 음표 입자 색 난수 한 번(level.random.nextInt(4))을 쓴다 — 입자 패킷은 아직 없지만 난수는 바닐라와 같게 소비한다.
package org.domi.furnace.server.block.entity;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.entity.ItemStack;
import org.domi.furnace.server.entity.ItemStackNbt;
import org.domi.furnace.server.item.RecordItems;
import org.domi.furnace.server.net.io.nbt.NbtCompound;

@VanillaPort("net.minecraft.world.level.block.entity.JukeboxBlockEntity")
public class JukeboxBlockEntity extends BlockEntity {

    private static final Prop HAS_RECORD = B.prop("has_record");
    private static final String MUSIC_DISCS = "minecraft:music_discs";

    private ItemStack item = ItemStack.EMPTY;
    private int ticksSinceLastEvent;
    private long tickCount;
    private long recordStartedTick;
    private boolean isPlaying;

    public JukeboxBlockEntity(Pos pos, int state) { super("minecraft:jukebox", pos, state); }

    @Override public boolean isValid(int state) { return B.is(state, "jukebox"); }

    @Override public boolean ticking() { return true; }

    /** getFirstItem. */
    public ItemStack theItem() { return item; }

    /** 부수 효과 없이 칸만 바꾼다(깔때기가 같은 스택의 수를 되돌릴 때 — 바닐라 stack.setCount). */
    void putRaw(ItemStack s) { item = s == null ? ItemStack.EMPTY : s; }

    // ---------------------------------------------------------------- 바닐라 Container(ContainerSingleItem)

    public static final int CONTAINER_SIZE = 1;

    public ItemStack getItem(int slot) { return slot == 0 ? item : ItemStack.EMPTY; }

    /** setItem: 음반이면 넣고 처음부터 재생한다. 빈 스택이면 뺀다(Paper), 그 밖의 아이템은 무시. */
    public void setItem(int slot, ItemStack stack, BlockLevel level) {
        if (slot != 0) return;
        if (stack == null || stack.isEmpty()) {
            removeItem(slot, 0, level);
        } else if (B.holdsTag(stack, MUSIC_DISCS)) {
            item = stack;
            setHasRecordBlockState(level, true);
            startPlaying(level);
        }
    }

    /** removeItem: 수와 관계없이 음반 통째로, 있었으면 상태를 되돌리고 재생 정지. */
    public ItemStack removeItem(int slot, int amount, BlockLevel level) {
        if (slot != 0) return ItemStack.EMPTY;
        ItemStack s = item;
        item = ItemStack.EMPTY;
        if (!s.isEmpty()) {
            setHasRecordBlockState(level, false);
            stopPlaying(level);
        }
        return s;
    }

    /** getMaxStackSize: 바닐라는 1, Paper 는 CraftBukkit 의 maxStack 처음 값 64. */
    public int maxStackSize() { return 64; }

    /** canPlaceItem: 음반이고 칸이 비었다. */
    public boolean canPlaceItem(int slot, ItemStack s) { return B.holdsTag(s, MUSIC_DISCS) && getItem(slot).isEmpty(); }

    /** canTakeItem(target, slot, stack): 받는 쪽에 빈 칸이 하나라도 있다(hasAnyMatching(isEmpty)). */
    public static boolean canTakeItem(java.util.function.IntFunction<ItemStack> target, int targetSize) {
        for (int i = 0; i < targetSize; i++) if (target.apply(i).isEmpty()) return true;
        return false;
    }

    // ---------------------------------------------------------------- 재생

    /** isRecordPlaying. */
    public boolean isPlaying() { return !item.isEmpty() && isPlaying; }

    /** JukeboxBlock.getAnalogOutputSignal: 음반의 값(음반이 아니면 0). */
    public int comparatorOutput() {
        RecordItems.Disc d = RecordItems.of(item);
        return d == null ? 0 : d.analogOutput();
    }

    private void setHasRecordBlockState(BlockLevel level, boolean has) {
        if (level.getBlockState(pos) != blockState) return;   // 이미 다른 블록이 된 뒤(onRemove)에는 건드리지 않는다
        level.setBlock(pos, HAS_RECORD.with(blockState, has), 2);
        level.gameEvent("minecraft:block_change", pos, null, blockState);
    }

    public void startPlaying(BlockLevel level) {
        recordStartedTick = tickCount;
        isPlaying = true;
        level.updateNeighborsAt(pos, B.block(blockState));
        level.levelEvent(null, 1010, pos, item.isEmpty() ? 0 : item.itemId());
        setChanged(level);
    }

    public void stopPlaying(BlockLevel level) {
        isPlaying = false;
        level.gameEvent("minecraft:jukebox_stop_play", pos, null, blockState);
        level.updateNeighborsAt(pos, B.block(blockState));
        level.levelEvent(null, 1011, pos, 0);
        setChanged(level);
    }

    /** popOutRecord: 음반을 비우고 칸 위(0.5, 1.01, 0.5 ± 0.35, 난수 float 3번 x,y,z)에 아이템 엔티티로 내보낸다. */
    public void popOutRecord(BlockLevel level) {
        if (item.isEmpty()) return;
        ItemStack out = removeItem(0, 1, level);
        var r = level.random();
        float f = 0.7F;
        double x = pos.x() + 0.5 + (r.nextFloat() - 0.5F) * f;
        double y = pos.y() + 1.01 + (r.nextFloat() - 0.5F) * f;
        double z = pos.z() + 0.5 + (r.nextFloat() - 0.5F) * f;
        level.spawnItemEntity(x, y, z, out);
    }

    /** setRecordWithoutPlaying. */
    public void setRecordWithoutPlaying(ItemStack stack, BlockLevel level) {
        item = stack;
        level.updateNeighborsAt(pos, B.block(blockState));
        setChanged(level);
    }

    /** playRecordTick: 음반이 든 상태(has_record)일 때만 돈다. */
    @Override
    public void tick(BlockLevel level) {
        int state = level.getBlockState(pos);
        if (!HAS_RECORD.has(state) || !HAS_RECORD.is(state)) return;
        ticksSinceLastEvent++;
        RecordItems.Disc d;
        if (isPlaying() && (d = RecordItems.of(item)) != null) {
            if (tickCount >= recordStartedTick + d.lengthInTicks() + 20L) {
                stopPlaying(level);
            } else if (ticksSinceLastEvent >= 20) {
                ticksSinceLastEvent = 0;
                level.gameEvent("minecraft:jukebox_play", pos, null, state);
                level.sendParticles(org.domi.furnace.server.net.protocol.play.ParticleOptions.simple("note"), pos.x() + 0.5, pos.y() + (double) 1.2F, pos.z() + 0.5,
                        0, level.random().nextInt(4) / 24.0F, 0.0, 0.0, 1.0);   // spawnMusicParticles: 음표 색은 레벨 난수
            }
        }
        tickCount++;
    }

    @Override
    public void load(NbtCompound tag) {
        if (tag.tags().get("RecordItem") instanceof NbtCompound ie) item = ItemStackNbt.read(ie);
        isPlaying = tag.getBoolean("IsPlaying");
        recordStartedTick = tag.getLong("RecordStartTick");
        tickCount = tag.getLong("TickCount");
    }

    @Override
    protected void saveAdditional(NbtCompound tag) {
        if (!item.isEmpty()) tag.putCompound("RecordItem", ItemStackNbt.write(item));
        tag.putBoolean("IsPlaying", isPlaying);
        tag.putLong("RecordStartTick", recordStartedTick);
        tag.putLong("TickCount", tickCount);
    }

    // getUpdateTag: 바닐라 JukeboxBlockEntity 는 덮어쓰지 않는다(빈 태그) — 클라이언트에 음반·재생 경과를 보내지 않는다.
}
