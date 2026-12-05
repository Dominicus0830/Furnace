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
