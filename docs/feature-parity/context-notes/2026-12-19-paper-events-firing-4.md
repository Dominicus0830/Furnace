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

## PlayerLaunchProjectileEvent · PlayerElytraBoostEvent (월드 밖 엔티티 길 확정)
- 앞 노트의 "새 Backing 필요" 판단은 틀렸다. 스폰 이벤트(CreatureSpawn·ProjectileLaunch)가 이미 `EntityHandle.of(host, 아직 월드에 없는 서버 엔티티)` 를 싣고, 그 핸들의 `stateNow` 는 "엔티티를 따라가는 대기열이 쥔 서버 엔티티"를 직접 읽고 써서 월드 목록에 오르기 전에도 소유 스레드(이벤트 처리기 안)에서 바로 동작한다. 같은 길을 쓰므로 분리 핸들·조작 재생은 필요 없다. 호환 `Compat.entity` 도 같은 핸들을 Craft 엔티티로 감싼다.
- Paper 순서(javap): 눈덩이·달걀·진주·경험치 병·물약·바람 충격구는 만들고 `shootFromRotation` 한 뒤 이벤트 → 취소·`addFreshEntity` 실패면 `updateInventory` + FAIL, 아니면 통계 → `shouldConsume` 이면 소모, 아니면 손 다시 보내기. 폭죽(블록 위)은 취소·넣기 실패 → FAIL, 폭죽 부스트는 취소·넣기 실패여도 결과는 SUCCESS(손 아이템 그대로)이고 손만 다시 보낸다. 이전 서버는 부스트 실패를 FAIL 로 돌렸다(Paper 와 다름) — 고쳤다.
- 삼지창(TridentItem.releaseUsing)도 같은 이벤트를 부른다: `Tridents.release` 가 쏜 직후 월드에 넣기 전에 부르고, 취소면 손·내구도 그대로 되돌리며, consume 을 끄면 던진 뒤에도 손에 그대로 둔다(내구도도 안 씀). Paper 는 내구도를 이벤트 뒤 shouldConsume 일 때만 깎는데 Furnace 는 먼저 깎고 되돌리는 순서라 결과는 같다.

## PlayerLinksSendEvent · 플레이어 일찍 만들기 (도미니코 선택 A, Paper 와 같음 확인)
- Paper 는 `PlayerList.canPlayerLogin`(PlayerLoginEvent 앞)에서 `new ServerPlayer(server, 오버월드, profile, ClientInformation.createDefault())` 를 만들어 구성 리스너에 넘기고, `getPlayerForLogin` 이 같은 객체를 재사용하며(`updateOptions` 만 갱신) 저장 데이터는 `placeNewPlayer` 에서 읽는다. 생성자는 월드 공유 스폰에 놓는다. 구성 단계 `PlayerLinksSendEvent` 는 이 객체의 CraftPlayer 를 싣는다.
- Furnace: `ConnectionHandler.earlyPlayer(ctx)` 가 구성 진입 때 Player 를 만들어(엔티티 번호 발급·시험용 프로필 훅·차원=기본 월드) 링크 이벤트에 주고, `onEnterPlay` 가 같은 객체를 이어 쓴다(번호도 그대로). 재구성(play→config)이면 새로 만든다. Player 생성자는 이미 공유 스폰에 놓는다(코드 주석).
- 링크 이벤트의 목록은 접속자별 사본 — 바꿔도 서버 전체 목록은 그대로(`CraftServerLinks.detachedOf`/`furnaceLinks`).
- 한계: 구성 단계에서 만들어진 Player 로 플러그인이 월드 관련 쓰기를 하면 월드 입장 전 상태라 Paper 와 같은 한계가 있다(같은 모양이므로 차이 없음으로 본다). 접속 끝까지 가는 시험 틀(실제 접속 + 링크 구독)은 없어 훅 시험(PluginApiStage3Test)·다리 시험·LoginFlowTest·net 시험 묶음으로 확인했다.

## BeaconDeactivatedEvent(제거 때) · EntityCreatePortalEvent
- Paper `BeaconBlockEntity.setRemoved` 는 제거마다(블록 치움·청크 내림 포함) `BeaconDeactivatedEvent` 를 부르고, 단 수>0 이고 빛줄기가 있으면 `block.beacon.deactivate` 소리도 낸다. 서버 `BlockEntity.setRemoved` 는 레벨을 몰랐다 → `BlockEntity.attachLevel`(기본 아무 일 없음)을 `ChunkLevel.addBlockEntity` 가 부르고, `BeaconBlockEntity` 가 레벨을 받아 두었다가(틱에서도 갱신) `setRemoved` 에서 이벤트·소리. 같은 제거가 두 번 불려도 한 번만(서버의 ChunkColumn.putBlockEntity 가 옛것을 한 번 더 지움). 한계: 디스크에서 읽고 첫 틱 전에 지워진 신호기는 레벨을 몰라 알리지 않는다(그때는 빛줄기도 없어 소리는 맞다).
- EntityCreatePortalEvent: Paper 1.21.1 서버 클래스 어디에서도 부르지 않는다(grep) → 발사할 곳이 없다. 할 일 없음.
