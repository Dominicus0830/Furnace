# 필드 리다이렉트 `=> server` 대상과 복사 몸통의 리다이렉트 접근자 (2026-12-05)

## 무엇
- 몸통 복사(BodyCopies)가 "필드 리다이렉트 거울" 필드를 만나면 막히던 것을, 생성된 리다이렉트 접근자(`FieldRedirects` 의 정적 `get$…`/`set$…`)를 부르도록 바꿨다. 생성자 안 PUTFIELD 는 거울 그대로 둔다(아직 서버 개체가 없으므로).
- 새 리다이렉트 대상 `=> server`: 감싸는 서버 클래스 `org.domi.furnace.server.entity.<SimpleName>` 의 **같은 이름 원시형 인스턴스 필드**에 잇는다. 키는 `"Simple#field"`.
  - 호환 쪽: `NmsEntityFields.named/setNamed` → `Entity.furnaceNamedField` → 떨어진 엔티티는 `DetachedSession.namedField`, 붙은 엔티티는 `EntityEdit.GetNamedField`/`SetNamedField` 로 주인 스레드에서.
  - 서버 쪽: `NamedEntityFields` 가 `privateLookupIn` + `VarHandle` 로 찾는다. `.`/`$` 든 키, Entity 아닌 클래스, 정적·원시형 아닌 필드, 쓰기 때 final 필드는 거부.
  - 떨어진 엔티티 쓰기는 `SetNamedField` 가 `EntityOp` 로 남아 추가될 때 다시 적용된다.
  - 접속한 플레이어는 아직 잇지 않음(UnsupportedNmsCall "this field of a connected player is not linked yet").
- 줄: entity.spec 65, mob-goals.spec 4, 새 entity-fields.spec 88(다른 spec 에 없는 엔티티 클래스). entity-data.spec 은 도구 생성이라 손대지 않았다(그 클래스들은 다음 묶음).

## 숫자
- 복사 메서드 13,600 → 13,774, 리다이렉트 접근자 경유 필드 접근 779.
- 껍데기 jar NMS 메서드 살아 있음 32,440 → 32,616.

## 함정
- spec 멤버를 더하면 `:furnace-compat-paper:shimLock` 을 다시 돌려야 한다.
- 서버 필드 이름이 Paper 와 같다는 것은 "같은 이름·같은 원시형"으로만 맞춘다. 줄은 이름·형식으로 기계 짝지었다(가정: 같은 이름이면 같은 뜻). 의미가 다른 같은 이름 필드가 드러나면 그 줄을 빼야 한다.
- `NmsEntityNamedFieldTest` 가 모든 `=> server` 줄이 서버에서 풀리는지(`NamedEntityFields.resolvable`) 확인한다 — 서버 필드 이름을 바꾸면 이 시험이 잡는다.

## 2묶음(같은 날): 영역 필드와 엔티티 난수
- 서버·명령(`NmsServerFields`, server-commands.spec 9줄), 블록·레벨(`NmsBlockFields`·`NmsLevelFields`, `Level.threadSafeRandom` 손 필드) — 영역 워커 둘이 나눠 함.
- `Entity.random => NmsEntityFields.random read=any`: 엔티티마다 하나인 보기 `NmsEntityRandom` 이 서버 엔티티 난수(`LegacyRandomSource`)를 그대로 돌린다(사본 아님 — 수열·순서 같음).
  - 붙은 엔티티·접속한 플레이어: 호출마다 주인 검사 후 `NmsEntities.call` 로 주인 스레드에서(작업 스레드면 맡겨 기다림). 서버 쪽 `EntityEdit.GetRandom` → `ServerEntityRandom`.
  - 월드 밖 엔티티: 세션 잠금 안에서 샌드박스 난수로 돌리고 `EntityOp.RandomState` 를 기록 → 넣을 때 그 자리에서 같은 상태로 맞춘다.
  - 함정: 서버 `Player` 는 서버 `Entity` 의 하위 클래스가 아니다 — 플레이어 길(`entityEditNow` 의 PlayerHandle 분기)을 따로 둬야 한다.
- 숫자: 몸통 복사 13,773 → 13,909, NMS 살아 있음 32,616 → 32,737.
- 남은 큰 뿌리(이식 필요라 건너뜀): `BlockStateBase.cache`(89, Cache 생성자가 바닐라 모양·빛 계산), `VoxelShape.shape`(24, 격자 없음), `AttributeInstance.modifiersByOperation`(83, 막힘이 필드가 아니라 떨어진 속성 생성자), Paper `WorldConfiguration` 구역들(설정 트리 이식 필요).

## 블록 상태 캐시(같은 날)
- Paper `BlockStateBase.cache` 를 읽는 메서드 중 `getCollisionShape`·`isCollisionShapeFullBlock`·`isFaceSturdy` 를 손 BlockStateBase 에서 서버 표(바닐라에서 뽑은 상태별 충돌 모양·면 단단함)로 준다 — 바닐라 캐시값(빈 세계·원점)과 같다. 동적 모양 블록(캐시 없음 — Paper 는 위치마다 블록에 다시 묻는다)은 UnsupportedNmsCall.
- `SupportType` 은 상수마다 몸통이 있는 **추상** 열거형이라 `class` 줄로 만들면 접근 플래그(ABSTRACT)가 잠금과 달라 `ShimSpecBuildTest` 가 막는다 → `ref` 줄(컴파일용 틀, 실행 때 껍데기가 이김). 첫 실제 `ref` 줄이라 `ShellRefTest` 가 부모 로더의 진짜 틀 목록까지 보던 것을 시험 자기 틀만 보게 고쳤다.
- 남음: `propagatesSkylightDown`(서버에 상태별 값이 없다 — 서버 NetherrackBlock 도 근사), `getFaceOcclusionShape`(면 모양 계산 = VoxelShape 격자 필요).
- 몸통 복사 13,977 → 14,098.
