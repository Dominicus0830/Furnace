package org.domi.furnace.compat.nms;

import java.util.Map;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawner;
import net.minecraft.core.Holder;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerConfig;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerStateData;
import org.domi.furnace.api.nbt.NbtCompound;

/**
 * 필드 리다이렉트 대상(block-entity.spec 의 {@code TrialSpawnerBlockEntity.trialSpawner =>} 줄, 2026-12-20, 설계 docs/compat/trial-spawner-bridge-2026-12-20.md):
 * 시련 스포너 블록 엔티티의 {@code trialSpawner} 는 서버 시련 스포너에 묶인 보기다. Paper TrialSpawner 는 final 이라 하위 클래스 보기를 못 만들어
 * 생성자 없이 할당한 객체를 {@link NmsBoundCalls#bind} 로 묶는다(행동 보기와 같은 길). {@code => bound} 필드(불길함·평화 규칙 무시)는
 * 서버 시련 스포너의 같은 이름 필드로 읽고 쓴다({@link NmsBlockEntityFields} — 스레드 규칙도 그쪽, 월드 밖 블록 엔티티는 아직 잇지 않음).
 * 설정 칸 {@code config}(2단계, 1.21.5 부터 보통·불길 설정과 쿨다운·거리가 한 레코드)는 서버 설정의 저장 꼴 NBT 를 Paper 코덱({@code TrialSpawnerConfig.CODEC})으로 바꾼 레코드다 —
 * 서버 값이 그대로면 같은 레코드 객체를 돌려주고(바닐라 필드처럼), 대입은 코덱으로 저장 꼴로 바꿔 서버가 싣는다(서버 load 의 범위 검사 그대로).
 * 데이터 칸 {@code data}(3단계)는 서버 TrialSpawnerData 에 묶인 또 하나의 할당 보기다: 시각·개수는 원시형 그대로, 감지한 플레이어·현재 몹은 살아 있는 UUID 집합 보기
 * ({@link NmsUuidSetView}), 다음 스폰 데이터는 Paper SpawnData 코덱, 배출 전리품 표는 이름 ↔ ResourceKey(둘 다 서버 값이 그대로면 같은 Optional 객체).
 * 상태 접근(4단계)은 블록 엔티티 보기 자신, 엔티티 고르기는 Paper 가 늘 넘기는 SELECT_FROM_LEVEL, 플레이어 감지는 서버의 두 감지와 같은 이름의 Paper 상수다
 * (그 밖의 감지 — 시험용 SHEEP·플러그인 람다 — 를 넣으면 서버가 못 해서 UnsupportedNmsCall). 블록 엔티티마다 늘 같은 보기를 준다.
 */
public final class NmsTrialSpawners {

    private NmsTrialSpawners() {}

    /** 블록 엔티티마다 하나. 블록 엔티티가 든다(바닐라 final 필드처럼) — 전역 표에 두면 값이 열쇠를 붙들어 지워지지 않는다. */
    public static TrialSpawner trialSpawner(BlockEntity self) {
        return (TrialSpawner) self.furnaceOwn("part:trialSpawner", () -> {
            TrialSpawner v = (TrialSpawner) NmsBoundBehaviors.allocate(TrialSpawner.class);
            NmsBoundCalls.bind(v, new Handle(self));
            return v;
        });
    }

    /** 서버가 아는 플레이어 감지(바닐라 상수 이름). */
    private static final String[] DETECTORS = {"NO_CREATIVE_PLAYERS", "INCLUDING_CREATIVE_PLAYERS"};

    /** trialspawner 패키지 껍데기의 정적 상수(손 코드가 껍데기 멤버를 이름으로 못 불러 반사로 읽는다). */
    private static Object constant(String cls, String name) {
        try {
            return Class.forName("net.minecraft.world.level.block.entity.trialspawner." + cls, true, NmsTrialSpawners.class.getClassLoader()).getField(name).get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(cls + "." + name, e);
        }
    }

    /** 설정 묶음({@code TrialSpawner.FullConfig}) 이 갈라져 있는 서버 필드 넷. */
    private static final String CONFIG = "TrialSpawner#config", NORMAL = "TrialSpawner#normalConfig", OMINOUS = "TrialSpawner#ominousConfig",
            COOLDOWN = "TrialSpawner#targetCooldownLength", RANGE = "TrialSpawner#requiredPlayerRange";

    /** 마지막으로 돌려준 설정: 서버 저장 꼴과 그 레코드(서버 값이 그대로면 같은 객체). */
    private record Memo(NbtCompound saved, Holder<TrialSpawnerConfig> config) {}

