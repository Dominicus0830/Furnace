# 2026-12-22 엔티티 종류별 필드 함정

- **"화면 전용"은 이름으로 고르면 안 된다.** `Chicken.flap`, `Wolf.interestedAngle`, `AbstractHorse.mouthAnim` 은 화면용처럼 보여도 서버 `aiStep`·`tick` 이 바꾼다. Paper 바이트코드에서 그 필드에 PUTFIELD 하는 메서드를 모두 뽑아 `isClientSide` 갈래인지 봐야 한다. 워든도 roar·sniff·emerge·digging 은 서버에서 시작되고 attack·sonicBoom 만 화면 쪽이다.
- **던지지 않는 몸통도 값이 샐 수 있다.** `Mob.setItemSlot` 은 이미 "됨"이었지만 월드 밖 몹에게 부르면 목록에만 남고 월드에 넣을 때 사라졌다. 막힌 수만 보면 안 보인다. 월드 밖 → 넣기 → 다시 읽기를 시험에 넣는다.
- `EntityEdit.SetNamedField` 는 받을 수 있는 값의 형을 스스로 검사한다. `=> server` 에 새 형을 더하면 이 검사에도 더한다(probe 에서만 드러난다).
- `=> server` 의 열쇠는 서버 필드 이름과 같아야 한다. 서버 이름이 다르면(`turtleTargetGoal`) 서버 쪽 이름을 바닐라에 맞춘다.
- 서버 목표가 쥔 필드를 비추려면 그 서버 목표 클래스가 `GoalClasses.PORTED` 에 있어야 한다. 몹 안쪽 목표(`Bee$BeePollinateGoal` …)는 부모 이름으로 올라가 필드 형과 맞지 않아 줄을 넣지 않았다.
- 갑옷 거치대의 `updateInvisibilityStatus` 는 효과 입자도 맞추지 않는다. 발광(`updateGlowingStatus`)은 따로 돈다.
