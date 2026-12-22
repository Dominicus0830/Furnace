# 상자 수레·상자 배·말의 필드, 숨어 있던 던지는 몸통 (2026-12-22)

## 엔티티 용기
`AbstractMinecartContainer`·`ChestBoat` 의 `itemStacks`·`lootTable`·`maxStack`·`transaction` 을 서버 값에 이었다(`NmsEntityItems`). 규칙은 블록 용기와 같다.

- 필드는 값만 다룬다. 칸을 읽어도 전리품 표를 풀지 않고, 표를 지워도 칸을 채우지 않는다. 푸는 일은 Paper 메서드 몸통이 한다.
- 읽은 스택은 칸에 묶인다. 그새 칸이 다른 값이 됐으면 묶임이 풀려 옛 스택을 고쳐도 서버에 쓰지 않는다.
- `transaction`(보는 사람)은 플러그인이 직접 넣은 사람과 지금 서버에서 그 창을 연 사람을 합친 것이다.
- 한 칸 최대 개수(`setMaxStackSize`)는 서버 용기에 새로 생긴 값이고 기본은 바닐라와 같은 99 다.
- 생성자는 `lootableData` 에 빈 새 객체를 넣는다. 껍데기에서 이 필드는 보기로 바뀌어 있으므로 생성자의 이 쓰기만 거울에 남긴다(`BodyCopies.CTOR_FRESH_VIEWS`).

## 말
- 먹기·입 동작 값(`eatAnim`·`mouthAnim`)은 바닐라 서버도 틱마다 계산한다. 서버 말에 같은 계산을 넣고 이었다.
- 뛰기 예약(`playerJumpPendingScale`)·뛰는 중(`isJumping`)은 바닐라 서버에서 아무도 쓰지 않는 값이라 플러그인이 쓴 값만 들고 있다.
- 해골 말의 덫 목표(`skeletonTrapGoal`)는 서버 목표를 `SkeletonTrapGoal` 형으로 보인다(`GoalClasses.MOB_OWN`).

## 숨어 있던 던지는 몸통 110개
생성기는 구체 클래스에 빠진 추상 메서드를 "아직 잇지 않음" 예외로 채운다. 진행률을 세는 도구는 껍데기 표식(`NmsShell.unsupported`)만 세서 이 110개를 되는 것으로 셌다.
이제 그 몸통에 `@NmsUnlinked` 를 붙이고, Paper 가 그 메서드를 구현한 클래스이면 떼어 Paper 몸통을 복사한다. 뗀 목록은
`META-INF/furnace/full-shells/replaced-stubs.txt` 에 적고 `NmsSymbols` 가 "없는 멤버" 표에서 뺀다. 그래서 110개는 지금 정말로 돈다.

## 남은 것
`Boat.leashData`(다른 끈 묶음과 함께), 스포너 수레의 `spawner`, 명령 블록 수레 생성자, `AbstractChestedHorse.babyDimensions`.

시험: `o3/VehicleHorseShellTest`(`ShimVehicleHorseProbe`).
