# 묶인 몹 제어·길찾기 필드 (2026-12-16)

- 리다이렉트 거울을 Paper 생성자가 `PUTFIELD` 하면 몸통 복사가 생성자를 거절해 그 클래스 몸통이 줄줄이 죽는다. `=> bound` 거울은 진짜 저장소라 선언 클래스 자신의
  생성자 쓰기만 직접 둔다(`BodyCopies.fieldDirect`). 하위 클래스 생성자 쓰기는 접근자로(보기면 서버로 가야 하므로).
- 보기(`NmsBoundView`)의 `furnaceBound()` 는 `furnaceMob() != null` 로 판단 — 보기 생성자가 상위 Paper 생성자를 부르는 동안은 아직 null 이라 그 쓰기는 자기 칸으로 간다.
- `ref` 클래스 틀은 bound 필드를 내지 않는다 → `ShimSpecBuildTest` 거울 검사에서 bound 줄은 뺀다. 탐침은 필드를 직접 못 만지므로 `FieldRedirects.get$<클래스>$<필드>` 를 부른다(링커가 플러그인 GETFIELD 를 바꾸는 곳과 같다).
- 명세 겹이름: `getWantedY` 는 `()D` 와 `(Entity)D`, `JumpControl.jump` 는 필드 `Z` 와 메서드 `()V` → 서술자를 써야 shimLock 이 받는다.
- 서버 제어 하위 클래스(`DrownedMoveControl` 등)는 바닐라 안쪽 클래스라 이름이 다르다 — 보기 종류는 사슬에서 바닐라 공개 이름이 처음 나오는 클래스.
- 클라우드 재현: paperclip(1.21.1-133)+`scripts/paperclip-bspatch.py` → `/tmp/paperclip/paper-1.21.1.jar`, sig-table·fill-table 을 `-PsigJar`, jar 를 `~/.cache/furnace-vanilla-extract/1.21.1/work/paper-server-mojmap.jar` 로 복사, gradle 은 `-I mirror.gradle -PskipOracle=true`(오프라인 불가).
- (2차) 바닐라 `Behavior.tryStart·tickOrStop·doStop` 은 final — 보기 하위 클래스로 덮을 수 없어 껍데기 몸통 앞에 머리를 붙였다(`BoundCalls`, 머리 뒤 첫 명령 앞 F_SAME 틀,
  원래 몸통이 그 자리에 틀을 두면 그것을 씀). 행동 보기는 생성자 없이 할당 — 묶이지 않은 필드(entryCondition 등)는 null 이라 머리 없는 protected 몸통은 부르면 안 된다(플러그인은 못 부름).
- 공개 아닌 열거형 필드(`CrossbowAttack$CrossbowState`, `ShootTongue$State`)는 생성 접근자 서명에 쓸 수 없어 javac 가 막는다 — 명세에서 뺌.
- `NmsEntityObjectFieldTest.typeVehicleAndPassengersFollowTheHandGetters` 한 번 간헐 실패(다시 돌리면 통과, 이 변경과 무관한 탈것 시험).
- (3차, 12-17) 감지기 보기는 생성자 없이 할당하지 않고 바닐라 `SensorType.create()` 로 만든다 — 서버·바닐라 클래스 이름이 다른 감지기(서버 ArmadilloScareDetectedSensor ↔ 바닐라 MobSensor 등)도 바른 클래스가 된다. ref `SensorType` 줄에 `create` 를 적어야 틀이 컴파일된다.
- 손 shim(조각)에 `=> bound` 를 달면 생성기가 거울(제 칸)을 내므로 손 코드는 필드를 선언하지 않고 `NmsBoundFields` 로만 만진다(ExpirableValue). 바닐라 값 대조 9/9 같음 그대로.
