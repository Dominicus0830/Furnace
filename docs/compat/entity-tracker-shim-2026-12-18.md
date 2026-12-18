# 엔티티 추적 표 shim 설계 (ChunkMap.entityMap · TrackedEntity · ServerEntity) — 2026-12-18

플러그인(NPC·홀로그램·변장 라이브러리)과 Paper 몸통이 `chunkMap.entityMap.get(id)` 로 엔티티의 추적 상태를 꺼내 **누가 보는지(seenBy)**,
**보는 사람에게 보내기(broadcast)**, **한 사람에게 다시 보이기·숨기기(updatePlayer·removePlayer)**, **스폰 묶음 만들기(serverEntity.sendPairingData)** 를 한다.
Furnace 는 추적을 서버가 한다(몹·물건은 `EntityTracker`, 플레이어는 region 의 `World.trackers`). 그래서 shim 은 서버 추적기를 **비추는 보기**다 —
서버 밖에 두 번째 추적 상태를 만들지 않는다.

## 모양

| 바닐라 | Furnace shim | 근거 |
|---|---|---|
| `ChunkMap.entityMap`(public final `Int2ObjectMap`) | 손 `ChunkMap` 의 같은 필드 = `NmsTrackedEntities`(읽기 전용 지도) | 리다이렉트 없이 진짜 필드 — 반사도 Paper 와 같다 |
| `ChunkMap$TrackedEntity` | 손 `ChunkMap` 안 클래스(번호로 같음) | 엔티티마다 보기를 새로 만들어도 `equals`·`hashCode` 가 바닐라와 같다 |
| `TrackedEntity.seenBy` | 서버 추적 목록(UUID) → 접속, 읽기 전용 | 자기 자신은 빠짐(바닐라와 같음) |
| `ServerEntity`(Paper 클래스) | 플러그인이 만든 것은 Paper 몸통 그대로. 서버 엔티티의 것은 `ref` 하위 클래스로 덮음(E2) | 껍데기를 손 클래스로 바꾸면 플러그인이 만든 ServerEntity 가 깨진다 |

지도에 드는 것: 레벨에 들어와 있는 엔티티 가운데 표지(추적 거리 0) 빼고 — 바닐라 `ChunkMap#addEntity` 와 같다. 넣기·빼기는 서버가 엔티티를 넣고 뺄 때만(플러그인 쓰기는 `UnsupportedOperationException`).
Paper `ChunkMap#addEntity`·`removeEntity` 몸통은 모스라이즈·거리 관리자 때문에 복사되지 않는다(지도 쓰기 길이 열리지 않는다).

## 단계

- **E1(이번)**: `entityMap`, `TrackedEntity` 의 `entity`·`seenBy`·`broadcast`·`broadcastAndSend`·`equals`·`hashCode`.
- **E2(완료)**: `TrackedEntity.updatePlayer`·`removePlayer`·`updatePlayers`·`broadcastRemoved` → 서버(`ChunkLevel#refreshViews`, `EntityTracker#removePlayer`·`broadcastRemoved`) — 엔티티 주인 스레드(`NmsEntities.call`). 플레이어 대상은 region 이 매 틱 다시 보는 길이라 그 길에 "한 사람 지금 다시 보기"를 더한다.
- **E3**: `serverEntity` = `NmsServerEntity`(껍데기 `ServerEntity` 의 Paper 생성자 하위 클래스). `sendPairingData(player, consumer)` 는 서버 `EntityTracker` 의 스폰 묶음(addPairing 이 보내는 것)을 목록으로 받아 API 패킷 → NMS 패킷(`TypedPacketBridge`·`SchemaPacketReverse`)으로 consumer 에 넘긴다. `addPairing`·`removePairing` 은 E2 의 서버 길, `sendChanges` 는 서버가 틱마다 하므로 지금 한 번 더 돌리기, `getPositionBase`·`getLastSent*` 는 서버 추적기의 마지막 보낸 값.
- 그 뒤: Paper `Entity#resendPossiblyDesyncedEntityData`·`CraftEntity#update` 몸통이 E3 로 산다.

## 스레드

