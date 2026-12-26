# 1.20.1 을 견주다 찾은, 1.21.1 에도 있는 버그 일곱 가지

1.20.1 바이트코드(ServerEntity·ServerGamePacketListenerImpl·걸린 엔티티)와 견주다 찾았다. 1.20.1 가지에는 고쳤고 1.21.1·1.21.3·1.21.4 에는 아직 그대로다.
옮길 때는 그 판의 바이트코드로 한 번 더 확인할 것(아래 "옮길 때" 칸).

| # | 버그 | 1.20.1 에서 고친 곳 | 시험 | 옮길 때 |
|---|---|---|---|---|
| 1 | 화살이 위치만 또는 회전만 바뀌면 그것만 보냈다. 바닐라는 화살이면 늘 둘을 함께 보낸다 | `EntityTracker.sendChanges` | `EntityTrackerPacketsTest#arrowsAlwaysSendPositionAndRotationTogether` | 조건이 `AbstractArrow` 인지 확인 |
| 2 | 바뀐 속성을 엔티티 자료보다 먼저 보냈다. 바닐라는 자료가 먼저다 | `EntityTracker.sendDirtyEntityData` | `#entityDataGoesBeforeAttributes` | 그대로 |
| 3 | 겉날개로 나는 생물의 속도를 보내지 않았다. 플레이어는 더 나아가, 튕겼을 때(`hasImpulse`)와 맞았을 때(`hurtMarked`)의 속도도 보는 사람에게 가지 않았다(본인에게만) | `EntityTracker.sendChanges`, 플레이어는 `PlayerMotion.takeTrackedVelocity`·`Player.sendTrackedVelocity`·`sendPendingKnockback` | `#aGlidingLivingEntitySendsItsVelocity`, `PlayerKnockbackShadowTest#viewersGetTheVelocityOfPushedAndGlidingPlayers` | `Player.trackDeltas` 가 거짓인지, `knockback` 이 `hasImpulse` 를 세우는지 확인 |
| 4 | 그림·액자·목줄 매듭의 스폰 패킷이 가운데 좌표를 실었다. 바닐라는 붙은 블록 자리다(짝수 크기 그림이 한 칸 밀릴 수 있다). 그림은 이동 델타도 블록 자리로 잰다 | `Entity.spawnX/trackingX`, `HangingEntity`, `LeashFenceKnotEntity`, `Painting` | `#hangingEntitiesSpawnAtTheirBlock` | `trackingPosition` 을 덮는 클래스가 그림뿐인지 확인 |
| 5 | 땅에서 나오는 중인 워든의 스폰 자료 값이 0 이었다. 바닐라는 1 | `Warden.spawnData` | `#anEmergingWardenSaysSoInItsSpawnPacket` | 그대로 |
| 6 | 창조 모드 Ctrl+가운데 클릭으로 블록 안 내용까지 복사하는 처리가 없었다 | `ConnectionHandler` 의 창조 칸 처리(커밋 1d63456d1) | `ConnectionInputTest` | 1.21.4 부터는 서버가 가운데 클릭을 처리해 다르다 |
| 7 | 서명이 틀려 끊긴 연결의 줄에 남은 채팅이 방송됐다. 바닐라는 `onDisconnect` 에서 채팅 사슬을 닫고, Paper 는 끊기가 끝날 때까지 다음 채팅을 풀지 않는다 | `ChatChain.close`, `Player.kickForced`·`markDisconnected`, `handleMessageDecodeFailure` 가 돌려주는 future | `ChatChainTest#closingDropsTheStepsThatHaveNotRunYet`, `SignedChatFlowTest` | 그대로 |

1~5·7 은 이 파일을 더한 커밋에서 고쳤다.

남긴 차이: 엔티티 자료가 바뀐 틱에는 바닐라가 플레이어의 갱신 주기(2틱)를 기다리지 않고 속도를 본다. Furnace 는 플레이어 자료를 다른 길로 보내
이 경우 속도가 한 틱 늦을 수 있다.
