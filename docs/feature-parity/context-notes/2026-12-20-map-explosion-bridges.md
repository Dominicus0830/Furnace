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
- 피해 출처: 바닐라가 폭발에 만드는 꼴(explosion·player_explosion·bad_respawn_point)은 서버 폭발이 스스로 만든다. 다른 꼴(다른 종류·다른 직접 엔티티·명시 위치·
  Paper 직접 블록·블록 상태·이벤트용 때린 엔티티·휩쓸기·치명타·독·녹음 표시)은 `ExplosionDamage` 로 그대로 넘기고 서버 `Explosion.withDamageSource` 가
  모든 대상을 그 출처로 때린다(바닐라 `entity.hurt(this.damageSource, …)`, 대상 종류별 입구는 DamageCommand.hurt 와 같은 꼴, Paper 덧붙임은 DamageContext.Extras 로 피해 이벤트에).
  null 이면 바닐라처럼 `explosion(폭발)`.
- 패킷 판: 입자는 옵션까지(`ApiEffects.particleOf` — 엔티티 데이터와 같은 변환), 소리는 바닐라 Holder 코덱대로 레지스트리 참조(번호+1)·직접 정의(0 + 이름 + 고정 범위)를 싣는다.
  레지스트리에 없는 참조 소리는 바닐라처럼 실패(번호 없음).
- 취소: Paper 는 취소돼도 목록을 이벤트 블록 목록으로 바꾼 뒤 멈춘다 → 서버 `PluginGameEvents.explode` 가 취소 때도 목록을 바꾸고 Explosion 은 비우지 않게 고쳤다
  (서버 안에서 취소 뒤 목록을 읽는 곳은 없어 다른 동작은 같다).
- 시험 `ExplosionBridgeShimTest`(fullShellsTest — Explosion 은 ref 클래스라 일반 test 에서 못 만든다).

### Paper 와 다르던 것 — 고침(2026-12-20, 코디네이터 확정·도미니코 위임: Paper≠바닐라면 Paper)

- 블록 목록: Paper `finalizeExplosion` 처럼 섞은 뒤 **뒤에서부터 공기 아닌 칸만** 남긴 목록으로 toBlow 를 바꾼다(구독자 유무와 무관). 부수기·드롭 순서가 거꾸로가 되고
  불은 원래 블록이 있던 칸에만 붙는다. 이벤트 목록 되채우기는 Paper 처럼 중복을 빼지 않는다. 호환 Bukkit 목록은 서버 목록 그대로(뒤집기·거르기 없앰).
  11-13 노트(t040a)의 "바닐라 순서 유지"를 뒤집는다.
- 피해 종류: 직접 원인(폭발 엔티티 또는 원인 플레이어)과 간접 원인이 다 있으면 player_explosion(DamageSources.explosion(direct, causing)). 플레이어가 붙인 TNT 죽음 문구가 바뀐다.
- yield: Paper 생성자처럼 DESTROY_WITH_DECAY 면 1/반경, 아니면 1. 이벤트가 바꾼 yield 를 받아 드롭의 EXPLOSION_RADIUS 를 1/yield(yield < 1 일 때만)로 쓴다.
- 플레이어 밀림에도 (1 − explosion_knockback_resistance) 를 곱한다. 곱하는 순서도 Paper(세기 × 계산기 배수 × (1 − 저항)).

- 밀림 이벤트: Paper 처럼 생물(플레이어 포함) 폭발 밀림마다 새 API `EntityKnockbackEvent`(EXPLOSION)를 부른다. 원인 둘은 Paper 와 같게 — Bukkit 쪽은 폭발한 엔티티,
  Paper 쪽은 피해 출처의 원인(없으면 폭발한 엔티티). 구독자가 없어도 Paper 가 늘 거치는 (지금 속도 + 벡터) − 지금 속도 계산을 그대로 해 비트까지 같다.
  호환은 Bukkit·Paper 처리기 목록마다 짝 하나씩(`KnockbackMappings`). Paper 는 Bukkit 처리기를 다 부른 뒤 Paper 처리기를 부르지만, 이 다리는 두 목록을 우선순위 순으로
  섞어 부른다(값과 취소는 같은 Furnace 이벤트를 나눠 써서 결과는 같다). Paper 월드 설정 disableExplosionKnockback 은 Furnace 에 없다(기본값 거짓과 같다).
- 드래곤 부위: `EnderDragonPart` 를 ref 에서 손 조각으로 바꿔 `EnderDragon#getSubEntities` 가 서버 부위에 묶인 부위 객체 여덟(같은 배열)을 준다.
  `CraftEnderDragonPart#getHandle` 도 Paper 처럼 그 부위 객체다(전에는 본체 종류의 shim 을 새로 만들었다). 폭발 계산기의 getEntityDamageAmount 는 부위가 맞으면 그 객체로 불린다.

- 남은 폭발 던짐(엔티티·블록 갈래 뿌리): PrimedTnt#explode(usedPortal 필드), Creeper#explodeCreeper(spawnLingeringCloud), TntBlock#explode(PrimedTnt 생성자),
  Explosion#explode·finalizeExplosion 을 따로 부르는 길(moonrise ExplosionBlockCache — 서버 폭발은 늘 둘을 한 번에 하고 패킷을 보낸다), 블록 onExplosionHit 들.