    /** 서버 시련 스포너로 가는 손잡이. */
    private static final class Handle implements NmsBoundView {
        private final BlockEntity be;
        private final Map<String, Memo> memo = new java.util.concurrent.ConcurrentHashMap<>();

        Handle(BlockEntity be) { this.be = be; }

        @Override
        public boolean furnaceBound() { return true; }

        /** 데이터 보기(처음 읽을 때 만든다 — 바닐라 final 필드라 늘 같은 객체). */
        private volatile TrialSpawnerStateData data;

        @Override
        public Object furnaceBoundField(String key) {
            switch (key) {
                case "TrialSpawner#data": return data();
                // 상태 접근은 블록 엔티티 자신(Paper 블록 엔티티 생성자가 this 를 넘긴다), 엔티티 고르기는 Paper 가 늘 넘기는 SELECT_FROM_LEVEL(서버엔 칸이 없다)
                case "TrialSpawner#stateAccessor": return be;
                case "TrialSpawner#entitySelector": return constant("PlayerDetector$EntitySelector", "SELECT_FROM_LEVEL");
                case "TrialSpawner#playerDetector": return constant("PlayerDetector", (String) NmsBlockEntityFields.named(be, key));
                case CONFIG: return config();
                default: return NmsBlockEntityFields.named(be, key);
            }
        }

        private volatile TrialSpawner.FullConfig fullConfig;

        /** 서버 필드 넷으로 만든 설정 묶음(서버 값이 그대로면 같은 객체). */
        private TrialSpawner.FullConfig config() {
            Holder<TrialSpawnerConfig> normal = config(NORMAL), ominous = config(OMINOUS);
            int cooldown = (Integer) NmsBlockEntityFields.named(be, COOLDOWN), range = (Integer) NmsBlockEntityFields.named(be, RANGE);
            TrialSpawner.FullConfig c = fullConfig;
            if (c != null && c.normal() == normal && c.ominous() == ominous && c.targetCooldownLength() == cooldown && c.requiredPlayerRange() == range) return c;
            return fullConfig = new TrialSpawner.FullConfig(normal, ominous, cooldown, range);
        }

        private Holder<TrialSpawnerConfig> config(String key) {
            NbtCompound saved = (NbtCompound) NmsBlockEntityFields.named(be, key);
            Memo m = memo.get(key);
            if (m != null && m.saved.equals(saved)) return m.config;
            Holder<TrialSpawnerConfig> c = NmsTrialCodecs.parseConfig(CompoundTag.fromFurnace(saved))
                    .orElseThrow(() -> new IllegalStateException("server trial spawner config does not parse: " + saved));
            memo.put(key, new Memo(saved, c));
            return c;
        }

        private TrialSpawnerStateData data() {
            TrialSpawnerStateData d = data;
            if (d != null) return d;
            synchronized (this) {
                if (data == null) {
                    TrialSpawnerStateData v = (TrialSpawnerStateData) NmsBoundBehaviors.allocate(TrialSpawnerStateData.class);
                    NmsBoundCalls.bind(v, new DataHandle(be));
                    data = v;
                }
                return data;
            }
        }

        @Override
        public void furnaceSetBoundField(String key, Object value) {
            if (key.equals("TrialSpawner#playerDetector")) {
                String name = null;
                for (String n : DETECTORS) if (value == constant("PlayerDetector", n)) name = n;
                if (name == null) throw new UnsupportedNmsCall("TrialSpawner#playerDetector", "the server detects only players with or without creative mode");
                NmsBlockEntityFields.setNamed(be, key, name);
                return;
            }
            if (!key.equals(CONFIG)) {
                NmsBlockEntityFields.setNamed(be, key, value);
                return;
            }
            var full = (TrialSpawner.FullConfig) java.util.Objects.requireNonNull(value, key);
            setConfig(NORMAL, full.normal());
            setConfig(OMINOUS, full.ominous());
            NmsBlockEntityFields.setNamed(be, COOLDOWN, full.targetCooldownLength());
            NmsBlockEntityFields.setNamed(be, RANGE, full.requiredPlayerRange());
            fullConfig = full;
        }

        private void setConfig(String key, Holder<TrialSpawnerConfig> c) {
            Object tag = NmsTrialCodecs.encodeConfig(c).orElseThrow(() -> new IllegalArgumentException("trial spawner config does not encode: " + c));
            NmsBlockEntityFields.setNamed(be, key, ((CompoundTag) tag).furnace());
            // 서버가 실은 값의 저장 꼴과 대입한 레코드를 짝지어, 바로 읽으면 같은 객체가 나온다(바닐라 필드 대입처럼)
            memo.put(key, new Memo((NbtCompound) NmsBlockEntityFields.named(be, key), c));
        }
    }

