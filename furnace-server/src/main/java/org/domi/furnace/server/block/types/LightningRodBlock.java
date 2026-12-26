// 바닐라 LightningRodBlock: 피뢰침. 벼락을 맞으면 8틱 동안 붙은 칸에 강한 신호. 물에 잠길 수 있다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.RandomSource;

@VanillaPort("net.minecraft.world.level.block.LightningRodBlock")
public class LightningRodBlock extends DirectionalBlock {

    private static final Prop POWERED = B.prop("powered");

    public LightningRodBlock(int block) { super(block); }

    @Override
    public int getStateForPlacement(PlaceContext ctx) { return WATERLOGGED.with(withFacing(defaultState(), ctx.clickedFace()), B.waterAt(ctx)); }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        B.tickWaterlogged(state, level, pos);
        return super.updateShape(state, dir, neighborState, level, pos, neighborPos);
    }

    @Override
    public int getSignal(int state, BlockLevel level, Pos pos, int dir) { return POWERED.is(state) ? 15 : 0; }

    @Override
    public int getDirectSignal(int state, BlockLevel level, Pos pos, int dir) { return POWERED.is(state) && facing(state) == dir ? 15 : 0; }

    /** 붙어 있는 쪽(바닐라 facing.getOpposite()). */
    public int attachedDirection(int state) { return Dir.opposite(facing(state)); }

    /** onLightningStrike: 켜고 이웃 알림, 8틱 뒤 꺼짐, 전기 불꽃 이벤트(3002, 축). */
    public void onLightningStrike(int state, BlockLevel level, Pos pos) {
        level.setBlock(pos, POWERED.with(state, true), 3);
        updateNeighbours(state, level, pos);
        level.scheduleTick(pos, block, 8);
        level.levelEvent(null, 3002, pos, Dir.axis(facing(state)));
    }

    private void updateNeighbours(int state, BlockLevel level, Pos pos) { level.updateNeighborsAt(pos.relative(Dir.opposite(facing(state))), block); }

    @Override
    public void tick(int state, BlockLevel level, Pos pos, RandomSource random) {
        level.setBlock(pos, POWERED.with(state, false), 3);
        updateNeighbours(state, level, pos);
    }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (!B.is(newState, block)) {
            if (POWERED.is(state)) updateNeighbours(state, level, pos);
            super.onRemove(state, level, pos, newState, moved);
        }
    }

    @Override
    public void onPlace(int state, BlockLevel level, Pos pos, int oldState, boolean moved) {
        if (!B.is(oldState, block) && POWERED.is(state) && !level.hasScheduledTick(pos, block)) {
            level.setBlock(pos, POWERED.with(state, false), 18);
        }
    }

    @Override
    public boolean isSignalSource(int state) { return true; }

    /** onProjectileHit: 뇌우 중 집전 삼지창이 하늘이 보이는 피뢰침을 맞히면 그 위에 벼락(원인 = 던진 플레이어)과 천둥 소리. */
    @Override
    public void onProjectileHit(BlockLevel level, int state, org.domi.furnace.server.entity.Projectile.Hit hit,
                                org.domi.furnace.server.entity.Projectile projectile) {
        if (!level.isThundering() || !(projectile instanceof org.domi.furnace.server.entity.ThrownTrident t) || !t.isChanneling()) return;
        Pos pos = hit.blockPos();
        if (!(level instanceof org.domi.furnace.server.block.ChunkLevel cl) || !cl.canSeeSky(pos)) return;
        var bolt = new org.domi.furnace.server.entity.LightningBolt(cl, cl.nextEntityId());
        bolt.moveTo(pos.x() + 0.5, pos.y() + 1, pos.z() + 0.5, 0.0F, 0.0F);
        if (t.getOwner() instanceof org.domi.furnace.server.entity.Player p) bolt.setCause(p);
        cl.strikeLightning(bolt, org.domi.furnace.server.plugin.GameEvents.LIGHTNING_TRIDENT);
        level.playSound(null, pos, "minecraft:item.trident.thunder", "weather", 5.0F, 1.0F);
    }
}
