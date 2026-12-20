# 지도 표식 쓰기 다리·폭발 결과 다리 (2026-12-20)

레벨 shim 갈래 4부(PR 1236 메모 `2026-12-20-level-shim-roots-part4.md`)가 "서버 다리가 없어 정직하게 채울 수 없다"고 남긴 뿌리 둘을 위한 다리.
측정(ShimMethodCount "all", 모든 막힘 패치): 기준 b8e92fccc 던짐 5,608 → 지도 다리 뒤 5,558 → 폭발 다리 뒤 5,538(−70, 살아난 메서드 +91).

## 1. 지도 표식 쓰기 다리

- API `ChunkInternals.mapEdit(mapId, MapEdit)`·`mapTrackedCount`·`mapBanners`. `MapEdit` 은 바닐라 MapItemSavedData 의 쓰기 하나하나
  (PutRaw·RemoveRaw·ClearRaw = 공개 맵 `decorations` 직접 쓰기 / Add·Remove·DecorationsDirty / ToggleBanner·CheckBanners / RemovedFromFrame / TickCarriedBy / Adopt).
  서버 `MapData` 는 이미 바닐라 규칙을 다 갖고 있어 공개 메서드만 열었다(`putDecorationRaw` 등은 바닐라 맵 직접 쓰기처럼 세는 표식 수를 바꾸지 않는다).
- 호환 `MapItemSavedData.decorations` 는 서버 지도의 산 보기(`NmsMapDecorationsView`). 월드 밖(번호 없는) 지도는 제 맵을 쓰고, 번호를 받을 때(`furnaceAttach`)
  표식·깃발·개수를 `Adopt` 로 서버에 넘긴다. `locked()` 사본도 같은 길.
- `ItemStack.entityRepresentation`(Paper 이름 필드)과 `isFramed`·`getFrame`·`getEntityRepresentation`·`setEntityRepresentation` 은 손으로(Paper 몸통 규칙).
- 시험 `NmsMapMarkersTest`(일반 test).

남은 것(채우지 않음): `HoldingPlayer`·`carriedBy`·`getHoldingPlayer`·`getUpdatePacket`(지도 보내기는 서버 MapSender 가 한다), 저장·읽기·factory,
`addClientSideDecorations`. 월드 밖 지도에 레벨이 필요한 쓰기(toggleBanner 등)는 IllegalStateException.
호환 `ItemFrame.getItem` 이 꺼낸 아이템에 entityRepresentation 을 넣지 않아 액자에서 꺼낸 아이템은 isFramed 가 거짓이다(엔티티 갈래).
표식 순서는 넣은 순서(바닐라 HashMap 순서와 다를 수 있다 — 보내는 패킷은 서버가 만든다).

## 2. 폭발 결과 다리

- API `ChunkInternals.explosionBlockInteraction(world, 원인 종류)`(서버 게임 규칙 → BlockInteraction 이름, `ChunkLevel.destroyType` 몸통을 정적으로 뺐다)와
  `explodeNow(world, ExplosionRequest) → ExplosionResult(취소, 터진 칸, 맞은 플레이어·밀림)`.
- 호환 `NmsExplosions.explode`: Paper Level#explode 몸통 순서 그대로 — 블록 처리 방식을 정하고 Paper 생성자로 폭발 객체를 만든 뒤 설정기를 부르고,
  서버 폭발 결과를 `getToBlow`·`getHitPlayers`·`wasCanceled` 에 채운다. `excludeSourceFromDamage` 는 설정기 뒤 값을 넘긴다.
  손 메서드 둘: Level 의 입자 인자판(14인자, 패킷 없음·목록 그대로)과 ServerLevel 판(13인자, 64칸 패킷·KEEP 이면 목록 비우기). 나머지 7판은 Paper 몸통 복사가 이리로 이어진다.
- 서버 `Explosion`: `levelExplodeOnly()`(패킷·KEEP 비우기 끄기), `withCausingExact`(null 도 값인 피해 원인), `hitPlayers()`.
  저항 "없음"을 −1 대신 NaN 으로 바꿨다(플러그인 계산기가 음수 저항을 돌려줄 수 있어 바닐라처럼 값이 있으면 늘 뺀다).
- 플러그인 계산기: `ExplosionDamageCalculator` 하위 클래스가 덮은 메서드만(반사로 선언 클래스 확인, 클래스마다 한 번) 서버가 그 스레드에서 되부른다.
  계산기를 넘기면 바닐라처럼 원인 엔티티 기준 저항을 쓰지 않고 플레이어도 shouldDamageEntity 로 판정한다(서버 `Calculator.full()` 길).
  드래곤 부위가 맞았는데 getEntityDamageAmount 를 덮었으면 부위 NMS 객체가 아직 없어 UnsupportedNmsCall.
- 피해 출처: 바닐라가 폭발에 만드는 꼴만 받는다 — explosion·player_explosion(직접 원인 = 폭발 엔티티, 종류는 바닐라 규칙과 맞아야 함), bad_respawn_point(엔티티 없음).
  Paper 블록·이벤트 가해자 표시가 있거나 다른 종류면 아무것도 하기 전에 UnsupportedNmsCall. null 이면 바닐라처럼 `explosion(폭발)`(이번에 손으로 채움 — 원래 던졌다).
- 패킷 판에서 옵션 있는 입자·레지스트리에 없는 소리는 서버 폭발 패킷이 못 실어 UnsupportedNmsCall(폭발 전에).
- 취소: Paper 는 취소돼도 목록을 이벤트 블록 목록으로 바꾼 뒤 멈춘다 → 서버 `PluginGameEvents.explode` 가 취소 때도 목록을 바꾸고 Explosion 은 비우지 않게 고쳤다
  (서버 안에서 취소 뒤 목록을 읽는 곳은 없어 다른 동작은 같다).
- 시험 `ExplosionBridgeShimTest`(fullShellsTest — Explosion 은 ref 클래스라 일반 test 에서 못 만든다).

### 찾은 기존 차이(이 다리 밖, 기록만)

- Paper 는 폭발 이벤트에 넘기는 블록 목록을 **공기 아닌 칸만, 뒤에서부터** 만들고 구독자가 없어도 그 목록으로 toBlow 를 바꾼다(`finalizeExplosion` 바이트코드).
  그래서 Paper 에서는 부수기·드롭 순서가 거꾸로이고, 불은 원래 블록이 있던 칸에만 붙는다. 서버는 바닐라처럼 섞은 목록 그대로다(공기 칸 포함).
- 서버 폭발 피해 종류는 늘 explosion 이다(바닐라·Paper 는 직접·간접 원인이 다 있으면 player_explosion — 죽음 문구가 다르다).
- Paper 이벤트가 고친 yield(드롭 확률)는 서버 폭발에 전해지지 않는다(DESTROY_WITH_DECAY 만 1/반지름).
- 서버 Explosion 의 플레이어 밀림에 explosion_knockback_resistance 속성이 곱해지지 않는다(바닐라는 플레이어도 LivingEntity 라 곱한다).
- 남은 폭발 던짐(엔티티·블록 갈래 뿌리): PrimedTnt#explode(usedPortal 필드), Creeper#explodeCreeper(spawnLingeringCloud), TntBlock#explode(PrimedTnt 생성자),
  Explosion#explode·finalizeExplosion 을 따로 부르는 길(moonrise ExplosionBlockCache — 서버 폭발은 늘 둘을 한 번에 하고 패킷을 보낸다), 블록 onExplosionHit 들.
