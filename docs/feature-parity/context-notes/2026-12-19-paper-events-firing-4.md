# Paper 이벤트 발사 다리 4부 (2026-12-19)

## PlayerBedFailEnterEvent
- Paper `BedBlock.useWithoutItem` 는 바닐라와 순서가 다르다(javap): 머리 칸으로 고른 뒤 **사용 중이면** `!canSetSpawn` 일 때만 폭발, 아니면 마을 사람 깨우기·occupied 메시지. **사용 중이 아니면** (차원과 상관없이) `startSleepInBed` 를 부르고(PlayerBedEnterEvent 가 NOT_POSSIBLE_HERE 로 먼저 불린다) 문제가 있으면 `PlayerBedFailEnterEvent(플레이어, FailReason[문제 순번], 침대 칸, willExplode=!bedWorks, 문제 메시지)`. 취소면 끝, willExplode 면 explodeBed, 아니면 이벤트 메시지를 액션바로(문제 메시지가 있었을 때만). FailReason 순서는 BedSleepingProblem 과 같다.
- Furnace 는 바닐라대로 `!canSetSpawn` 이면 바로 터뜨렸다 → Paper 순서로 고침(`BedBlock.useWithoutItem`, 폭발 코드는 `explodeBed` 로 뺌). 네더·엔드에서 안 쓰는 침대는 PlayerBedEnterEvent → FailEnter(willExplode 기본 true) → 폭발 순.

## PlayerChangeBeaconEffectEvent · PlayerStatisticIncrementEvent (PR 묶음 2)
- 비콘: Paper `BeaconMenu.updateEffects` 는 (1) 보조가 재생이 아니고 주가 있으며 둘이 다르면 보조를 지우고 (2) 지불이 있으면 이벤트 → 취소 아니면 효과(null=없음)를 넣고 `willConsumeItem` 일 때만 1개 소모한다. 서버 `BeaconMenu.updateEffects(primary, secondary, hook)` 가 같은 순서다(훅 없으면 이벤트만 빠진 같은 동작). 1번 정리는 이전에 서버에 없었다.
- 통계: Paper `StatsCounter.increment` 가 값을 올리기 전에 `handleStatisticsIncrease`(이전 값, min(이전+n, MAX)) → 취소하면 올리지 않는다. 호환 계층이 이동·시간 20개(CraftEventFactory switch)와 Bukkit 대응이 없는 통계는 건너뛴다. 점수판 목표(`onStat`)는 Paper 도 따로 올라간다.
- **PlayerLinksSendEvent 는 보류(설계 필요)**: Paper 는 구성 단계에 이미 ServerPlayer 가 있어 Bukkit Player 를 이벤트에 싣는다. Furnace 는 구성이 끝나고 Player 를 만든다(ConnectionHandler 의 `new Player`, 저장 데이터·엔티티 번호가 먼저 필요). 구성 단계 Bukkit Player 를 어떻게 줄지(Player 를 앞당겨 만들기 vs 구성 단계 전용 보기) 결정이 필요하다.

## PlayerArmSwingEvent
- Paper `handleAnimate`: LEFT_CLICK_AIR/BLOCK 알림 뒤에 `PlayerArmSwingEvent`(손) → 취소면 `swing` 을 부르지 않는다. 서버는 `Region.armSwing` 이 훅을 부르고 취소면 `actor.swing` 을 건너뛴다. Bukkit `PlayerAnimationEvent` 하위라 부모 처리기도 받는다(EventBridge.owners).
- 겉날개 부스트·발사체 발사: Paper 는 엔티티를 만든 뒤(월드에 넣기 전) `getBukkitEntity()` 를 이벤트에 싣고 취소면 `addFreshEntity` 를 건너뛴다. Furnace 는 EntityHandle 이 소유 region 의 스냅샷이라 월드 밖 엔티티의 쓰기가 사라진다. 길은 호환 `DetachedEntityHandle` + 서버 `ChunkInternalsImpl.applyOp`(조작 목록 재생)를 쓰는 것: 서버가 만든 엔티티를 NBT(Load)로 호환에 넘겨 분리 핸들을 만들고, 플러그인이 쓴 조작 목록을 서버가 진짜 엔티티에 재생한 뒤 넣는다. 아직 구현 전(설계만).
