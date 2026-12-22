// Paper 1.21.1 에서 entityInside 첫머리에 EntityInsideBlockEvent 를 부르는 블록들(닿으면 일이 생기는 블록).
package org.domi.furnace.server.block;

import org.domi.furnace.server.block.types.*;

public final class InsideBlocks {

    private InsideBlocks() {}

    private static final ClassValue<Boolean> REACTS = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> c) {
            for (Class<?> k : new Class<?>[] {BaseFireBlock.class, BasePressurePlateBlock.class, BigDripleafBlock.class, BubbleColumnBlock.class, ButtonBlock.class, CactusBlock.class,
                    CampfireBlock.class, CropBlock.class, DetectorRailBlock.class, EndGatewayBlock.class, EndPortalBlock.class, FrogspawnBlock.class, HoneyBlock.class, HopperBlock.class,
                    LavaCauldronBlock.class, LayeredCauldronBlock.class, NetherPortalBlock.class, PitcherCropBlock.class, PowderSnowBlock.class, SweetBerryBushBlock.class,
                    TripWireBlock.class, WaterlilyBlock.class, WebBlock.class, WitherRoseBlock.class}) {
                if (k.isAssignableFrom(c)) return true;
            }
            return false;
        }
    };

    /** 이 상태의 블록이 이벤트를 부르는가. */
    public static boolean reacts(int state) { return REACTS.get(B.behavior(state).getClass()); }

    /** 문(포털) 블록 — 플레이어 쪽은 포털 처리 자리에서 따로 부른다. */
    public static boolean isPortal(BlockBehavior b) { return b instanceof NetherPortalBlock || b instanceof EndPortalBlock || b instanceof EndGatewayBlock; }
}
