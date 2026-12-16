# 레벨 shim — 길 종류 캐시·Paper 표지 칸·EntityLookup 상자 찾기 (2026-12-16)

설계: `docs/compat/level-shim-roots-design-2026-12-16.md`(1.1·2·4.1). Paper 1.21.1-133 바이트코드로 확인.

- **길 종류 캐시:** Paper `ServerLevel#sendBlockUpdated` 는 첫머리에서 조건 없이 `pathTypesByPosCache.invalidate(pos)`. 서버 길찾기는 상태별 메모라 늘 최신 →
  shim 칸은 늘 계산하는 하위 클래스 `NmsPathTypeCache`(무효화 이음 불필요, 여러 region 스레드 안전). Paper 캐시가 플래그 2 없는 쓰기 뒤 낡는 것은 따라 하지 않는다(서버와 같게).
  - 함정: 보호 정적 `WalkNodeEvaluator.getPathTypeFromState` 는 다른 패키지에서 못 부른다 → 하위 클래스 안 정적 도우미(`Access extends WalkNodeEvaluator`, 만들지 않음).
  - 함정: 참조 틀(ref) 상위 클래스의 생성자는 껍데기 jar 없는 일반 시험에서 던진다 → 레벨 생성 때 만드는 값은 `create()` 가 null 로 받는다(그때는 칸을 읽는 Paper 몸통도 없다).
- **pvpMode:** 필드 리다이렉트 `=> NmsLevelFields.pvpMode port write`. Level 은 `owner=` 가 없는 class 줄이라 `read=any write` 는 생성기가 거절 — 서버 `setPvp` 가 아무 스레드라 `port`(접근자 검사 없음).
- **preventPoiUpdated:** Paper `Level#notifyAndUpdatePhysics` 끝 `if (!preventPoiUpdated) onBlockStateChange`. 서버 `ChunkLevel.preventPoiUpdated` + `ChunkInternals.withoutPoiUpdatesNow`
  (쓰기 동안만 켬, 이어진 이웃 쓰기도 같은 레벨이면 같이 건너뜀 — Paper 와 같다). shim `setBlock`·`destroyBlock` 이 전역 스레드일 때만 감싼다.
- **captureDrops:** Paper `ServerLevel#addEntity` 순서 = 지움 → 빈 아이템(거짓) → captureDrops(목록, 참). shim 은 `Entity.furnaceAddResult` 의 이벤트 길에 같은 순서로.
  서버 부수기(`destroyBlock(drop=true)`)는 떨굼을 바로 세상에 넣으므로 칸이 차 있으면 거절 — 월드 밖 ItemEntity 가 아이템을 못 갖는 것이 막힌 곳(엔티티 갈래).
- **EntityLookup:** Paper `Level#getEntities`·`getEntitiesOfClass` 몸통이 `EntityLookup#getEntities` 4종(+개수 제한·드래곤 부위 뺀 판)을 부른다. 서버 `entitiesInBoxNow` 로 번역.
  Paper 제한 판은 담은 뒤 `size() >= maxCount` 면 멈춤(0 이어도 하나 담는다). 차례는 서버(바닐라) 차례 — Paper 는 청크·구역 차례.
- 측정(클라우드 재현, T-263): 살아 있음 46,572 → 46,703, 던짐 8,533 → 8,439(−94). 안정 기준 36,976 → 37,072.