    /** 마지막으로 돌려준 Optional 칸: 서버 값과 그 Optional(서버 값이 그대로면 같은 객체). */
    private record Last(Object saved, Optional<?> value) {}

    /** 서버 TrialSpawnerData 로 가는 손잡이. */
    private static final class DataHandle implements NmsBoundView {
        private final BlockEntity be;
        private final NmsUuidSetView detectedPlayers, currentMobs;
        private final Map<String, Last> last = new java.util.concurrent.ConcurrentHashMap<>();

        DataHandle(BlockEntity be) {
            this.be = be;
            this.detectedPlayers = new NmsUuidSetView(be, "TrialSpawnerData#detectedPlayers");
            this.currentMobs = new NmsUuidSetView(be, "TrialSpawnerData#currentMobs");
        }

        @Override
        public boolean furnaceBound() { return true; }

        private static final String NEXT = "TrialSpawnerData#nextSpawnData";

        private static NbtCompound encodeNext(Optional<?> v) {
            return v.isEmpty() ? null : NmsSpawnCodecs.encodeData((net.minecraft.world.level.SpawnData) v.get())
                    .map(t -> ((CompoundTag) t).furnace()).orElseThrow(() -> new IllegalArgumentException("spawn data does not encode: " + v));
        }

        /** 태그를 고치면 서버에 되쓰는 스폰 데이터(아직 현재 값일 때만 — 바뀌어 끼워졌으면 끊어진 사본). */
        private net.minecraft.world.level.SpawnData watchedNext(net.minecraft.world.level.SpawnData d) {
            return NmsLinkedSpawner.watched(d, self -> {
                Last l = last.get(NEXT);
                if (l == null || l.value.orElse(null) != self) return;
                NmsBlockEntityFields.setNamed(be, NEXT, encodeNext(l.value));
                last.put(NEXT, new Last(NmsBlockEntityFields.named(be, NEXT), l.value));
            });
        }

        /** 바닐라 클래스 이름(TrialSpawnerStateData) → 서버 필드 열쇠. */
        private static String server(String key) { return key.replace("TrialSpawnerStateData#", "TrialSpawnerData#"); }

        @Override
        public Object furnaceBoundField(String paperKey) {
            String key = server(paperKey);
            switch (key) {
                case "TrialSpawnerData#detectedPlayers": return detectedPlayers;
                case "TrialSpawnerData#currentMobs": return currentMobs;
                case "TrialSpawnerData#nextSpawnData", "TrialSpawnerData#ejectingLootTable": {
                    Object saved = NmsBlockEntityFields.named(be, key);
                    Last l = last.get(key);
                    if (l != null && java.util.Objects.equals(l.saved, saved)) return l.value;
                    Optional<?> v = saved == null ? Optional.empty() : key.endsWith("#nextSpawnData")
                            ? Optional.of(watchedNext(NmsSpawnCodecs.parseData(CompoundTag.fromFurnace((NbtCompound) saved))
                                    .orElseThrow(() -> new IllegalStateException("server spawn data does not parse: " + saved))))
                            : Optional.of(NmsBlockFields.lootTable((String) saved));
                    last.put(key, new Last(saved, v));
                    return v;
                }
                default: return NmsBlockEntityFields.named(be, key);
            }
        }

        @Override
        public void furnaceSetBoundField(String paperKey, Object value) {
            String key = server(paperKey);
            switch (key) {
                case "TrialSpawnerData#nextSpawnData" -> {
                    Optional<?> v = (Optional<?>) java.util.Objects.requireNonNull(value, key);
                    // 넣은 스폰 데이터는 쓰기 통과 사본으로 기억한다 — Paper getOrCreateNextSpawnData 는 넣은 뒤 칸을 다시 읽어 돌려주고 setEntityId 가 그 태그를 고친다
                    // (스포너 수레·블록 스포너 보기 NmsLinkedSpawner 와 같은 길: 플러그인이 쥔 원래 객체의 태그를 나중에 고치는 것은 서버에 닿지 않는다)
                    Optional<?> kept = v.map(d -> watchedNext((net.minecraft.world.level.SpawnData) d));
                    NmsBlockEntityFields.setNamed(be, key, encodeNext(v));
                    last.put(key, new Last(NmsBlockEntityFields.named(be, key), kept));
                }
                case "TrialSpawnerData#ejectingLootTable" -> {
                    Optional<?> v = (Optional<?>) java.util.Objects.requireNonNull(value, key);
                    NmsBlockEntityFields.setNamed(be, key, v.map(k -> ((ResourceKey<?>) k).location().toString()).orElse(null));
                    last.put(key, new Last(NmsBlockEntityFields.named(be, key), v));
                }
                default -> NmsBlockEntityFields.setNamed(be, key, value);
            }
        }
    }
}
