// 물체 엔티티(점화된 TNT·엔드 수정)의 지금 상태 손잡이(Paper TNTPrimed·EnderCrystal 멤버용). 같은 소유 스레드 규칙을 따른다.
package org.domi.furnace.api.entity;

import java.util.UUID;
import org.domi.furnace.api.world.BlockData;
import org.domi.furnace.api.world.BlockPos;

public interface ObjectState extends EntityState {

    // ---- 점화된 TNT

    default int tntFuse() { throw new UnsupportedOperationException("tntFuse"); }

    default void setTntFuse(int ticks) { throw new UnsupportedOperationException("setTntFuse"); }

    /** 불붙인 살아있는 엔티티 UUID. 없으면 null. */
    default UUID tntSource() { throw new UnsupportedOperationException("tntSource"); }

    /** 불붙인 쪽을 바꾼다(null 이면 없앤다). 살아있는 엔티티가 아니거나 못 찾으면 없앤다. */
    default void setTntSource(UUID source) { throw new UnsupportedOperationException("setTntSource"); }

    default BlockData tntBlock() { throw new UnsupportedOperationException("tntBlock"); }

    default void setTntBlock(BlockData data) { throw new UnsupportedOperationException("setTntBlock"); }

    // ---- 엔드 수정

    default boolean crystalShowBottom() { throw new UnsupportedOperationException("crystalShowBottom"); }

    default void setCrystalShowBottom(boolean v) { throw new UnsupportedOperationException("setCrystalShowBottom"); }

    /** 빔 목표 칸. 없으면 null. */
    default BlockPos crystalBeamTarget() { throw new UnsupportedOperationException("crystalBeamTarget"); }

    default void setCrystalBeamTarget(BlockPos pos) { throw new UnsupportedOperationException("setCrystalBeamTarget"); }

    // ---- 엔더의 눈

    default int eyeDespawnTimer() { throw new UnsupportedOperationException("eyeDespawnTimer"); }

    default void setEyeDespawnTimer(int ticks) { throw new UnsupportedOperationException("setEyeDespawnTimer"); }

    default boolean eyeDropItem() { throw new UnsupportedOperationException("eyeDropItem"); }

    default void setEyeDropItem(boolean drop) { throw new UnsupportedOperationException("setEyeDropItem"); }

    default org.domi.furnace.api.item.ItemStack eyeItem() { throw new UnsupportedOperationException("eyeItem"); }

    /** 비어 있으면 엔더의 눈 기본 아이템으로 돌아간다. */
    default void setEyeItem(org.domi.furnace.api.item.ItemStack stack) { throw new UnsupportedOperationException("setEyeItem"); }

    /** 날아갈 목표 x,y,z. */
    default double[] eyeTarget() { throw new UnsupportedOperationException("eyeTarget"); }

    /** 목표 칸을 정한다. resetLife 가 참이면 수명을 0 으로 되돌리고 떨어뜨릴지를 다시 굴린다. */
    default void eyeSignalTo(BlockPos pos, boolean resetLife) { throw new UnsupportedOperationException("eyeSignalTo"); }
}
