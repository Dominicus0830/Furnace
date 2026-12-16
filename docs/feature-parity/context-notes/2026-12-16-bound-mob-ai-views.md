# 묶인 몹 제어·길찾기 필드 (2026-12-16)

- 리다이렉트 거울을 Paper 생성자가 `PUTFIELD` 하면 몸통 복사가 생성자를 거절해 그 클래스 몸통이 줄줄이 죽는다. `=> bound` 거울은 진짜 저장소라 선언 클래스 자신의
  생성자 쓰기만 직접 둔다(`BodyCopies.fieldDirect`). 하위 클래스 생성자 쓰기는 접근자로(보기면 서버로 가야 하므로).
- 보기(`NmsBoundView`)의 `furnaceBound()` 는 `furnaceMob() != null` 로 판단 — 보기 생성자가 상위 Paper 생성자를 부르는 동안은 아직 null 이라 그 쓰기는 자기 칸으로 간다.
- `ref` 클래스 틀은 bound 필드를 내지 않는다 → `ShimSpecBuildTest` 거울 검사에서 bound 줄은 뺀다. 탐침은 필드를 직접 못 만지므로 `FieldRedirects.get$<클래스>$<필드>` 를 부른다(링커가 플러그인 GETFIELD 를 바꾸는 곳과 같다).
- 명세 겹이름: `getWantedY` 는 `()D` 와 `(Entity)D`, `JumpControl.jump` 는 필드 `Z` 와 메서드 `()V` → 서술자를 써야 shimLock 이 받는다.
- 서버 제어 하위 클래스(`DrownedMoveControl` 등)는 바닐라 안쪽 클래스라 이름이 다르다 — 보기 종류는 사슬에서 바닐라 공개 이름이 처음 나오는 클래스.
- 클라우드 재현: paperclip(1.21.1-133)+`scripts/paperclip-bspatch.py` → `/tmp/paperclip/paper-1.21.1.jar`, sig-table·fill-table 을 `-PsigJar`, jar 를 `~/.cache/furnace-vanilla-extract/1.21.1/work/paper-server-mojmap.jar` 로 복사, gradle 은 `-I mirror.gradle -PskipOracle=true`(오프라인 불가).
