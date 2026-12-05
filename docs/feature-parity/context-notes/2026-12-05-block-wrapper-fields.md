# 블록 감싸개 필드 잇기 — 액체·드롭 표·화분·액체 블록·덩굴 (2026-12-05)

## 무엇
- 블록 객체는 블록 표(NmsBlocks)가 ShimCtor 로 만들어 Paper 생성자가 채우는 인스턴스 필드가 비어 있다. 몸통 복사가 그 필드를 읽는 몸통을
  버렸다. 필드 리다이렉트(`block-core2.spec` 의 `=>` 줄, 대상 `NmsBlockFields`)로 서버 값에 잇는다.
  - `BlockStateBase.liquid` — 1.21.1 Blocks 에서 `Properties.liquid()` 를 부르는 블록은 물·용암·거품 기둥 셋뿐(Paper 바이트코드로 셈).
  - `BlockBehaviour.drops` — 서버 blockprops 의 드롭 표 위치(noLootTable 은 `minecraft:empty`). `Registries.LOOT_TABLE` 은 껍데기
    멤버라 손 코드는 `createRegistryKey("loot_table")` 로 만든다(ResourceKey 내부 표로 같은 객체).
  - `FlowerPotBlock.potted`·`LiquidBlock.fluid` — 서버 블록 정의 인자(`potted`·`fluid`, 새 API `BlockStateInternals.blockParam`).
    potted_azalea_bush 의 식물은 azalea(이름 규칙으로 못 만든다).
  - `GrowingPlantBlock.growthDirection`(늘어진·동굴 덩굴 아래, 다시마·뒤틀린 덩굴 위 — 생성자 바이트코드로 확인)·`shape`(상태와 무관한
    고정 모양 = 기본 상태 바깥 모양).
- 패킷 생성기의 빈 채움 shim(Stat·MerchantOffers·ObjectiveCriteria)은 Object 를 상속해 Paper 와 상속 사슬이 달랐다 — 명세 줄로 옮겨
  Paper 머리를 받는다. 중첩 열거형(ObjectiveCriteria$RenderType)은 바깥 클래스 조각 안에 손으로 쓴다(명세 줄로는 못 만든다).

- `Block.defaultBlockState` 필드 → 손 `defaultBlockState()`(같은 객체).
- 몸통 복사 정적 조각: `ThreadLocal.withInitial`·`new ThreadLocal` 값은 "바뀌는 형식"이 아니라 그릇 하나로 본다(CustomData.SERIALIZE_CUSTOM_AS_SNBT —
  아이템 기본 컴포넌트 대조 같음 83→91).

## 함정
- 명세에 새 클래스를 넣을 때 그 클래스가 패킷 빈 채움 shim 이면 잠금을 먼저 만들어야 한다: 잠금이 바깥 클래스만 갖고 중첩 형식이 없으면
  패킷 생성기가 "outer class of a nested type is not generated" 로 멈춘다 → 잠금을 커밋 판으로 되돌리고 `shimLock` 부터.
- 블록 하위 클래스 필드는 긴 꼬리다(이 묶음 +52 메서드). 남은 큰 뿌리는 아이템 스택 components 지도·마법 부여 레코드·블록 상태 Cache 객체.

## 숫자(실측)
- 몸통 복사 메서드 16,255 → 16,307 → 16,341(기본 상태·ThreadLocal). 정답기(블록 상태·모양·레지스트리·상태 정의·엔티티) 다름 0. NmsBlockFieldsTest 5개 통과.
