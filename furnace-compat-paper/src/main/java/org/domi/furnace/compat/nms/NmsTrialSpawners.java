package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code TrialSpawnerBlockEntity.trialSpawner =>} 줄, 2026-12-20, 설계 docs/compat/trial-spawner-bridge-2026-12-20.md):
 * 시련 스포너 블록 엔티티의 {@code trialSpawner} 는 서버 시련 스포너에 묶인 보기다. Paper TrialSpawner 는 final 이라 하위 클래스 보기를 못 만들어
 * 생성자 없이 할당한 객체를 {@link NmsBoundCalls#bind} 로 묶는다(행동 보기와 같은 길). {@code => bound} 필드(요구 플레이어 거리·쿨다운 길이·불길함·평화 규칙 무시)는
 * 서버 시련 스포너의 같은 이름 필드로 읽고 쓴다({@link NmsBlockEntityFields} — 스레드 규칙도 그쪽, 월드 밖 블록 엔티티는 아직 잇지 않음).
 * 아직 잇지 않은 필드(설정·데이터·상태 접근·플레이어 감지)를 쓰는 Paper 몸통은 계속 던진다. 블록 엔티티마다 늘 같은 보기를 준다.
 */
public final class NmsTrialSpawners {

    private NmsTrialSpawners() {}

    private static final Map<BlockEntity, TrialSpawner> VIEWS = Collections.synchronizedMap(new WeakHashMap<>());

    public static TrialSpawner trialSpawner(BlockEntity self) {
        return VIEWS.computeIfAbsent(self, be -> {
            TrialSpawner v = (TrialSpawner) NmsBoundBehaviors.allocate(TrialSpawner.class);
            NmsBoundCalls.bind(v, new Handle(be));
            return v;
        });
    }

    /** 서버 시련 스포너로 가는 손잡이. */
    private record Handle(BlockEntity be) implements NmsBoundView {
        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) { return NmsBlockEntityFields.named(be, key); }

        @Override
        public void furnaceSetBoundField(String key, Object value) { NmsBlockEntityFields.setNamed(be, key, value); }
    }
}