읽기(`get`·`seenBy`)는 아무 스레드(서버 추적 목록은 바뀔 때만 만드는 volatile 사본). 바꾸기(E2·E3)는 엔티티 주인 스레드 — 틱 스레드가 아니면 넘겨 기다리고,
다른 region·전역 스레드는 교착을 피해 `ThreadOwnershipException`(다른 NMS 엔티티 호출과 같은 규칙).

## E2 동작(완료)

- `Internals#trackerEdit(대상, 관찰자, op)` 하나로 서버 추적기에 맡긴다. 몹·물건은 `NmsEntities.call` 로 엔티티 주인 스레드에서.
- `updatePlayer` = 붙잡기를 풀고 `ChunkLevel#refreshViews(e, 관찰자, false)`, `broadcastRemoved` = 새 `EntityTracker#sendRemovedKeepViewers`
  (바닐라처럼 seenBy 는 그대로라 다시 보이지 않는다), `moonrise$clearPlayers` = 보는 사람마다 removePlayer.
- `removePlayer` = 서버 추적에서 빼고 **붙잡는다**(`Player#holdTrack`): Paper(모스라이즈) 추적기는 엔티티 청크의 주변 플레이어(청크가 시야 안에 드는 플레이어)가
  바뀔 때만 다시 보므로, 뺄 때의 표지(`EntityTracker#nearbyKey` = 청크 + 주변 플레이어 번호)가 같은 동안은 이동·구역 변경이 있어도 다시 스폰하지 않는다.
  표지가 바뀌면 몹은 `ChunkLevel#trackEntities` 끝(`recheckHeldTracks`)에서, 플레이어 대상은 관찰자 region 의 `updateVisibility` 에서 풀고 다시 본다.
  몹이 다른 region 으로 건너가면(청크가 바뀜) 푼다. 차원을 옮기면 모두 푼다.
- 플레이어 대상의 `removePlayer` 는 관찰자 주인 스레드에서 `Region#untrackPlayerEntity`.

## E3 동작(완료)

- `TrackedEntity.serverEntity` = `NmsServerEntity`(껍데기 `ServerEntity` 하위, NMS 엔티티마다 하나). Paper 생성자 몸통이 엔티티를 읽으므로(위치·속도·각도·`onGround`·
  `getEntityData().getNonDefaultValues()`) 몹은 주인 스레드(`NmsEntities.call`)에서, 플레이어는 바로 만든다(플레이어 읽기는 아무 스레드 규칙).
- `sendPairingData(player, consumer)` = `Internals#trackerPairing`(몹은 `EntityTracker#pairingPackets`, 플레이어는 `Region#playerPairing`) → API 패킷
  (`PacketServiceImpl#toApi`) → NMS 패킷(`PacketDelivery.fromFurnace`). 속성 갱신(`update_attributes`) 역변환을 `SchemaPacketReverse` 에 더했다.
- `addPairing`·`removePairing`·`sendChanges` = `trackerEdit` 의 ADD_PAIRING·REMOVE_PAIRING·SEND_CHANGES(서버 `EntityTracker#sendPairing`·`sendUnpairing`·
  `sendChanges`, 플레이어 대상은 `Region#sendPlayerChanges` — 관찰자에게 보낸 마지막 값과 다르면 움직임 패킷).
- `getPositionBase`·`getLastSentMovement`·`getLastSentXRot/YRot/YHeadRot` = `Internals#trackerSentState`(몹은 추적기가 마지막으로 보낸 값, 플레이어는 지금 값을
  바닐라처럼 1/256 바퀴로 깎은 각도·속도 0 — 서버가 플레이어 속도를 보내지 않는다).
- 이 단계에서 같이 연결: 접속한 플레이어의 `getEntityData()`(서버 플레이어가 틱마다 갈아 끼우는 0..20 칸 전체 사본, `ChunkInternalsImpl.WatchedPlayer`),
  플레이어 `onGround()`(손 `Player` shim — `Entity` 쪽 이식 줄은 kind=entity 라 플레이어를 거절). 플레이어 칸 **쓰기**는 아직 Bukkit API 로 안내하는 거절 —
  칸마다 서버 상태가 달라(건강·흡수·어깨·자세 등) 따로 잇는다.
