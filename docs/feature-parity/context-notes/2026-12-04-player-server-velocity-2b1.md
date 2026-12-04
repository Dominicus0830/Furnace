# 플레이어 서버 속도 2b-1 — 넉백 기준·보내기 시점·근접 즉시 보내기

- 기준 속도: `LivingEntity.knockback` 는 `deltaMovement` 를 (x/2 − nx, 땅이면 min(0.4, y/2 + 세기) 아니면 y, z/2 − nz) 로 바꾼다. 플레이어의 기준은 이제 서버 물리 그림자 속도(`PlayerMotion.applyKnockback`)이고, 땅 여부도 서버 move 가 정한 값이다. 옛 근사(마지막 이동 패킷 이동량 `moveDx`)와 `knockbackPending` 은 없앴다.
- 보내기: 바닐라는 `hurtMarked` 면 그 시점의 현재 속도를 한 번 보낸다(넉백이 없어도, 예: 낙하 피해). Furnace 는 `sendPendingKnockback` 을 region 틱 **맨 앞(몹 틱 앞)** 에서 모든 플레이어에게 부른다 — 지난 틱 몹 공격 넉백은 서버 travel 한 번을 거친 값으로 나간다. 전에는 쌓인 넉백이 있을 때만 보냈다.
- 스레드: 쓰기는 플레이어 region 스레드만. 다른 region 에서 오면 `runOnOwnerOrNow`(주인 있으면 `runOnOwner` 큐 — 순서 보존, 주인 region 이 없으면 바로)로 넘긴다.
- 근접: `Player.attack` 의 "맞기 전 속도 저장 → hurt·넉백 → hurtMarked 면 바로 보내고 표시 내리고 맞기 전 속도로 되돌림"(`saveVelocityForMelee` / `sendNowAndRevert`)을 맞는 쪽 주인 스레드 작업 순서로 처리해 쪼개지지 않게. 때린 쪽 속도 ×(0.6, 1, 0.6)는 클라이언트가 한다(서버는 공격자 속도를 아직 안 곱함 — 2b-2).
- 아직 안 한 것(2b-2): 일반 밀기(`addDeltaMovement`·`push`: 낚싯대·워든·라바저·화살 밀치기·골렘·호글린·개구리 혀·드래곤), 폭발·돌풍 충전 속도 더하기, 철퇴·급류, 엔티티끼리 밀어내기, 공격자 ×0.6. `PlayerVelocityEvent`·`getVelocity`/`setVelocity` 는 3단계. 넉백 봇 시험(바닐라 실서버 대조)은 러너에서.
- 바뀐 동작 요약: 걷다가 맞을 때 걷기 속도가 기준에 들어가지 않는다(바닐라처럼 서버가 걷기 입력을 모름). 점프 직후 맞으면 기준 y 는 점프 힘. 낙하 피해·불 피해 같은 `hurtMarked` 에도 속도 패킷이 한 번 나간다(바닐라와 같음).
- 경합 수정(검토 지적): 다른 region 스레드가 때리면 넉백·되돌림이 주인 큐로 가는데 `markHurt` 만 즉시 표시를 세우면, 큐가 비기 전에 틱 머리가 와서 넉백 전 속도를 보내고 표시를 내려 버린다. `markHurt` 도 같은 큐(`runOnOwnerOrNow`)로 넣어 표시→넉백→보내기·되돌림 순서를 지킨다. 같은 region 이면 즉시 실행이라 그대로. 다른 region 의 속도 패킷은 큐가 비는 틱의 다음 틱 머리에서 나간다(바닐라도 틱 머리 보내기).
