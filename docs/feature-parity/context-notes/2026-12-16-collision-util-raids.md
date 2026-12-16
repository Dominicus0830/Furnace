# moonrise CollisionUtil 손 클래스 + 습격 보기 (2026-12-16, 레벨 shim 뿌리 3차)

설계: `docs/compat/level-shim-roots-design-2026-12-16.md` §4.2·§1.2.

## 무엇
- Paper 바깥 코드(Entity#collide·Level#noCollision·findSupportingBlock·Spider#tick 등)가 부르는 `ca.spottedleaf.moonrise.patches.collisions.CollisionUtil` 이
  shim 세계에 없어 몸통 복사가 막혀 있었다. 호환 계층 손 클래스로 넣었다(상자 수학은 Paper 바이트코드 그대로, 레벨 읽기는 서버 충돌 수집 다리).
- 서버 다리: `ChunkInternals.blockCollisionsNow`(서버 `scanCollisions` 를 그대로 — 칸마다 옮긴 상자 + 상태 번호, 불러오지 않은 청크 먼저 알림),
  `entityCollidersNow`(서버 `ChunkLevel.entityColliders` — `entityCollisions` 와 같은 조건·순서로 엔티티 자체를 넘김).
- 보더: shim `WorldBorder#getCollisionShape`·`isInsideCloseToBorder` 를 바닐라 식으로 채움.

## 함정
- **처음부터 겹친 상자는 Paper ≠ 바닐라.** 바닐라 `VoxelShape#collide` 는 격자 칸 단위라 울타리 기둥(1/8 격자)에 반쯤 들어간 상자를 칸 경계(예: z 7.5)에서 막는다.
  Paper moonrise 는 한 상자 모양을 `collideX(AABB, AABB, move)` 로 다뤄 이미 겹친 상자는 막지 않는다. 대조 시험은 처음 겹치지 않은 상자만 견준다(모두 견줬을 때 2,000번 중 103번이 이 까닭으로 달랐다).
- Paper 엔티티 충돌은 상자를 1e-7 **좁혀** 찾는다(바닐라 getEntityCollisions 는 넓힘). Paper 를 따랐다.
- 손 `AABB` 에는 `inflate` 같은 메서드가 없다(껍데기 몸통) — 호환 계층 `src/main` 코드에서는 생성자로 직접 만든다.
- `DiscreteVoxelShape#isFull` 은 오버로드가 있어 명세 ref 줄에 서술자를 적어야 한다(`isFull(III)Z`).
- `Block#setType(.., false)`(물리 없이)는 Furnace 가 거절한다(시험에서 블록 놓기는 물리 있는 setType).
- `Entity.collisionLoadChunks`(Paper 필드)를 손 `Entity` 에 그냥 더해도 BodyCopies 가 받지 않는다 — 감싸개 손 shim 은 인스턴스 필드를 연결 줄(`=> … port`)로만 읽는다(엔티티 갈래 일).

## 숫자 (T-263, 클라우드 재셈)
- 2차 뒤 던짐 8,311 → 3차 8,282(−29), 동작 46,852 → 46,886. 안정 기준 37,201 → 37,230.
- 남은 다음 막힘: `Entity.collisionLoadChunks` 9, `CollisionVoxelShape` 4, `ChunkSystemEntity` 3, `LazyEntityCollisionContext` 2, `Entity.blocksBuilding` 2.

## 같은 PR: 습격 보기 (설계 §1.2)
- `Raid`·`Raids` 손 조각이 서버 습격을 비춘다(`RaidRef` 읽기, 쓰기는 징조·멈춤·영웅). 던짐 8,282 → 8,234(−48).
- 함정: 손 조각 필드를 Paper 와 같은 이름·형식(`level`·`numGroups`)으로 두면 그 필드만 읽는 Paper 몸통이 합쳐진다(처음 `furnaceLevel` 이름·numGroups 없음일 때보다 −7).
- 함정: 서버 습격은 중심 칸의 region 이 들어 `Raids#get(id)` 는 번호만으로 찾을 수 없다 — 이미 비춘 습격만, 나머지는 거절. `getNearbyRaid` 도 그 칸의 소유 스레드에서만(다른 region 칸이면 ThreadOwnershipException).
- 함정(시험): 껍데기 `ServerLevel` 은 `getDeclaredMethods` 가 껍데기 밖 형식(alternate current) 때문에 NoClassDefFoundError — 컴파일 보기에 없는 Paper 메서드는 `MethodHandles.publicLookup().findVirtual` 로 부른다.
