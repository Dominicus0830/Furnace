# 플레이어 서버 속도 B 둘째 묶음 — 칸 순회를 그림자 자리로, 영 이동 근사 삭제

- 바닐라 한 틱: 이동 패킷이 있으면 `handleMovePlayer` 의 `player.move`(클라이언트 자리)에서 `checkInsideBlocks` 한 번, 그 뒤 `doTick` 의 서버 travel `move`(그림자 자리)에서 한 번 더. 두 번 다 **모든 블록**의 `entityInside` 를 부르고(피해는 무적 시간이 걸러 줌), 끝에서 불 면역·꺼짐 처리(`Entity.move` 끝)도 둘 다.
- 전에는 `Region` 이 서버 쪽 move 를 "실제 자리에서 불·가마솥·가루눈만" 하는 근사(`checkInsideBlocksPlayer(…, travelOnly)`)로 틱 머리에서 돌렸다. 이를 지우고: ① 클라이언트 순회(이동 패킷이 있을 때, 실제 자리) ② `motion.tick` 뒤의 서버 순회(그림자 끝 자리, 모든 블록)로 바꿨다. 그림자가 안 돈 틱(겉날개·관전자의 안 올라온 청크)은 실제 자리로 대신한다.
- 꿀 미끄럼 효과(소리·입자 난수·진행 과제)는 그림자 move 가 정한 첫 칸(`PlayerMotion.honeySlidePos`)에서 한다 — 속도는 move 안에서 이미 -0.05 로 묶였기 때문(바닐라도 `doSlideMovement` 뒤 `maybeDoSlideEffects`).
- 순서: 서버 순회는 mob 틱·`tickVitals` 뒤(`motion.tick` 자리)에서 돈다. 바닐라는 `doTick` 안이다. 불 틱·불 피해가 틱 머리 대신 이 자리에서 일어난다.
- 시험 기대값 변경(바닐라 의미): ① `RegionPlayerFireTest` — 서버 순회가 발행 위치가 적용된 뒤에 돌아 첫 틱부터 불 틱이 오른다(+1 씩 어긋남). ② `RegionPlayerHoneySlideTest` — 한 틱에 클라이언트 move 와 서버 move 두 번 미끄러질 수 있다(한 move 에 한 번은 그대로).
- 아직 안 한 것: `stepOn`(두 move 모두)·물 닿음 낙하 거리 초기화·`checkMovementStatistics` 의 서버 travel 이동량.
