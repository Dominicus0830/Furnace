package org.domi.furnace.compat.nms;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code TrialSpawnerBlockEntity.trialSpawner =>} 줄, 2026-12-20, 설계 docs/compat/trial-spawner-bridge-2026-12-20.md):
 * 시련 스포너 블록 엔티티의 {@code trialSpawner} 는 서버 시련 스포너에 묶인 보기다. Paper TrialSpawner 는 final 이라 하위 클래스 보기를 못 만들어
 * 생성자 없이 할당한 객체를 {@link NmsBoundCalls#bind} 로 묶는다(행동 보기와 같은 길). {@code => bound} 필드(요구 플레이어 거리·쿨다운 길이·불길함·평화 규칙 무시)는
 * 서버 시련 스포너의 같은 이름 필드로 읽고 쓴다({@link NmsBlockEntityFields} — 스레드 규칙도 그쪽, 월드 밖 블록 엔티티는 아직 잇지 않음).
 * 설정 칸 {@code normalConfig}·{@code ominousConfig}(2단계)는 서버 설정의 저장 꼴 NBT 를 Paper 코덱({@code TrialSpawnerConfig.CODEC})으로 바꾼 레코드다 —
 * 서버 값이 그대로면 같은 레코드 객체를 돌려주고(바닐라 필드처럼), 대입은 코덱으로 저장 꼴로 바꿔 서버가 싣는다(서버 load 의 범위 검사 그대로).
 * 아직 잇지 않은 필드(데이터·상태 접근·플레이어 감지)를 쓰는 Paper 몸통은 계속 던진다. 블록 엔티티마다 늘 같은 보기를 준다.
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

    private static boolean isConfig(String key) { return key.equals("TrialSpawner#normalConfig") || key.equals("TrialSpawner#ominousConfig"); }

    /** 마지막으로 돌려준 설정: 서버 저장 꼴과 그 레코드(서버 값이 그대로면 같은 객체). */
    private record Memo(NbtCompound saved, TrialSpawnerConfig config) {}

    /** 서버 시련 스포너로 가는 손잡이. */
    private static final class Handle implements NmsBoundView {
        private final BlockEntity be;
        private final Map<String, Memo> memo = new java.util.concurrent.ConcurrentHashMap<>();

        Handle(BlockEntity be) { this.be = be; }

        @Override
        public boolean furnaceBound() { return true; }

        @Override
        public Object furnaceBoundField(String key) {
            Object v = NmsBlockEntityFields.named(be, key);
            if (!isConfig(key)) return v;
            NbtCompound saved = (NbtCompound) v;
            Memo m = memo.get(key);
            if (m != null && m.saved.equals(saved)) return m.config;
            TrialSpawnerConfig c = NmsTrialCodecs.parseConfig(CompoundTag.fromFurnace(saved))
                    .orElseThrow(() -> new IllegalStateException("server trial spawner config does not parse: " + saved));
            memo.put(key, new Memo(saved, c));
            return c;
        }

        @Override
        public void furnaceSetBoundField(String key, Object value) {
            if (!isConfig(key)) {
                NmsBlockEntityFields.setNamed(be, key, value);
                return;
            }
            TrialSpawnerConfig c = (TrialSpawnerConfig) java.util.Objects.requireNonNull(value, key);
            Object tag = NmsTrialCodecs.encodeConfig(c).orElseThrow(() -> new IllegalArgumentException("trial spawner config does not encode: " + c));
            NmsBlockEntityFields.setNamed(be, key, ((CompoundTag) tag).furnace());
            // 서버가 실은 값의 저장 꼴과 대입한 레코드를 짝지어, 바로 읽으면 같은 객체가 나온다(바닐라 필드 대입처럼)
            memo.put(key, new Memo((NbtCompound) NmsBlockEntityFields.named(be, key), c));
        }
    }
}
