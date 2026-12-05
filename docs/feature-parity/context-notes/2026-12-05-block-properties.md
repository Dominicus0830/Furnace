# 블록 속성 묶음·블록 생성자·블록 코덱 (2026-12-05)

## 한 일
- 손 `Block(Properties)` 생성자: Paper 처럼 `BuiltInRegistries.BLOCK.createIntrusiveHolder` 를 불러 얼린 레지스트리의
  "This registry can't create intrusive holders" 로 던진다(클래스 초기화 중에는 서버 블록 표 밖이라 던진다). 손 `registerDefaultState` 도 닿지 않는 자리라 던진다.
  → 하위 블록 생성자(Paper 몸통)가 복사된다.
- BodyCopies: 블록 하위 클래스가 **자기 생성자에서 자기 리다이렉트 필드**를 넣는 PUTFIELD 는 막지 않는다(`blockConstructorWrite`).
  생성자 사슬이 맨 앞에서 늘 던지므로 그 쓰기는 닿지 않고, 서버 표의 블록은 ShimCtor 로 만들어져 이 생성자를 거치지 않는다.
  RedirectFieldChecks 도 선언 클래스 생성자의 쓰기는 받는다. 엔티티 등 다른 계층에는 넓히지 않는다(플러그인이 생성자로 만들 수 있다).
- `BlockBehaviour.properties` 필드 리다이렉트 → `NmsBlockBehaviourProperties`: 블록마다 Paper 빌더(`Properties.of()…`, 몸통 복사)로 다시 짠다.
  값은 서버 블록 표, 술어는 서버 상태별 판정(빈 세계 원점 — 서버 질식 판정이 쓰는 값). 손 `getLootTable` 은 drops 리다이렉트 값.
- 계단 `baseState` 리다이렉트(정의 인자 base_state — 1.21.1 계단 56개 모두 이름만).
- 서버 데이터: `blockprops` 끝에 `forceSolidOn forceSolidOff spawnTerrainParticles offsetType(none·xz·xyz)` 네 칸(도구 ExportBlockProps, stateflags 는 그대로).
  API `BlockStateInternals` 에 질식·시야 막음·발광 비트, `blockSpawnRule`·`blockInstrument`·`blockOffsetType`·`blockForceSolid`·`blockTerrainParticles`.

## 함정
- 힘줌(forceSolidOn)은 상태 표의 legacySolid 로 되짚을 수 없다 — 꽉 찬 블록(울타리·죽은 산호 블록 23개)은 힘줌이 있어도 결과가 같아 안 보인다. 그래서 데이터 칸을 더했다.
- 상태의 `getPistonPushReaction` 은 Paper 가 부술 수 없는 블록(기반암·명령 블록 …)을 BLOCK 으로 바꾼 값 — 속성 묶음에는 서버 표의 원래 값을 쓴다.
- `blockSoundType` 은 블록 속성 값(blockprops)이어야 한다 — 상태별 `getSoundType` 재정의(장식 항아리)를 쓰면 `BlockBehaviour.soundType` 필드가 바닐라(STONE)와 다르다.
  PR 816 의 소리 정답기는 `getSoundType` 만 보아 못 잡았다(이번 속성 정답기가 잡음).
- 껍데기 중첩 클래스는 `getSimpleName` 이 바깥 이름을 달고 나온다(InnerClasses 속성 없음) — 탐침은 마지막 `$` 뒤로 견준다.
- 어긋남 함수(OffsetFunction)는 3인자지만 불린이 아니다 — 술어와 반환 형식으로 가른다.

## 정답기
`BlockStateOracleTest`: 블록 속성 1,060개 다름 0, 블록 코덱 1,060 중 863 같음·197 아직 복사 안 됨(THREW)·다름 0(같음 850 아래로 내려가면 실패).
남은 코덱 뿌리는 긴 꼬리: 손 shim 에 없는 필드(FlowerBlock.suspiciousStewEffects·DropExperienceBlock.xpRange·CrossCollisionBlock.stateToIndex …),
정적 값 없음(InfestedBlock.BLOCK_BY_HOST_BLOCK·BannerBlock.BY_COLOR …), BlockEntityType 생성자.
