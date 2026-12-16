# 묶인 몹 제어·길찾기·행동 보기 설계 (2026-12-16)

몹 목표 필드 131줄(PR 920) 뒤 증명기 `wide`(PR 903)가 증명했지만 명세에 못 넣은 줄 433개 중 몹 AI 쪽 세 묶음을 잇는다.
순서는 **묶인 제어 껍데기 → 길찾기 몸통 복사와 거울 충돌 → 행동 짝짓기**. 1·2는 1차 PR(#922), 3은 2차 PR.

| 묶음 | 증명 줄 | 막혀 있던 까닭 | 이 문서의 답 |
|---|---|---|---|
| 제어(이동·시선·점프·몸 회전) | 21 | 몹이 돌려주는 제어 껍데기가 서버 제어에 묶이지 않음(`Mob#getMoveControl` 던짐) | 1장 제어 보기 + 3장 `=> bound` |
| 길찾기 | 13 | 거울 필드를 리다이렉트로 바꾸면 Paper 생성자 몸통의 `PUTFIELD` 가 거절돼 복사 몸통이 죽음 | 2장 선언 클래스 생성자 직접 쓰기 |
| 행동·감지기·뇌 | 59 | 껍데기 행동 ↔ 서버 행동 짝이 없음(플러그인 행동 → 서버 쪽만 있음) | 3장(2차 PR 57줄) + 3-2(3차 PR 5줄, 2+1줄은 줄 없이 이미 같음) |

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

## 3. 행동 짝짓기 (2차 PR)

증명 줄 59개 중 행동 57줄을 잇는다: `Behavior.minDuration·maxDuration·status`, `GateBehavior.orderPolicy·runningPolicy·status`, `DoNothing.*`,
행동 하위 클래스 필드(`AnimalMakeLove.spawnChildAtTime`, `JumpOnBed.remainingJumps`, `LongJumpToRandomPos.*`, `UseBonemeal.*` …, 명세 `entity-behaviors.spec`).

1. **보기 만들기**: `NmsLinkedBrain.getRunningBehaviors` 가 서버 행동마다, 서버 행동 클래스 사슬에서 단순 이름이 같은 첫 바닐라 행동 클래스
   (`entity-behaviors.spec` 의 ref 줄 — 서버 행동 32종과 같은 이름인 바닐라 클래스, `NmsBoundBehaviors`)의 객체를 **생성자 없이 할당**해 서버 행동에 묶는다
   (`NmsBoundCalls.bind`). 바닐라 생성자 인자는 행동마다 달라 하위 클래스 보기로는 부를 수 없고, 필드는 bound 라 생성자 값이 필요 없다. 같은 서버 행동은 같은 객체.
   맞는 클래스가 없으면(바닐라에서 `BehaviorBuilder` 로 만드는 행동 등) 예전 대역(`ServerSide`).
2. **메서드 머리 `-> @bound`**: `BehaviorControl` 5개(`getStatus`·`tryStart`·`tickOrStop`·`doStop`·`debugString`)는 바닐라 `Behavior`·`GateBehavior`·`DoNothing`
   에서 final 이라 하위 클래스로 덮을 수 없다. 그래서 전체 껍데기 빌드(`BoundCalls`)가 그 몸통 앞에 머리를 붙인다:
   `if (NmsBoundCalls.bound(this)) return NmsBoundCalls.call(this, "Behavior#tryStart", args);` — 묶인 보기면 서버 행동이 돌리고(받은 레벨·엔티티 대신 그 몹),
   플러그인이 `new` 로 만든 바닐라 행동은 Paper 몸통 그대로다. 하위 클래스가 이 5개를 덮는 곳은 없다(Paper javap 확인).
3. **열거형 필드**: `bound` 를 공개 열거형까지 넓혔다 — 서버는 상수 이름을 주고받고(`NamedFields`), 호환은 같은 이름의 바닐라 상수로 바꾼다(`NmsBoundFields`).
   공개 아닌 열거형(`CrossbowAttack.crossbowState`, `ShootTongue.state`)은 접근자 서술자에 그 형식을 쓸 수 없어 뺐다.
4. **뺀 것**: `OneShot.status`(바닐라 추상 — 보기를 만들 수 없다).

## 3-2. 두뇌·감지기·기억 값 (3차 PR, 2026-12-17)

남은 7줄 중 5줄을 잇고, 2+1줄은 줄 없이 이미 Paper 값이다.

- `Brain.lastScheduleUpdate` — 두뇌 보기(`NmsLinkedBrain`)가 `NmsBoundView` 를 구현한다(`furnaceBound` = 몹에 붙었는가). 서버 두뇌의 같은 이름 필드(`BrainEdit.GetBrainField`).
  몹에 안 붙은 빈 두뇌(`NmsLinkedBrain.empty()`)·플러그인이 만든 두뇌는 제 칸.
- `Brain.sensors`(증명 줄은 아니지만 감지기 보기의 입구) — `=> bound` 를 **읽기 전용 객체 필드**까지 넓혔다: 묶인 보기가 값을 만든다. 두뇌 보기는 서버 감지기마다
  바닐라 `SensorType.create()` 로 만든 감지기(바닐라가 그 종류로 만드는 바로 그 클래스)를 `NmsBoundCalls.bind` 로 서버 감지기에 묶어 지도로 준다. 서버 감지기가
  그대로면 같은 지도·같은 객체. 플러그인이 이 지도에 넣은 감지기는 서버가 돌리지 않는다(바닐라는 돌린다 — 플러그인 감지기 추가는 별도 일).
- `Sensor.scanRate`·`Sensor.timeToTick`·`NearestBedSensor.lastUpdate` — 묶인 감지기면 서버 감지기 필드. `Sensor.tick(level, entity)`(바닐라 final)는 `-> @bound` 머리로 서버 감지기가 돈다.
- `ExpirableValue.timeToLive` — 손 shim 이라 생성기가 내는 거울이 곧 제 칸이고 손 코드도 `NmsBoundFields` 로만 만진다. 두뇌 보기 `getMemories()` 가 주는 값은
  서버 기억 값 객체에 묶여(`BrainSlot.token`) 남은 틱 읽기·쓰기·`tick()` 이 두뇌에 닿는다(바닐라 getMemories 의 값처럼). `ExpirableValue.of` 로 만든 값은 제 칸.
- 줄이 필요 없는 것: `WalkTarget.speedModifier`·`closeEnoughDist`(final, 두뇌 보기가 서버 값으로 생성자를 불러 만든다), `Activity.name`(final, 바닐라 등록 상수 자신).
  리다이렉트를 달아도 늘 제 칸을 읽으므로 넣지 않았다.

## 4. 검증 (이 PR)

- `ShimSpecBuildTest`(bound ref 줄은 틀 거울 대신 전체 껍데기 필드), `RedirectFieldChecks`, `PortSpec*`.
- 서버 `NamedFieldsSpecTest`: 명세 bound 34줄 모두 서버 같은 이름·같은 형식 필드, 쓰기 줄은 final 아님.
- 전체 껍데기 `MobControlShimTest`(`ShimControlProbe`): 닭·앵무새·아홀로틀 제어 종류, 같은 객체, 이동·시선·점프·몸 회전이 서버 제어에 닿음,
  bound 필드 읽기·쓰기가 서버 필드, 플러그인 `new MoveControl`·`new GroundPathNavigation` 은 제 필드이고 서버는 그대로. 기존 `MobNavShimTest` 그대로 통과.
- 서명 관문 새 차이 0.
- 2차: 서버 `NamedFieldsSpecTest` 가 행동 57줄도 본다(열거형은 서버도 열거형). 전체 껍데기 `MobBrainShimTest` — 주민이 돌리는 서버 행동이 바닐라 클래스 보기로 오고,
  상태(`getStatus`·`status` 필드)·`minDuration` 이 서버 값이며, 플러그인이 만든 바닐라 `CountDownCooldownTicks` 는 묶이지 않고 Paper 몸통으로 돈다.
