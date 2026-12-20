# 블록 상태가 만들 때 잡아 두는 값 (12-20)

Paper `BlockStateBase` 는 생성자와 `initCache` 에서 상태마다 값을 필드에 잡아 둔다. shim 세계에는 이 필드에 값을 넣는 곳이 없어
필드를 읽는 Paper 몸통(질식·시야 판정, 악기, 큰 충돌 모양 등)이 전부 던졌다. 이 필드들을 `NmsBlockStateFields` 로 리다이렉트했다
(`block-core2.spec`, `pure` — 값이 상태마다 고정이라 서버 쓰기는 없다).

| 필드 | 값을 얻는 곳 |
|---|---|
| isSuffocating·isViewBlocking·emissiveRendering·instrument·spawnTerrainParticles | `NmsBlockBehaviourProperties` 가 서버 블록 표로 다시 짠 Properties 의 같은 이름 필드 |
| shapeExceedsCube | Paper: `cache == null \|\| cache.largeCollisionShape`. 캐시 없음 = 서버 상태 표의 DYNAMIC_SHAPE 깃발. 있으면 충돌 상자가 0~1 밖으로 나가는가 |
| isConditionallyFullOpaque | `canOcclude() & useShapeForLightOcclusion()` |
| opacityIfCached | 캐시 없음이거나 위 값이 참이면 -1, 아니면 `getLightBlock` |
| emptyCollisionShape | 캐시 있음이고 충돌 모양이 비었는가 |

`cachedCraftBlockData`(`BlockStateBase`)·`cachedMaterial`(`BlockState`)은 Paper 가 처음 부를 때 채우는 게으른 캐시라 손 필드로 진짜 필드를 두었다
(복사된 Paper 몸통이 그대로 채운다).

## 함정
- `BlockStateBase` 는 `BlockBehaviour` 조각 안의 손 중첩 클래스라 생성기가 리다이렉트용 거울 필드를 만들지 않는다.
  거울 필드를 손으로 선언하지 않으면 리다이렉트가 "필드 없음"으로 죽는다(−6 → −21 차이).
- `cache` 필드 자체(형 `BlockStateBase$Cache`)는 Paper 에서 패키지 전용 클래스라, 생성된 `FieldRedirects` 자바 소스가 형 이름을 못 써 리다이렉트할 수 없다.
  이 필드에 기대는 메서드 약 19개는 남았다(생성기가 접근 못 하는 형의 리다이렉트를 바이트코드로 내야 풀림).
- id1·id2(moonrise 해시)는 만든 순서에 따른 값이라 같은 값을 보장할 수 없어 건드리지 않았다.

## 시험
`BlockStateOracleTest` 의 `stateInitFields`: 모든 상태에서 hasLargeCollisionShape·instrument·shouldSpawnTerrainParticles·
isSuffocating·isViewBlocking·emissiveRendering(빈 세계 원점)이 바닐라와 같은지 본다.
