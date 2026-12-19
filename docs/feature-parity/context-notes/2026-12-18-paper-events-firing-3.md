# Paper 이벤트 발사 다리 3부 (2026-12-18)

## WitchConsumePotionEvent·TurtleStartDiggingEvent·TurtleLayEggEvent
- Paper `Witch.aiStep`: 마시기가 끝나면 주손을 비운 뒤, 아이템이 물약이면 `WitchConsumePotionEvent(마녀, 물약 사본)`. 취소가 아니면 이벤트가 든 물약(`getPotion`)의 POTION_CONTENTS 효과를 ATTACK 원인으로 받는다. potion 을 null 로 두면 취소와 같다(isCancelled = cancelled || potion==null). 서버는 같은 자리(`Witch.aiStep`), 구독자가 없으면 원래 물약 그대로.
- Paper `Turtle$TurtleLayEggGoal.tick`: 도착했고 카운터가 1 미만일 때 `setLayingEgg(TurtleStartDiggingEvent.callEvent())` — 위치는 목표 모래 블록(`blockPos`)이고 취소하면 파는 상태가 안 켜져 도착해 있는 동안 매 틱 다시 묻는다. 200틱 뒤에는 **거북 난수로 알 개수(1~4)를 먼저 정하고** `TurtleLayEggEvent(거북, blockPos.above, 개수)` → 취소면 알도 소리도 없이 알 품기만 끝난다(setHasEgg false·setLayingEgg false·inLoveTime 600). 취소가 아니면 이벤트의 개수로 EntityChangeBlock 을 묻고 소리·setBlock·gameEvent.
- 이벤트의 `setEggCount(<1)` 은 취소, 4 초과는 4(Paper 와 같게 Furnace 이벤트도 똑같이 했다).

## PlayerTeleportEndGatewayEvent
- Paper `ServerPlayer.changeDimension` 같은 차원 쪽: 엔드 관문 포털이면 `PlayerTeleportEndGatewayEvent(플레이어, 지금 위치, 도착 위치(전이 좌표·회전), 관문 블록 엔티티)` → 취소거나 getTo()==null 이면 null 을 돌려주고 끝, 아니면 `connection.teleport(getTo())`(= internalTeleport, PlayerTeleportEvent 를 또 부르지 않는다). 이어 resetPosition·도착 포털 티켓. 이벤트는 PlayerTeleportEvent 의 처리기 목록을 같이 쓴다(원인 END_GATEWAY).
- 서버: `Region.sendWithinLevel` 의 도착 콜백(플레이어 region 스레드)에서 같은 자리. 취소하면 포털 티켓도 안 놓는다(Paper 는 취소 시 티켓 전에 반환).

## PlayerPostRespawnEvent
- Paper `PlayerList.respawn`: 위치를 넘기지 않은 길(죽은 뒤 리스폰, 엔드 크레딧 뒤 keepAll)이면 맨 끝(PlayerChangedWorldEvent 다음)에 `PlayerPostRespawnEvent(플레이어, 리스폰 위치, isBedSpawn)`. javap 로 보면 `isBedSpawn` 지역변수는 0 으로 두고 한 번도 안 바뀐다 — Paper 1.21.1 은 항상 false 를 넘긴다(Furnace 도 같다). 위치는 PlayerRespawnEvent 가 바꾼 값이 반영된 전이 위치.
- 서버: `ConnectionHandler.finishRespawn`(다른 차원이면 region 편입 뒤 PlayerChangedWorldEvent 다음, 같은 차원이면 소유 스레드로 넘겨) 와 `finishWinRespawn` 끝에서. 실제 접속으로 리스폰을 도는 시험 틀은 아직 없어 이 훅은 EventBridgeTest(다리)와 컴파일로만 확인했다(봇 시험 대기).

## GenericGameEvent
- Paper `GameEventDispatcher.post`: 맨 앞에서 `GenericGameEvent(게임 이벤트, 위치=BlockPos.containing(pos), 일으킨 엔티티 또는 null, 반경=notificationRadius, async=!주 스레드)` → 취소면 return, 아니면 `getRadius()` 로 훑을 청크 구역을 정한다. Furnace `GameEventDispatcher.post` 같은 자리. 반경은 구역 훑기에만 쓰이고 리스너별 거리 검사는 이벤트 종류의 알림 반경 그대로다(Paper 도 같다).
- 매우 잦은 호출이라 구독자가 없으면(`listensGenericGameEvent`) 객체를 만들지 않는다. 호환 쪽 Bukkit 이벤트의 async 는 항상 false.
