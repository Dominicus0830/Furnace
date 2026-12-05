# 블록 상태 캐시 값 잇기 (2026-12-05, 레지스트리 연결 스레드)

- 바닐라 `BlockStateBase.Cache` 값(충돌 모양·isCollisionShapeFullBlock·isFaceSturdy 지지 종류×방향·isRedstoneConductor)을 서버 표(`BlockInfo`)에서 손 `BlockStateBase` 로 잇는다.
  상태 표 플래그에 `DYNAMIC_SHAPE`·`COLLISION_FULL_BLOCK`·`REDSTONE_CONDUCTOR` 를 더했고, 충돌 상자·면 지지 비트는 처음 물을 때 서버에서 받아 둔다.
- 캐시 없는 상태(hasDynamicShape — 움직이는 피스톤·셜커 상자 17·대나무·비계·가루눈·뾰족한 점적석)는 바닐라처럼 그 칸에 묻는다:
  `NmsPlacement` → `ChunkInternals.collisionBoxes/collisionFullBlock/isFaceSturdy` → 서버 블록 동작(레벨은 플러그인이 넘긴 NMS 객체의 가상 메서드로 읽음, canSurvive 와 같은 길).
  isCollisionShapeFullBlock 은 뾰족한 점적석·대나무만 늘 거짓(바닐라 재정의), isRedstoneConductor 는 움직이는 피스톤만 늘 거짓(Blocks::never).
- 4인자 `isFaceSturdy(…, SupportType)` 는 손 코드가 전체 껍데기에만 있는 `SupportType` 을 이름으로 써야 해서 명세에 첫 `ref` 줄을 넣었다(서수만 읽음).
- **서버 고침**: 서버 충돌 모양에 블록 어긋남(OffsetType.XZ)이 없었다 — 대나무(최대 0.25)·뾰족한 점적석(0.125)의 충돌 모양이 칸마다 옮겨지지 않아
  엔티티 충돌·점적석 물방울 통과 판정이 바닐라와 달랐다. 두 동작이 `getCollisionShape` 를 덮어써 `Mth.getSeed(x, 0, z)` 어긋남만큼 옮긴다
  (`BlockBehavior.offsetXZ`). 충돌 표는 이제 두 블록을 문맥 블록(DYNAMIC)으로 본다(`CollisionScanParityTest.CONTEXTUAL`).
- 남은 것: 서버 바깥 모양(getShape)도 어긋남이 없다(꽃·풀·대나무 등 — 시선·클릭 판정). 셜커 상자 열린 뚜껑 충돌(블록 엔티티 진행도)은 서버에 없다 — 정답기 중립 지도는 블록 엔티티를 모형화하지 않아 이 칸은 "지도 밖"으로 빠진다.
- 대조: `BlockStateOracleTest` 의 cacheValues — 26,684 상태 × (충돌 상자·꽉 찬 충돌·면 지지 18비트·레드스톤 전도·원점과 씨앗이 다른 세 칸의 충돌 상자) 132,862칸 다름 0, 지도 밖 558칸.
