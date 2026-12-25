// 블록 동작의 판정(canSurvive·updateShape)만 돌리려고 만드는 레벨의 바탕: 블록·유체·높이 말고는 전부 no(무엇) 을 던진다. 답할 수 있는 것만 하위가 고쳐 쓴다.
package org.domi.furnace.server.block;

import org.domi.furnace.server.entity.ItemStack;

public abstract class ReadOnlyLevel implements BlockLevel {

    /** 답할 수 없는 요청에 던질 예외. */
    protected abstract RuntimeException no(String what);

    @Override public boolean hasChunkAt(Pos pos) { throw no("hasChunkAt"); }
    @Override public boolean isUnobstructed(Shape worldShape) { throw no("isUnobstructed"); }
    @Override public boolean setBlock(Pos pos, int state, int flags, int recursionLeft) { throw no("setBlock"); }
    @Override public boolean destroyBlock(Pos pos, boolean dropBlock, BlockActor breaker, int recursionLeft) { throw no("destroyBlock"); }
    @Override public void updateNeighborsAt(Pos pos, int sourceBlock, Orientation orientation) { throw no("updateNeighborsAt"); }
    @Override public void updateNeighborsAtExceptFromFacing(Pos pos, int sourceBlock, int skipDir, Orientation orientation) { throw no("updateNeighborsAtExceptFromFacing"); }
    @Override public void neighborChanged(Pos pos, int sourceBlock, Orientation orientation) { throw no("neighborChanged"); }
    @Override public void neighborChanged(int state, Pos pos, int sourceBlock, Orientation orientation, boolean moved) { throw no("neighborChanged"); }
    @Override public void neighborShapeChanged(int dir, int neighborState, Pos pos, Pos neighborPos, int flags, int recursionLeft) { throw no("neighborShapeChanged"); }
    @Override public void updateNeighbourForOutputSignal(Pos pos, int block) { throw no("updateNeighbourForOutputSignal"); }
    @Override public void scheduleTick(Pos pos, int block, int delay, int priority) { throw no("scheduleTick"); }
    @Override public void scheduleFluidTick(Pos pos, int fluidType, int delay) { throw no("scheduleTick"); }
    @Override public boolean hasScheduledTick(Pos pos, int block) { throw no("hasScheduledTick"); }
    @Override public boolean willTickThisTick(Pos pos, int block) { throw no("willTickThisTick"); }
    @Override public void playSound(BlockActor except, Pos pos, String sound, String source, float volume, float pitch) { throw no("playSound"); }
    @Override public void playSound(BlockActor except, double x, double y, double z, String sound, String source, float volume, float pitch) { throw no("playSound"); }
    @Override public void levelEvent(BlockActor except, int type, Pos pos, int data) { throw no("levelEvent"); }
    @Override public void blockEvent(Pos pos, int block, int type, int data) { throw no("blockEvent"); }
    @Override public void gameEvent(String event, Pos pos, BlockActor source, int state) { throw no("gameEvent"); }
    @Override public RandomSource random() { throw no("random"); }
    @Override public RedstoneTorchToggles redstoneTorchToggles() { throw no("redstoneTorchToggles"); }
    @Override public long gameTime() { throw no("getGameTime"); }
    @Override public long dayTime() { throw no("getDayTime"); }
    @Override public boolean isRaining() { throw no("isRaining"); }
    @Override public boolean isThundering() { throw no("isThundering"); }
    @Override public boolean gameRule(String name) { throw no("getGameRules"); }
    @Override public int gameRuleInt(String name) { throw no("getGameRules"); }
    @Override public int difficulty() { throw no("getDifficulty"); }
    @Override public String dimension() { throw no("dimension"); }
    @Override public boolean ultraWarm() { throw no("dimensionType"); }
    @Override public boolean withinBorder(Pos pos) { throw no("getWorldBorder"); }
    @Override public Object getBlockEntity(Pos pos) { throw no("getBlockEntity"); }
    @Override public void removeBlockEntity(Pos pos) { throw no("removeBlockEntity"); }
    @Override public void sendActionBar(BlockActor actor, org.domi.furnace.api.text.Text text) { throw no("sendActionBar"); }
    @Override public void popResource(Pos pos, ItemStack stack) { throw no("popResource"); }
    @Override public void popResourceFromFace(Pos pos, int dir, ItemStack stack) { throw no("popResourceFromFace"); }
}
