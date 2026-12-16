# 묶인 몹 제어·길찾기·행동 보기 설계 (2026-12-16)

몹 목표 필드 131줄(PR 920) 뒤 증명기 `wide`(PR 903)가 증명했지만 명세에 못 넣은 줄 433개 중 몹 AI 쪽 세 묶음을 잇는다.
순서는 **묶인 제어 껍데기 → 길찾기 몸통 복사와 거울 충돌 → 행동 짝짓기**. 1·2는 이 PR, 3은 다음 PR.

| 묶음 | 증명 줄 | 막혀 있던 까닭 | 이 문서의 답 |
|---|---|---|---|
| 제어(이동·시선·점프·몸 회전) | 21 | 몹이 돌려주는 제어 껍데기가 서버 제어에 묶이지 않음(`Mob#getMoveControl` 던짐) | 1장 제어 보기 + 3장 `=> bound` |
| 길찾기 | 13 | 거울 필드를 리다이렉트로 바꾸면 Paper 생성자 몸통의 `PUTFIELD` 가 거절돼 복사 몸통이 죽음 | 2장 선언 클래스 생성자 직접 쓰기 |
| 행동·감지기·뇌 | 59 | 껍데기 행동 ↔ 서버 행동 짝이 없음(플러그인 행동 → 서버 쪽만 있음) | 4장(다음 PR) |

원칙: 결과는 Paper 와 같다. 모양만 있는 빈 껍데기·임시 처리 없음. 특정 플러그인 겨냥 없음.

## 0. 공통 틀 — "묶였으면 서버, 아니면 자기 필드" (`=> bound`)

플러그인이 바닐라 필드를 만지는 길은 둘이다. (가) 몹이 돌려준 객체(서버 객체의 보기)의 필드, (나) 플러그인이 `new` 로 만든 객체의 필드.
기존 대상 낱말(`=> server`·`goal`)은 (가)만 있는 객체라 거울을 늘 빈 칸으로 두었다. 제어·길찾기는 (나)도 흔하다(`new GroundPathNavigation(mob, level)`,
`new MoveControl(mob)` 을 돌려주는 하위 클래스). 그래서 새 대상 낱말 `bound` 는 **껍데기의 진짜 필드를 저장소로 쓰고, 묶인 보기일 때만 서버로 보낸다.**

```
ref net.minecraft.world.entity.ai.control.MoveControl
  wantedX:D => bound port write
```

- 생성 접근자: `NmsBoundFields.named(self, 선언클래스, "wantedX", "MoveControl#wantedX")`. `self instanceof NmsBoundView && furnaceBound()` 이면
  보기의 `furnaceBoundField(key)`(서버 같은 이름 필드), 아니면 선언 클래스의 진짜 필드(`privateLookupIn` 게터·세터 캐시). 쓰기도 같다. final 필드 쓰기는 거절.
- `ref` 줄에만 둔다. 컴파일용 틀은 필드를 내지 않고(진짜 필드는 Paper 몸통 복사 전체 껍데기에 있다) 접근자만 낸다. 원시형만(열거형·객체는 4장).
- 몸통 복사 규칙(`BodyCopies`): 거울 필드는 복사 몸통에서 접근자 호출로 바뀌지만, **선언 클래스 자신의 생성자 `PUTFIELD` 는 그대로 둔다**(아래 2장).
  하위 클래스 생성자의 `PUTFIELD` 는 접근자로 간다(보기면 서버, 아니면 같은 필드).
- 보기의 `furnaceBound()` 는 `furnaceMob() != null`. 보기 생성 중(상위 Paper 생성자가 도는 동안)은 아직 몹이 안 들어가 자기 필드에 쓴다 — 생성자 몸통이 살아 있는 까닭.
- 서버 쪽: `NamedFields`(서버 `plugin` 패키지) — 객체 클래스 사슬에서 바닐라와 **같은 단순 이름** 클래스를 찾아 그 클래스에 선언된 원시형 필드만 VarHandle 로.
  `NamedFieldsSpecTest` 가 명세의 bound 줄마다 서버 필드·형식·final 을 본다.
