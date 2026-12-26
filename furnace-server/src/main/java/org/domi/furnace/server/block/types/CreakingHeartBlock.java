// 바닐라 CreakingHeartBlock: 창백한 참나무 원목 사이에 있으면 깨어나고, 밤에 크리킹을 불러낸다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Dir;
import org.domi.furnace.server.block.Explosion;
import org.domi.furnace.server.block.PlaceContext;
import org.domi.furnace.server.block.PlayerActor;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;
import org.domi.furnace.server.block.entity.BlockEntity;
import org.domi.furnace.server.block.entity.CreakingHeartBlockEntity;
import org.domi.furnace.server.entity.Player;
import org.domi.furnace.server.entity.damage.DamageSource;
import org.domi.furnace.server.entity.damage.DamageType;
import org.domi.furnace.server.world.GameMode;

@VanillaPort("net.minecraft.world.level.block.CreakingHeartBlock")
public class CreakingHeartBlock extends BaseEntityBlock {

    public static final Prop AXIS = B.prop("axis");
    public static final Prop ACTIVE = B.prop("active");
    /** 지형이 만든 심장(부수면 경험치를 준다). */
    public static final Prop NATURAL = B.prop("natural");
    private static final String LOGS = "minecraft:pale_oak_logs";

    public CreakingHeartBlock(int block) { super(block); }

    @Override
    public BlockEntity newBlockEntity(Pos pos, int state) { return new CreakingHeartBlockEntity(pos, state); }

    /** isNaturalNight: 자연 차원의 밤. */
    public static boolean isNaturalNight(BlockLevel level) {
        return level.dimensionType().natural() && level instanceof org.domi.furnace.server.block.ChunkLevel cl && cl.isNight();
    }

    /** hasRequiredLogs: 축 양끝이 같은 축의 창백한 참나무 원목. */
    public static boolean hasRequiredLogs(int state, BlockLevel level, Pos pos) {
        String axis = AXIS.valueName(state);
        for (int dir : Dir.ALL) {
            if (!Dir.axisName(Dir.axis(dir)).equals(axis)) continue;
            int s = level.getBlockState(pos.relative(dir));
            if (!B.isTag(s, LOGS) || !AXIS.valueName(s).equals(axis)) return false;
        }
        return true;
    }

    private static int updateState(int state, BlockLevel level, Pos pos) {
        boolean logs = hasRequiredLogs(state, level, pos);
        return logs && !ACTIVE.is(state) ? ACTIVE.with(state, true) : state;
    }

    @Override
    public int getStateForPlacement(PlaceContext ctx) {
        return updateState(AXIS.with(defaultState(), Dir.axisName(Dir.axis(ctx.clickedFace()))), ctx.level(), ctx.clickedPos());
    }

    @Override
    public int updateShape(int state, int dir, int neighborState, BlockLevel level, Pos pos, Pos neighborPos) {
        return updateState(state, level, pos);
    }

    @Override
    public void onRemove(int state, BlockLevel level, Pos pos, int newState, boolean moved) {
        if (level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be) be.removeProtector(null);
        super.onRemove(state, level, pos, newState, moved);
    }

    @Override
    public int playerWillDestroy(BlockLevel level, Pos pos, int state, BlockActor player) {
        if (level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be) {
            Player p = player instanceof PlayerActor pa ? pa.player() : null;
            be.removeProtector(p == null ? null : DamageSource.by(DamageType.PLAYER_ATTACK, p));
            if (p != null) tryAwardExperience(p, state, level, pos);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** onExplosionHit 의 앞부분(칸을 비우기 전): 크리킹이 무너지고, 플레이어가 일으킨 폭발이면 경험치를 준다. */
    @Override
    public void beforeExplosionHit(int state, BlockLevel level, Pos pos, Explosion explosion) {
        if (!(level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be) || !explosion.interaction().shouldAffectBlocklikeEntities()) return;
        be.removeProtector(explosion.damageSource());
        if (explosion.indirectSourceEntity() instanceof Player p) tryAwardExperience(p, state, level, pos);
    }

    private void tryAwardExperience(Player p, int state, BlockLevel level, Pos pos) {
        if (p.gameMode() != GameMode.CREATIVE && p.gameMode() != GameMode.SPECTATOR && NATURAL.is(state)) {
            level.popExperience(pos, level.random().nextIntBetweenInclusive(20, 24));
        }
    }

    @Override
    public boolean hasAnalogOutputSignal(int state) { return true; }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) {
        if (!ACTIVE.is(state)) return 0;
        return level.getBlockEntity(pos) instanceof CreakingHeartBlockEntity be ? be.getAnalogOutputSignal() : 0;
    }
}
