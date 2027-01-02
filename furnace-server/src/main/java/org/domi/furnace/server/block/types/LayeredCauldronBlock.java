// 바닐라 LayeredCauldronBlock: 물·가루눈 가마솥(level 1..3). 같은 날씨(비·눈)를 받으면 차오르고, 물은 종유석에서도 받는다.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Blocks;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;

@VanillaPort("net.minecraft.world.level.block.LayeredCauldronBlock")
public class LayeredCauldronBlock extends AbstractCauldronBlock {

    static final Prop LEVEL = B.prop("level");
    private static final int CAULDRON = B.id("cauldron"), WATER_CAULDRON = B.id("water_cauldron");

    private final String precipitation;

    public LayeredCauldronBlock(int block) {
        super(block, CauldronInteraction.byName(Blocks.get().params(block).get("interactions").getAsString()));
        this.precipitation = Blocks.get().params(block).get("precipitation").getAsString();
    }

    @Override
    public boolean isFull(int state) { return LEVEL.intValue(state) == 3; }

    @Override
    protected boolean canReceiveStalactiteDrip(int fluid) { return fluid == Fluids.T_WATER && precipitation.equals("rain"); }

    @Override
    public double getContentHeight(int state) { return (6.0 + LEVEL.intValue(state) * 3.0) / 16.0; }

    /** entityInside: 불붙은 엔티티가 내용물에 들어오면 불을 끄고, 만질 수 있으면 handleEntityOnFireInside. */
    @Override
    public void entityInside(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Entity entity) {
        var effects = entity.insideEffects();
        effects.runBefore(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.EXTINGUISH, () -> {
            if (entity.isOnFire() && entity.mayInteract(level, pos)) handleEntityOnFireInside(state, level, pos, entity);
        });
        effects.apply(org.domi.furnace.server.entity.InsideBlockEffectApplier.Type.EXTINGUISH, pos);
    }

    /** entityInside 의 플레이어 쪽: 불붙은 플레이어가 닿았고 만질 수 있으면(mayInteract) 한 단계 줄인다(불 끄기는 EXTINGUISH). */
    public void entityInsidePlayer(int state, BlockLevel level, Pos pos, org.domi.furnace.server.entity.Player p, boolean mayInteract) {
        if (p.isOnFire() && mayInteract) handleEntityOnFireInside(state, level, pos, p);
    }

    /** handleEntityOnFireInside: 가루눈 가마솥이면 같은 높이의 물 가마솥으로, 아니면 한 단계 줄인다. */
    protected void handleEntityOnFireInside(int state, BlockLevel level, Pos pos, Object who) {
        if (precipitation.equals("snow")) {
            lowerFillLevel(B.withPropertiesOf(B.id("water_cauldron"), state), level, pos, who, "EXTINGUISH");
        } else {
            lowerFillLevel(state, level, pos, who, "EXTINGUISH");
        }
    }

    /**
     * Paper changeLevel: 플러그인 CauldronLevelChangeEvent 로 새 상태(처리기가 바꿀 수 있다)를 정해 놓고 취소면 거짓.
     * gameEvent 가 참이면 block_change 게임 이벤트도 낸다. who 는 바꾼 엔티티(없으면 null).
     */
    public static boolean changeLevel(int oldState, BlockLevel level, Pos pos, int newState, Object who, String reason, boolean gameEvent) {
        int result = level.gameEvents().cauldronLevelChange(level.dimension(), pos, oldState, newState, who, reason);
        if (result < 0) return false;
        level.setBlockAndUpdate(pos, result);
        if (gameEvent) level.gameEvent("minecraft:block_change", pos, null, result);
        return true;
    }

    /** Paper lowerFillLevel(state, level, pos, entity, reason): 한 단계 줄이고 0 이면 빈 가마솥. 취소면 거짓. */
    public static boolean lowerFillLevel(int state, BlockLevel level, Pos pos, Object who, String reason) {
        int n = LEVEL.intValue(state) - 1;
        int s = n == 0 ? B.defaultState(CAULDRON) : LEVEL.withInt(state, n);
        return changeLevel(state, level, pos, s, who, reason, true);
    }

    /** lowerFillLevel: 한 단계 줄이고 0 이면 빈 가마솥. */
    public static void lowerFillLevel(int state, BlockLevel level, Pos pos) { lowerFillLevel(state, level, pos, null, "UNKNOWN"); }

    @Override
    public void handlePrecipitation(int state, BlockLevel level, Pos pos, String precipitation) {
        if (CauldronBlock.shouldHandlePrecipitation(level, precipitation) && LEVEL.intValue(state) != 3 && precipitation.equals(this.precipitation)) {
            changeLevel(state, level, pos, LEVEL.cycle(state), null, "NATURAL_FILL", true);
        }
    }

    @Override
    public int getAnalogOutputSignal(int state, BlockLevel level, Pos pos) { return LEVEL.intValue(state); }

    @Override
    protected void receiveStalactiteDrip(int state, BlockLevel level, Pos pos, int fluid) {
        if (!isFull(state)) {
            if (!changeLevel(state, level, pos, LEVEL.withInt(state, LEVEL.intValue(state) + 1), null, "NATURAL_FILL", true)) return;
            level.levelEvent(null, 1047, pos, 0);
        }
    }

    static int waterCauldronFull() { return LEVEL.withInt(B.defaultState(WATER_CAULDRON), 3); }
}
