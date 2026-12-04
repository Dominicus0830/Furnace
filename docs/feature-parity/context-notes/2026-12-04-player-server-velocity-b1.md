# 플레이어 서버 속도 B 첫 묶음 — 그림자 move 의 블록 안 속도 효과

- 바닐라 `Entity.move` 는 collide 뒤 `checkInsideBlocks` 를 돈다. 서버 travel 의 move(그림자 자리)에서도 돌므로 거미줄·가루눈·달콤한 열매 덤불의 `makeStuckInBlock`(다음 move 앞 `stuckSpeedMultiplier`, 곱한 뒤 속도 0), 거품 기둥의 세로 속도, 꿀 `doSlideMovement` 가 서버 속도를 고친다. `PlayerMotion.insideBlocksShadow` 가 move 끝에서 이를 한다.
- 순서 함정: `Travel` 은 **move 뒤에** 중력(−0.08)과 항력(×0.98F)을 건다. 끼임 틱에는 move 앞에서 속도가 0 이 되므로 그 틱 끝 vy 는 (0−0.08)×0.98F.
- 숫자·식은 블록 쪽 정적 상수/도우미(`WebBlock.STUCK_*`, `SweetBerryBushBlock.STUCK_*`, `PowderSnowBlock.STUCK_*`, `BubbleColumnBlock.aboveVy/insideVy/aboveParticleDraws`, `HoneyBlock.slideScale`)로 꺼내 몹과 플레이어가 같은 곳을 쓴다.
- 가루눈 끼임은 발 칸(getInBlockState)이 가루눈일 때만(플레이어는 생물).
- 이번 묶음에서 하지 않은 것(둘째 묶음): 그림자 순회에서 피해(열매 덤불·모닥불)·꿀 소리/입자 난수·진행 과제·통계·불 틱·stepOn·물 닿음 낙하 거리 초기화, 그리고 기존 영 이동 근사(`checkInsideBlocksPlayer(p,0,0,true)`·`PlayerFire.afterMove`) 삭제. 클라이언트 move 순회가 이미 하는 것을 두 번 세지 않게 한꺼번에 옮겨야 해서 따로 한다.
- 이 값은 아직 아무 곳도 읽지 않는다(넉백 기준·이동 검증은 2b).
- 칸 범위는 그림자 몸 상자(`box()`, 죽거나 잠든 플레이어는 폭 0.2F) ±1e-7 — 경계에 닿기만 하면 제외.
- 낙하 거리 초기화(`makeStuckInBlock`·꿀·거품 기둥의 `resetFallDistance`)는 그림자 순회에서 하지 않는다: 실제 낙하 거리는 클라이언트 move 순회(`PlayerProbe.stuckInBlock` 등)가 이미 0 으로 만든다. 둘째 묶음에서 순회를 합칠 때 정리한다. 거품 기둥 난수(`aboveParticleDraws`)는 그림자 순회에서도 바닐라처럼 뽑지만, 두 번 순회 난수 개수 시험은 둘째 묶음.
