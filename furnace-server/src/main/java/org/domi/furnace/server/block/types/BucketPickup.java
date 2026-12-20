// 바닐라 BucketPickup.pickupBlock 구현들(LiquidBlock·SimpleWaterloggedBlock·BubbleColumnBlock·PowderSnowBlock): 양동이로 뜨는 동작.
package org.domi.furnace.server.block.types;

import org.domi.furnace.server.VanillaPort;
import org.domi.furnace.server.block.B;
import org.domi.furnace.server.block.BlockActor;
import org.domi.furnace.server.block.BlockLevel;
import org.domi.furnace.server.block.Fluids;
import org.domi.furnace.server.block.Pos;
import org.domi.furnace.server.block.Prop;

@VanillaPort("net.minecraft.world.level.block.BucketPickup")
public final class BucketPickup {
    private BucketPickup() {}

    private static final int WATER = B.id("water"), LAVA = B.id("lava"), BUBBLE_COLUMN = B.id("bubble_column"), POWDER_SNOW = B.id("powder_snow"),
            BARRIER = B.id("barrier");
    private static final Prop LEVEL = B.prop("level"), WATERLOGGED = B.prop("waterlogged");

    /** 이 블록이 BucketPickup 인가. */
    public static boolean is(int state) {
        int b = B.block(state);
        return b == WATER || b == LAVA || b == BUBBLE_COLUMN || b == POWDER_SNOW || WATERLOGGED.has(state);
    }

    /** pickupBlock 의 결과만(월드는 건드리지 않는다): 뜬 양동이 아이템 이름, 못 뜨면 null. Paper 는 PlayerBucketFillEvent 앞에 이 결과를 먼저 얻는다. */
    public static String pickupItem(BlockActor player, int state) {
        int b = B.block(state);
        if (b == WATER || b == LAVA) return LEVEL.intValue(state) != 0 ? null : b == WATER ? "minecraft:water_bucket" : "minecraft:lava_bucket";   // LiquidBlock: 원천만
        if (b == BUBBLE_COLUMN) return "minecraft:water_bucket";
        if (b == POWDER_SNOW) return "minecraft:powder_snow_bucket";
        if (b == BARRIER && (player == null || !player.isCreative())) return null;   // BarrierBlock: 크리에이티브만
        if (WATERLOGGED.has(state)) {   // SimpleWaterloggedBlock(겹친 반 블록은 아님)
            if (!WATERLOGGED.is(state) || B.behavior(state) instanceof SlabBlock && SlabBlock.isDouble(state)) return null;
            return "minecraft:water_bucket";
        }
        return null;
    }

    /** pickupBlock: 뜬 양동이 아이템 이름(못 뜨면 null). */
    public static String pickupBlock(BlockActor player, BlockLevel level, Pos pos, int state) {
        String item = pickupItem(player, state);
        if (item == null) return null;
        int b = B.block(state);
        if (b == WATER || b == LAVA || b == BUBBLE_COLUMN) {
            level.setBlock(pos, B.defaultState("air"), 11);
        } else if (b == POWDER_SNOW) {
            level.setBlock(pos, B.defaultState("air"), 11);
            level.levelEvent(null, 2001, pos, state);
        } else if (WATERLOGGED.has(state)) {
            level.setBlock(pos, WATERLOGGED.with(state, false), 3);
            if (!B.canSurvive(state, level, pos)) level.destroyBlock(pos, true);
        }
        return item;
    }

    /** BucketPickup.getPickupSound: 물(잠긴 블록·거품 기둥 포함) 양동이 채우기, 용암, 가루눈. */
    public static String pickupSound(int state) {
        int b = B.block(state);
        if (b == LAVA) return "minecraft:item.bucket.fill_lava";
        if (b == POWDER_SNOW) return "minecraft:item.bucket.fill_powder_snow";
        return "minecraft:item.bucket.fill";
    }

    /** LiquidBlockContainer.placeLiquid: 블록 동작에 맡긴다(물에 잠기는 블록·모닥불·양초 등). */
    public static boolean placeWater(BlockLevel level, Pos pos, int state, int fluid) {
        return B.behavior(state).placeLiquid(level, pos, state, fluid);
    }
}
