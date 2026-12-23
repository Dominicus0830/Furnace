# 서버 창 보기의 값 메서드(12-23)

- 플러그인이 만든 창은 Paper 몸통으로 돌고, 서버가 연 창의 보기는 손 조각의 `furnaceView$<이름>` 이 대신 돈다(`ServerViewMenus.hasViewHook`). `.ports` 의 `hand` 줄이라 Paper 몸통을 지우지 않는다.
- 왼쪽 이름이 `furnace…` 인 줄은 Paper 에 없는 내부 스텁이고, 빈 글이 "효과 없음"이다.
- 베틀 `getSelectablePatterns` 는 NMS 무늬 레지스트리(데이터 팩)가 호환 쪽에 없어 남겼다.