- 스레드: 보기 메서드·필드는 몹 편집 길(`Entity.furnaceEdit` → `EntityEdit`)을 지난다 — 주인 스레드면 바로, 아니면 기존 규칙대로.

## 1. 묶인 제어 껍데기

`Mob#getMoveControl`·`getLookControl`·`getJumpControl`, 필드 `moveControl`·`lookControl`·`jumpControl`·`bodyRotationControl` 이 서버 제어의 보기를 돌려준다.

- 보기 = `NmsLinkedControls` 의 손 하위 클래스. 서버 제어 종류에 맞는 바닐라 클래스를 잇는다:
  `MoveControl`, `FlyingMoveControl`(maxTurn·hoversInPlace 는 서버 값으로 생성), `SmoothSwimmingMoveControl`, `LookControl`, `SmoothSwimmingLookControl`,
  `JumpControl`, `BodyRotationControl`. 종류는 서버 제어 클래스 사슬에서 위 이름이 처음 나오는 것(`ControlEdit.Kind`).
- 덮는 메서드(공개 메서드 전부): 이동 `hasWanted`·`getWanted*`·`getSpeedModifier`·`setWantedPosition`·`strafe`·`tick`, 시선 `setLookAt` 5종·`isLookingAtTarget`·`getWanted*`·`tick`,
  점프 `jump`·`tick`, 몸 `clientTick`. 각 호출은 `EntityEdit.OnControl(which, ControlEdit)` → 서버 `ChunkInternalsImpl.ControlBridge` 가 서버 제어에 그대로 부른다.
  `setLookAt(Entity…)` 의 목표 Y 는 바닐라 `getWantedY` 식(살아 있는 엔티티면 눈높이, 아니면 상자 가운데)을 호환 쪽에서 계산해 좌표로 보낸다.
- 같은 객체: 몹 껍데기 칸(`furnaceControls`)에 보기를 두고 서버 제어 종류가 같으면 다시 쓴다(`==` 가 Paper 처럼 참). 서버가 제어를 바꾸면 새 보기.
- 탈것: Paper `getMoveControl` 은 몹이 탄 몹을 조종하면 그 몹의 제어를 준다 — 서버에서 조종 탈것을 묻고 그 몹의 보기를 준다.
- 한계(Paper 와 다름, 관측 결과는 같음): 바닐라 안쪽 클래스(`Drowned$DrownedMoveControl`, `Vex$VexMoveControl`, `Shulker…LookControl` 등)는 가장 가까운
  바닐라 상위 클래스의 보기다. `instanceof MoveControl` 과 메서드 결과는 같고, `getClass()` 이름만 다르다. 안쪽 클래스 껍데기를 하위 클래스로 잇는 것은 같은 틀로 늘릴 수 있다.
- 이전 영역 3 `kind=child` 줄(`3-entity-ai.ports` 의 MoveControl·LookControl·PathNavigation 8줄)은 이 보기로 대체돼 지웠다. 그 줄은 "묶인 껍데기"가 없어
  늘 거절이었고, 보기가 같은 메서드를 덮는다. 열린 PR 744(묶인 껍데기를 Unsafe 로 만드는 안)는 PR 809 보기와 겹쳐 이 설계로 대신한다.

## 2. 길찾기 — 몸통 복사와 거울 충돌

증상: `PathNavigation` 필드 13개(`isStuck`·`speedModifier`·`maxDistanceToWaypoint`·`timeoutTimer` 등)를 리다이렉트로 적으면, Paper 생성자 몸통이
그 거울에 `PUTFIELD` 하므로 몸통 복사가 "거울 쓰기"로 생성자를 거절 → 생성자에 기대는 메서드 전부가 죽는다.

해결: `bound` 거울은 진짜 저장소이므로 **선언 클래스 자신의 생성자** 안 `PUTFIELD` 는 그대로 둔다(`BodyCopies.fieldDirect`). 다른 메서드·하위 클래스 생성자의
접근은 접근자로 간다. 그래서

- 플러그인 `new GroundPathNavigation(mob, level)` → Paper 생성자 그대로, 필드는 자기 칸(`maxDistanceToWaypoint` 0.5 등 Paper 초기값).
- 몹이 준 보기(`NmsLinkedNavigation`, PR 809) → 같은 접근자로 서버 길찾기의 같은 이름 필드.
- `GroundPathNavigation.avoidSun`, `WaterBoundPathNavigation.allowBreaching` 도 같은 줄.

