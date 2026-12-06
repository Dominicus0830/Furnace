# 몹 목표·길찾기: NMS Mob#getTarget·setTarget·getNavigation 을 서버 몹에 잇기 (2026-12-05)

## 목표
- 서버 `Mob.setTarget(t, fireEvent)` 를 Paper 꼴로 더했다: 이벤트를 낼 때 같은 목표면 이벤트 없이, 다르면 `entityTarget` 게임 이벤트(취소 가능) 뒤 바꾼다.
  인자 하나짜리는 `setTarget(t, true)`. 엔더맨·좀비 피글린은 두 인자판을 재정의(Paper 와 같음), 크리퍼·여우는 한 인자판 재정의 그대로(Paper 도 그렇다).
- NMS `Mob#getTarget`(손) = 서버 목표 UUID → `ServerLevel.getEntity`. `setTarget(LivingEntity)` = 이벤트 냄, `setTarget(LivingEntity, TargetReason, boolean)` = Paper 처럼 재정의를 건너뛴 기본판.
  API 는 `MobGoals.setTarget(UUID, plain, fireEvent)`(월드 엔티티 → 접속 플레이어 순으로 찾고, 없으면 IllegalArgumentException).
- 남은 차이: Bukkit `EntityTargetEvent`·`EntityTargetLivingEntityEvent` 클래스는 있으나 서버 목표 이벤트에 이유(TargetReason)가 없어 Bukkit 다리는 아직 없다.
  Paper AI 는 세 인자판을 부르지만 서버 AI 는 아직 한 인자판이다(크리퍼·여우 재정의 차이가 AI 쪽에서만 남음).

## 길찾기
- `ChunkInternals.EntityEdit.OnNav(NavEdit)` 로 서버 몹의 `navigation` 을 소유 스레드에서 부른다(moveTo·createPath·stop·tick·isDone·setCanFloat·문 열기 등).
  경로는 `PathValue`(노드 목록·목표·도달·다음 노드 번호) 로 오가고 `token` 은 서버 `Path` — 노드 수가 같으면 같은 서버 경로를 다시 쓴다.
- 호환 쪽 `NmsLinkedNavigation`: 바닐라 길찾기 종류 다섯(Ground·WallClimber·Flying·WaterBound·Amphibious)의 하위 클래스가 서버 몹 길찾기에 연결된다.
  `Mob#getNavigation` 은 이 연결 보기를 캐시하고 종류가 바뀌면 다시 만든다. 조종하는 탈것 몹이 있으면 그 몹의 길찾기(바닐라와 같음).
  NMS `Path` 객체는 같은 서버 경로면 같은 객체(약한 지도 두 개).
- 시험: 바닐라 껍데기 생성자가 필요해 일반 단위 시험이 아니라 전체 껍데기 탐침(`MobNavShimTest`·`ShimNavProbe`, 닭·거미·앵무새·대구·아홀로틀).
- 남은 차이: 서버가 `EntityPathfindEvent` 를 내지 않는다(Paper API 꼴 클래스만 있음 — 껍데기 createPath 몸통 복사가 닿게). 길찾기 내부(노드 평가기·노드 캐시)는 서버 것이고 NMS 로 바꾸기는 안 된다.

## 함정
- 생성기: `<init>` 을 적은 ref 틀의 상위가 shim 이면 그 상위에 ShimCtor 생성자가 필요하다(`ShimGenerator.markers()` 에 갈래 추가).
- ref 줄에 같은 이름 겹침(`tick`, `isStuck`)은 서술자를 붙여야 한다. ref 틀에는 인스턴스 필드를 적을 수 없어 `Node` 필드는 VarHandle 로 읽는다.
- Amphibious 생성자는 (Mob, Level), Flying 도 문 메서드 네 개를 가진다.
