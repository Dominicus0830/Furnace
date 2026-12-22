# 몹 안쪽 목표와 작은 값들 (2026-12-22, 엔티티·레벨 열째 묶음)

바닐라 몹 여럿은 목표(AI 행동)를 자기 클래스 안쪽에 두고 그 객체를 필드로 든다(`Bee.goToHiveGoal`, `Panda.lookAtPlayerGoal` …). 그 필드가 비어 있어
벌·판다·오실롯·고양이·팬텀·마녀 등의 메서드가 막혀 있었다.

## 목표 필드

- 서버 목표의 안쪽 클래스 → 바닐라 이름 표는 `GoalClasses.MOB_OWN`. 필드 접근자는 `NmsMobGoalFields`.
- **공개가 아닌 형:** `Bee$BeePollinateGoal`·`Phantom$AttackPhase` 처럼 플러그인이 이름으로 못 쓰는 형의 필드는 접근자가 `Object` 를 주고받는다. 색인의
  11번째 칸이 `object-value` 이고, 몸통 복사는 읽은 뒤 원래 형으로 바꾸는 명령을 붙인다.
- **바깥 몹(`this$0`):** 호환 쪽 컴파일은 안 쓰는 바깥 참조를 빼 버린다. 생성기(`BodyCopies.addGoalOuters`)가 필드를 되살리고 보기 생성자가 받은 몹을
  넣는다. 그래서 서버 목표의 보기도, 플러그인이 만든 목표도 자기 몹을 안다.
- 보기에서 서버와 이어지지 않은 값(벌의 `lastPath`·`hoverPos`)을 쓰는 메서드는 보기로 부르면 이름을 밝혀 던진다. 플러그인이 만든 목표에서는 그대로 돈다.
- 자리 목록(`blacklistedTargets`)의 보기는 고칠 수 없는 사본이다.

## 서버에 새로 둔 값

| 값 | 서버 |
|---|---|
| 고양이 눕기·쉬기 정도, 늑대 머리 기울기 | `Cat`·`Wolf` 가 바닐라 식대로 틱마다 센다 |
| 먹기 시작한 때·전체 틱 | `LivingEntity`·`Player` 가 쓰기 시작할 때 적고 멈추면 -1·0. **기록만 한다** — 서버가 느릴 때 Paper 처럼 먹기를 일찍 끝내지는 않는다 |

고양이를 옮기다 빠진 동작을 찾았다: 누워 있거나 주인 곁에서 쉬는 고양이는 5틱마다 골골 소리를 내야 한다(난수 두 번). 서버에 넣었다.

## 그 밖에 이은 것

- `FoodData` 의 필드 여덟 개는 서버 허기 객체의 값이다(`NmsFoodFields`). 바닐라 필드에 바로 넣는 것과 같아 자르지 않는다. `eat`·`tick`·NBT 몸통이 산다.
- `Entity#moonrise$getTrackedEntity`(1.21 Paper 에서 추적기를 얻는 길)와 칸 좌표 읽기. 쓰기는 서버 몫이라 막아 둔다.
- `Entity$1`(회전·대칭·순간이동 원인 표): 손 조각의 열거형 `switch` 가 같은 이름의 클래스를 만들어 Paper 표를 가리고 있었다.
- 정적 목록을 `Lists.newArrayList(F)`·`new ArrayList(F)` 로 베끼기만 하는 것은 읽기로 본다(`LongJumpToRandomPos.ALLOWED_ANGLES`).
- `CraftEventFactory.callEntityFertilizeEggEvent`, `CraftPlayer#getScaledHealth`, `AbstractArrow.lastState`.

## 남긴 것

- `VillagerTrades.TRADES`: 표를 채울 수는 있지만 플러그인이 고친 값이 서버 거래에 닿지 않아 조용히 틀린다. 서버 거래표와 잇는 설계가 먼저다.
- 말의 새끼 크기(`babyDimensions`)·표시 엔티티의 그리기 상태: 얇은 껍데기에 형이 없다.
- 청크 상태(`moonrise$getChunkStatus`)·이동 시작 자리(`moveStartX`)는 서버에 같은 값이 없다.

시험: `MobOwnGoalsShellTest`(`ShimMobOwnGoalsProbe`), `CatDolphinFoxGoalsTest`.
