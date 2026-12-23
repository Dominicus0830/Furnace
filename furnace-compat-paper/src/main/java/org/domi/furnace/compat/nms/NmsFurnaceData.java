package org.domi.furnace.compat.nms;

import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 화로 {@code dataAccess =>} 줄, 2026-12-20): 바닐라 AbstractFurnaceBlockEntity 가 생성자에서 한 번 만드는
 * 창 숫자 4칸(0 litTime·1 litDuration·2 cookingProgress·3 cookingTotalTime, 그 밖은 0·무시, 개수 4 — Paper 익명 클래스 $1 그대로). 값은 서버 화로의
 * 같은 이름 필드로 읽고 쓴다({@link NmsBlockEntityInts} — 스레드 규칙은 NmsBlockEntityFields, 떨어진 것은 저장 태그). 블록 엔티티마다 늘 같은 객체를 준다.
 */
public final class NmsFurnaceData implements ContainerData {

    /** 보기는 블록 엔티티 자신의 칸에 둔다 — 보기가 블록 엔티티를 붙들어 전역 약한 맵에 두면 영영 안 지워진다. */
    public static ContainerData dataAccess(BlockEntity self) { return (ContainerData) self.furnaceOwn("view:dataAccess", () -> new NmsFurnaceData(self)); }

    private final BlockEntity be;

    private NmsFurnaceData(BlockEntity be) { this.be = be; }

    @Override
    public int get(int index) {
        return switch (index) {
            case 0 -> NmsBlockEntityInts.furnaceLitTime(be);
            case 1 -> NmsBlockEntityInts.furnaceLitDuration(be);
            case 2 -> NmsBlockEntityInts.furnaceCookingProgress(be);
            case 3 -> NmsBlockEntityInts.furnaceCookingTotalTime(be);
            default -> 0;
        };
    }

    @Override
    public void set(int index, int value) {
        switch (index) {
            case 0 -> NmsBlockEntityInts.furnaceLitTime(be, value);
            case 1 -> NmsBlockEntityInts.furnaceLitDuration(be, value);
            case 2 -> NmsBlockEntityInts.furnaceCookingProgress(be, value);
            case 3 -> NmsBlockEntityInts.furnaceCookingTotalTime(be, value);
            default -> { }
        }
    }

    @Override
    public int getCount() { return 4; }
}
