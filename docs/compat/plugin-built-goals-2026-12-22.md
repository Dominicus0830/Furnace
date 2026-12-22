# 플러그인이 만든 바닐라 몹 목표 — 쌍둥이 생성자와 보기 가드 (2026-12-22)

## 문제
몹 목표(`Goal`) shim 객체는 **서버 목표의 보기**뿐이었다. `new MeleeAttackGoal(mob, …)` 의 손 생성자가 서버 목표를 만들고 shim 은 그것을 비춘다.
그래서 바닐라 목표를 상속한 플러그인 목표(`class X extends MeleeAttackGoal`)는 재정의가 무시되므로 `GoalSelector#addGoal` 이 거부했고(T-237),
목표 클래스의 Paper 필드가 없어 그 필드를 쓰는 Paper 몸통도 모두 던졌다.

## 해법
목표 객체는 둘 중 하나다. `furnaceBacking() != null` 이면 서버 목표의 보기, 아니면 플러그인이 Paper 몸통으로 만든 **자기 목표**.

1. **`new X(…)` (정확히 그 클래스)**: 손 생성자가 있으면 지금처럼 서버 목표를 만든다(더 빠르고 동작이 같다). 손 생성자가 없으면 Paper 생성자로 자기 목표가 된다.
2. **쌍둥이 생성자**: 상속한 클래스가 부르는 상위 생성자는 Paper 몸통이어야 한다. 같은 인자 뒤에 `NmsOwnGoal`(늘 null) 이 붙은 생성자를 합쳐 넣고
   (`OwnGoals`·`ShellMerge`), 거기에 Paper 몸통을 담는다. 부름은 플러그인 클래스는 `NmsLinker`, 복사된 Paper 하위 클래스는 `BodyCopies` 가 바꾼다.
   쌍둥이가 껍데기(몸통 복사 실패)면 연결기가 없는 생성자로 다룬다.
3. **필드**: 명세 낱말 `=> goal`·`=> goal-own`. 자기 목표면 자기 필드, 보기면 서버 목표의 같은 이름 값(`NmsGoals#boundField`: 주인 몹, 몹에서 나오는 값,
   원시형, 엔티티, 위치). 서버에 없는 이름은 이름을 밝혀 던진다. 빈 값으로 답하지 않는다.
4. **보기 가드**(`ServerViewMenus`): 필드를 쓰는 재정의 메서드 맨 앞에 `if (furnaceServerView())` 를 끼워 보기는 상위(서버로 넘기는 몸통)로 보낸다.
   `canUse` 는 상위가 추상이라 `NmsGoals.canUse(this)` 로 간다.
5. **넣기**: 자기 목표는 `Goal` 을 바로 상속한 목표와 같은 어댑터(`NmsPluginGoal`)로 서버 선택기에 들어간다. 서버 목표를 가진 채 온 플러그인 클래스(연결기를
   거치지 않은 경우)는 지금처럼 T-237 로 거부한다.

## 같이 고친 서버·공통 값
- **오래 쥔 엔티티 객체의 자리**: shim `Entity#getX·getY·getZ·position·getYRot·getXRot·getYHeadRot·isRemoved·isAlive` 가 객체를 만든 순간의 값으로 멈춰 있었다.
  목표는 몹 객체를 여러 틱 쥐고 있어 "다 왔는가" 판단이 영영 거짓이었다. 주인 스레드에서는 지금 값을 읽는다(`ChunkInternals#entityPlaceNow`·
  `entityValidNow`). 다른 스레드에서는 전처럼 만든 때 값이다. 지워진 엔티티는 마지막 자리를 답한다.
- **기본 속성**: 모든 생물에 `generic.attack_knockback`(0.0)이 빠져 있어 Paper 의 근접 공격 몸통이 던졌다. 떠돌이 상인 이동 속도(0.5 → 0.7), 갑옷 거치대 이동
  속도(0.0 → 0.7)와 오르는 높이(0.6 → 0.0)도 바닐라와 달랐다. `DefaultAttributesParityTest` 가 이제 모든 종류를 바닐라 표와 견준다.
- `PathfinderMob.movingTarget` 을 서버 몹에 이었다.

## 결과 (로컬, 기준 c8c99fddd)
- 던지는 메서드 3,611 → 3,432(−179).
- 시험: `o3/GoalSubclassShellTest`(`ShimGoalSubclassProbe`): 플러그인 jar 를 연결기로 올려 근접 공격·가까운 표적·되받아치기·칸 찾아가기·이름 없는 하위 클래스를
  실제 서버 틱으로 돌린다. `NmsGoalFieldTest`: 보기의 객체 필드, 쥔 몹 객체의 자리.

## 남은 것
- 아직 던지는 목표 몸통: `PanicGoal#shouldPanic`(생물의 마지막 피해 `getLastDamageSource`), `EatBlockGoal`(청크 안쪽), 물고기 떼·라마 행렬·어깨 앉기·습격 목표
  (몹 쪽 필드). 몹 공통 필드 묶음에서 잇는다.
- `Mob.goalFloat`: Paper 설정 `spawner-nerfed-mobs-should-jump` 가 Furnace 에 없어 늘 null 이고, 넣으면 던진다.
