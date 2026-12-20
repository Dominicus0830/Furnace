package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 화로 {@code dataAccess =>} 줄, 2026-12-20): 바닐라 AbstractFurnaceBlockEntity 가 생성자에서 한 번 만드는
 * 창 숫자 4칸(0 litTime·1 litDuration·2 cookingProgress·3 cookingTotalTime, 그 밖은 0·무시, 개수 4 — Paper 익명 클래스 $1 그대로). 값은 서버 화로의
 * 같은 이름 필드로 읽고 쓴다({@link NmsBlockEntityFields} — 스레드 규칙도 그쪽, 월드 밖 블록 엔티티는 아직 잇지 않음). 블록 엔티티마다 늘 같은 객체를 준다.
 */
public final class NmsFurnaceData implements ContainerData {

    private static final String[] KEYS = {"AbstractFurnaceBlockEntity#litTime", "AbstractFurnaceBlockEntity#litDuration",
        "AbstractFurnaceBlockEntity#cookingProgress", "AbstractFurnaceBlockEntity#cookingTotalTime"};

    private static final Map<BlockEntity, ContainerData> VIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    public static ContainerData dataAccess(BlockEntity self) { return VIEWS.computeIfAbsent(self, NmsFurnaceData::new); }

    private final BlockEntity be;

    private NmsFurnaceData(BlockEntity be) { this.be = be; }

    @Override
    public int get(int index) {
        return index >= 0 && index < KEYS.length ? (Integer) NmsBlockEntityFields.named(be, KEYS[index]) : 0;
    }

    @Override
    public void set(int index, int value) {
        if (index >= 0 && index < KEYS.length) NmsBlockEntityFields.setNamed(be, KEYS[index], value);
    }

    @Override
    public int getCount() { return 4; }
}
