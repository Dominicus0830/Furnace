# Paper 이벤트 발사 다리 3부 (2026-12-18)

## WitchConsumePotionEvent·TurtleStartDiggingEvent·TurtleLayEggEvent
- Paper `Witch.aiStep`: 마시기가 끝나면 주손을 비운 뒤, 아이템이 물약이면 `WitchConsumePotionEvent(마녀, 물약 사본)`. 취소가 아니면 이벤트가 든 물약(`getPotion`)의 POTION_CONTENTS 효과를 ATTACK 원인으로 받는다. potion 을 null 로 두면 취소와 같다(isCancelled = cancelled || potion==null). 서버는 같은 자리(`Witch.aiStep`), 구독자가 없으면 원래 물약 그대로.
- Paper `Turtle$TurtleLayEggGoal.tick`: 도착했고 카운터가 1 미만일 때 `setLayingEgg(TurtleStartDiggingEvent.callEvent())` — 위치는 목표 모래 블록(`blockPos`)이고 취소하면 파는 상태가 안 켜져 도착해 있는 동안 매 틱 다시 묻는다. 200틱 뒤에는 **거북 난수로 알 개수(1~4)를 먼저 정하고** `TurtleLayEggEvent(거북, blockPos.above, 개수)` → 취소면 알도 소리도 없이 알 품기만 끝난다(setHasEgg false·setLayingEgg false·inLoveTime 600). 취소가 아니면 이벤트의 개수로 EntityChangeBlock 을 묻고 소리·setBlock·gameEvent.
- 이벤트의 `setEggCount(<1)` 은 취소, 4 초과는 4(Paper 와 같게 Furnace 이벤트도 똑같이 했다).

## PlayerTeleportEndGatewayEvent
- Paper `ServerPlayer.changeDimension` 같은 차원 쪽: 엔드 관문 포털이면 `PlayerTeleportEndGatewayEvent(플레이어, 지금 위치, 도착 위치(전이 좌표·회전), 관문 블록 엔티티)` → 취소거나 getTo()==null 이면 null 을 돌려주고 끝, 아니면 `connection.teleport(getTo())`(= internalTeleport, PlayerTeleportEvent 를 또 부르지 않는다). 이어 resetPosition·도착 포털 티켓. 이벤트는 PlayerTeleportEvent 의 처리기 목록을 같이 쓴다(원인 END_GATEWAY).
- 서버: `Region.sendWithinLevel` 의 도착 콜백(플레이어 region 스레드)에서 같은 자리. 취소하면 포털 티켓도 안 놓는다(Paper 는 취소 시 티켓 전에 반환).
