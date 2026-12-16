# 몹 목표 필드 리다이렉트 `=> goal` (2026-12-16)

- 증명기 wide(PR 903)가 증명한 몹 목표 필드 132줄 중 열거형 하나(`RangedCrossbowAttackGoal.crossbowState`)를 뺀 131줄을 `mob-goals.spec` 에 잇었다.
  길: 명세 `=> goal port [write]` → 생성 접근자 → `NmsGoalFields` → `NmsGoals.namedField`(목표 호출 길 `call`) → `ChunkInternals.MobGoals.namedField` → 서버 `NamedGoalFields`.
- 서버 쪽은 객체의 클래스 사슬에서 단순 이름이 key 의 클래스인 것을 찾아 그 클래스에 선언된 필드만 VarHandle 로 읽고 쓴다(가림 방지). final 은 쓰기 거절.
- 쓰기는 월드 몹만: 넣기 전 몹은 샌드박스 목표라 넣을 때 서버가 목표를 다시 만들어 값이 사라진다 → `UnsupportedNmsCall`(읽기는 샌드박스에서 된다).
- 새 서명 잠금은 클라우드에서 만들었다: paperclip 빌드 133 + `furnace/scripts/paperclip-bspatch.py` → `sig-table` 셋 + `fill-table` → `:furnace-compat-paper:shimLock`(잠금 +131줄뿐).
- 나머지 "그 밖" 433줄은 같은 길로 안 된다: 길찾기·제어·행동·월드 보더 등은 껍데기 객체가 서버 객체를 보는 길이 따로(NmsLinkedNavigation 등)라 종류마다 주인 연결이 필요하다.
