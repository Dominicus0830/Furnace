# 플레이어 서버 속도 C — 겉날개를 서버 물리 그림자의 같은 travel 에 합치기

- 전: `ElytraFlight.travel` 이 겉날개 분기를 자체 구현(`collideBoundingBox` 로 충돌만, "걸어 오르기·블록 속도 계수는 아직 없다")했고, `PlayerMotion.tick` 은 `Player.flyV*` 를 속도로 복사만 했다.
- 후: `PlayerMotion.elytraBody` 가 활강 공식(`ElytraFlight.glide`) 뒤 **같은 `moveSelf`** 로 움직인다 — 걸어 오르기·블록 속도 계수·충돌 상태·끼임·칸 안 효과(그림자 끝 자리)·`updateEntityAfterFallOn` 까지 일반 travel 과 같은 move. 운동에너지 피해(fly_into_wall)·땅 닿으면 해제도 여기서. 속도는 계속 `Player.flyV*` 와 이어져 로켓·이동 검증·`serverMovement` 가 그대로 읽는다.
- 호출 순서: `ElytraFlight.tick`(updateFallFlying·물 분기·창조 비행 해제·fallFlyTicks)은 그대로 먼저, 겉날개 travel 은 그 틱의 `PlayerMotion.tick`(mob 틱 뒤)에서. 땅에 닿아 풀리면 motion 이 `fallFlyTicks` 를 0 으로.
- 바닐라와 달라지는 점(옛 구현 대비 개선): 겉날개 중 벽 옆 계단 오르기·슬라임 바운스·꿀/영혼 모래 속도 계수가 적용된다. 창조 비행 중 겉날개는 일반 travel 의 비행 분기(바닐라 Player.travel)로.
- 물 분기는 그대로 이동 패킷 변위로 이어 간다(서버가 물 이동을 굴리지 않음).
- 창조 비행 중 겉날개(검토 지적): 바닐라 `Player.travel` 은 `super.travel`(겉날개 활강 한 번 포함)을 돈 뒤 y 속도를 travel 앞 값 × 0.6 으로 되돌리고 플래그 7 을 끈다. `PlayerMotion.elytraBody` 가 travel 에 이어서 그대로 한다(`ElytraFlight.tick` 은 더 이상 먼저 끄지 않는다).
- aiStep 의 0.003 미만 축 0 처리를 겉날개 속도 읽기에 반영했다.
