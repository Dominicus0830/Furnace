# 디스크 저장소 shim — 함정 (2026-12-22)

설계: `docs/compat/level-region-storage-2026-12-22.md`.

- 생성 `class` 줄은 `C(ShimCtor)` 생성자를 받는다. 그러면 몸통 복사가 "감싸개라 필드가 비어 있을 수 있다"고 보아 그 클래스의 필드를 읽는 Paper 몸통을 모두 막는다. 필드를 Paper 와
  같은 이름·형식으로 들 수 있는 클래스는 `src/main/java` 의 손 클래스(ShimCtor 없음)로 두면 몸통이 한꺼번에 풀린다(`ChunkStorage`·`SectionStorage`).
- `ref` 틀의 메서드에는 `throws` 가 없다. 틀만 부르는 `try` 에서 `catch (IOException …)` 를 쓰면 컴파일이 안 된다 — `NmsLevelStorages.disk` 로 감싼다.
- moonrise 인터페이스(`ca/spottedleaf/`)는 생성 선언에서 빠진다. 추상 상위가 그 인터페이스의 메서드를 부르면 "없는 멤버"가 되므로, 인터페이스를 `src/main/java/ca/…` 에 손으로 두고 손 클래스가 구현한다.
- `ServerLevel` 의 필드 초기화 순서: 저장 폴더(`convertable`)가 정해진 뒤에 관심 지점 저장소 → 청크 공급원(`ChunkMap` 이 관심 지점 저장소를 쥔다) 차례로 만든다.
- 월드를 내릴 때 IO 차례를 비운 뒤 내림 표시를 세우는 사이에 들어온 읽기·쓰기가 닫힌 저장소를 다시 열 수 있었다. 표시를 세운 뒤 한 번 더 비우고, 표시 뒤의 것은 거절한다.
- 바닐라 `RegionFileStorage#write` 는 좌표를 견주지 않는다(견주는 것은 `ChunkStorage#write` 와 읽기 쪽이다).
