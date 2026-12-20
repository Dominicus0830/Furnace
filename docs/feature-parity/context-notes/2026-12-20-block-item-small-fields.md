# 작은 블록·아이템 값 묶음 (12-20)

shim 세계에 값이 없어 Paper 몸통을 막던 작은 뿌리들을 한 번에 채웠다(던지는 메서드 −63, 로컬 측정).

## 생성기: 기본값만 넣는 정적 필드 (`BodyCopies.onlyDefaultWritten`)
Paper jar 어디서든(초기화 포함) 넣는 값이 늘 JVM 기본값(0·false·null)인 non-final 정적 필드는 Paper 에서도 값이 영영 기본값이다.
`DispenserBlock.eventFired` 가 그렇다(1.21.1 Paper 는 `<clinit>` 과 `dispenseFrom` 에서 false 만 넣는다). 이런 필드를 "값 없는 정적 필드"로 죽이지 않는다.
판정은 PUTSTATIC 바로 앞 명령이 ICONST_0·ACONST_NULL 등인지로 한다(이름표·다른 명령이 끼면 기본값이 아니라고 본다, 핸들로 넣는 곳도 아님).

## 정적 표: 레지스트리에서 처음 쓸 때 짠다 (`NmsLazyMap`)
Paper 는 블록·아이템 생성자가 부트스트랩 동안 채우고 그 뒤로는 레지스트리가 얼어 더 바뀌지 않는 표다.
- `FlowerPotBlock.POTTED_BY_CONTENT`(내용물 → 화분, 빈 화분은 공기 → flower_pot), `InfestedBlock.BLOCK_BY_HOST_BLOCK`(같음 비교), `DyeItem.ITEM_BY_COLOR`(EnumMap).
- 클래스 초기화가 블록 표를 만드는 도중에 일어날 수 있어(블록 객체를 만들면 그 클래스가 초기화된다) 초기화 때가 아니라 처음 쓸 때 짠다.
- `InfestedBlock.HOST_TO_INFESTED_STATES`·`INFESTED_TO_HOST_STATES` 는 Paper 처럼 빈 IdentityHashMap 으로 시작하는 캐시(Paper 몸통이 채운다).

## 정의 인자 생성자 필드
`DropExperienceBlock.xpRange`(experience: 수 = ConstantInt, 묶음 = UniformInt; SculkBlock 은 생성자 상수 1), `PistonBaseBlock.isSticky`(sticky),
`FlowerBlock.suspiciousStewEffects`(목록, duration 없으면 코덱 기본 160), `LayeredCauldronBlock.precipitationType`(precipitation).
서버 `blockParam` 이 목록 안으로 번호로 들어가게 했다(`suspicious_stew_effects/0/id`). 형식 `SuspiciousStewEffects`·`Biome$Precipitation` 은 ref 줄(Paper 껍데기가 이긴다).

## 게으른 캐시 필드
`Ingredient.stackingIds` 는 Paper `getStackingIds` 가 처음 부를 때 채우는 캐시라 손 클래스에 진짜 필드로 두었다.

## 시험
`BlockStateOracleTest` 의 `ctorParamFields`: 위 값과 `Ingredient.of(흙, 돌, 참나무 판자).getStackingIds()` 가 바닐라와 같다(1,113줄 differ=0).
공개 접근자가 없는 생성자 필드는 바닐라는 반사, shim 은 리다이렉트 대상을 직접 불러 견준다(연결은 생성기 관문이 본다).

## 남은 것
`DispenserBlock.DISPENSER_REGISTRY`(발사 동작 표, 약 24개): 플러그인이 `registerBehavior` 로 넣는 동작이 서버 발사기에 닿아야 해서 서버 쪽 걸이가 필요하다.