측정(클라우드, 이 브랜치): 전체 껍데기 몸통 복사 19,595 → 19,657(+62), 필드 리다이렉트를 거친 복사 2,136 → 2,350, 채움 기준선 나아짐 189·나빠짐 0.

## 3. 행동 짝짓기 (다음 PR)

남은 59줄: `Behavior.minDuration·maxDuration·status`, 행동 하위 클래스 필드(`AnimalMakeLove.spawnChildAtTime`, `JumpOnBed.remainingJumps`,
`LongJumpToRandomPos.*`, `UseBonemeal.*` …), `Sensor.scanRate·timeToTick`, `NearestBedSensor.lastUpdate`, `Brain.lastScheduleUpdate`,
`ExpirableValue.timeToLive`, `WalkTarget.*`, `Activity.name`.

설계:
1. **보기 만들기**: `NmsLinkedBrain.getRunningBehaviors`·`getAvailableBehaviorsByPriority` 가 지금 주는 `ServerSide`(BehaviorControl 대역) 대신,
   서버 행동과 단순 이름이 같은 바닐라 행동 클래스의 생성 하위 클래스(`NmsBoundBehaviors$<이름> extends <바닐라> implements NmsBoundView`)를
   생성자 없이 할당해 서버 행동을 쥐게 한다(행동 생성자는 인자가 행동마다 달라 손으로 부를 수 없다 — 할당 뒤 필드는 bound 라 서버로 읽힌다).
   하위 클래스는 생성기가 `entity-behaviors.spec` 의 ref 줄 목록으로 낸다(손 클래스 60개를 쓰지 않는다).
2. **메서드**: `BehaviorControl` 5개(`getStatus`·`tryStart`·`tickOrStop`·`doStop`·`debugString`)를 보기에서 덮어 서버 행동으로. 나머지 바닐라 메서드는
   Paper 몸통 복사 그대로(필드가 bound 라 서버 값을 본다).
3. **열거형 필드**: `Behavior.status`·`CrossbowAttack.crossbowState`·`GateBehavior.*Policy`·`ShootTongue.state` 는 원시형이 아니다.
   `bound` 를 열거형까지 넓힌다 — 서버 상수 이름 ↔ 바닐라 상수 이름(같은 이름 증명은 증명기 표). `Activity.name`(final String)은 읽기만.
4. **짝 없는 행동**: `BehaviorBuilder` 로 만든 `OneShot` 람다는 바닐라에 클래스가 없다 — 서버 `OneShot` 보기(같은 이름)로 `status` 만.
5. **감지기·뇌·기억 값**: `Sensor` 보기는 PR 801 의 감지기 판정 연결 줄 자리에 같은 틀, `Brain.lastScheduleUpdate` 는 `NmsLinkedBrain` 이 이미 보기라 줄만,
   `ExpirableValue`·`WalkTarget` 은 값 객체라 플러그인이 만든 것과 뇌가 준 것을 같은 `bound` 규칙으로.

검증 틀은 이 PR 과 같다: 서버 `NamedFieldsSpecTest`(필드 있음), 전체 껍데기 탐침(서버 값과 같음·`new` 는 제 필드).

## 4. 검증 (이 PR)

- `ShimSpecBuildTest`(bound ref 줄은 틀 거울 대신 전체 껍데기 필드), `RedirectFieldChecks`, `PortSpec*`.
- 서버 `NamedFieldsSpecTest`: 명세 bound 34줄 모두 서버 같은 이름·같은 형식 필드, 쓰기 줄은 final 아님.
- 전체 껍데기 `MobControlShimTest`(`ShimControlProbe`): 닭·앵무새·아홀로틀 제어 종류, 같은 객체, 이동·시선·점프·몸 회전이 서버 제어에 닿음,
  bound 필드 읽기·쓰기가 서버 필드, 플러그인 `new MoveControl`·`new GroundPathNavigation` 은 제 필드이고 서버는 그대로. 기존 `MobNavShimTest` 그대로 통과.
- 서명 관문 새 차이 0.
