# 2026-12-23 창 보기·게으른 캐시 (menu-views)

- 화로 창의 `getBukkitView()` 는 Paper 가 창 컨테이너를 화로 블록 엔티티로 형 변환한다 — `new FurnaceMenu(...)` 로 만든 창은 Paper 처럼 `ClassCastException` 이다.
- 플러그인이 만든 창의 보기 값(연료·쪽·진행도)은 서버 창 이식 줄(`getPage`·`setData`)이 아니라 창의 데이터 칸에서 읽고 쓴다(`NmsMenuCalls`). 서버가 연 창의 보기만 창 메서드에 묻는다.
- 감싸개 객체의 인스턴스 필드 쓰기는 `BodyCopies.LAZY_CACHES` 에 있는 게으른 캐시(눈사람·철 골렘 무늬)만 허용한다. 서버가 바꾸는 상태는 넣지 않는다.
- 남음: 서버가 연 창의 `getBukkitView()` 가 종류별 보기(`FurnaceView` 등)를 돌려주는 것, 양조대 창 생성자(`MinecraftServer#potionBrewing` 이 없음).
