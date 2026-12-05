# 아이템 스택 컴포넌트 지도 (2026-12-05)

- 손 `ItemStack` 은 컴포넌트를 서버 꼴(키 → SNBT)로 쥐어 Paper 의 `components`(PatchedDataComponentMap) 필드가 없다. 그 필드를 읽는 Paper 몸통
  (getComponents·CODEC 람다·hashItemAndComponents 등)이 몸통 복사에서 버려졌다.
- 필드 리다이렉트로 PatchedDataComponentMap 사본을 주는 길은 버렸다: 그 형식은 final 이라 살아 있는 보기를 만들 수 없고, 복사 몸통의
  `components.setAll(...)` 같은 쓰기가 사본에만 적혀 조용히 사라진다.
- 대신 손 메서드: `ItemStack#getComponents()` = 스택에 매번 묻는 살아 있는 보기(`NmsStackComponents`, 바닐라처럼 나중 변경이 보인다),
  `Item#components()` = 패치 없는 한 개 스택의 값(공기도 기본 속성 값), `ItemStack(Holder, int, DataComponentPatch)` = 기본값 위에 패치
  (기본값과 같은 값은 뗀다 — 바닐라 fromPatch).
- 알려진 차이: 빈 스택의 getComponents 는 바닐라 `DataComponentMap.EMPTY` 와 내용은 같지만 다른 객체다(인터페이스 정적 필드는 `ref` 틀로
  이름 지을 수 없다 — 생성기가 거절).
- `DataComponentMap` 은 `ref` 틀(iterator·get·keySet). 일반 시험(껍데기 없음)에서는 기본 메서드(has·size·stream)가 던진다.
- 남은 것: ItemStack.CODEC 류(람다가 components 필드를 바로 읽음), DataComponentPatch.map(손 패치는 SNBT 표).
- 숫자: 몸통 복사 메서드 16,570 → 16,600. 정답기 다름 0. NmsStackComponentsTest 4개.
