# 2026-12-22 주 스레드 청크 동기 읽기 — 함정

- "region tick did not finish within 1000 ms" 경고의 첫 프레임이 늘 `EntityStore$LongMap.get`·`maskedOrder` 면 거대한 상자 조회를 의심한다.
  `forEachIn` 은 상자 높이만큼 구역을 해시로 찾으므로 높이 ±1e7 상자 하나가 125만 번 조회다. 청크 하나는 `EntityStore.inChunk`(TreeMap 한 구간)로.
- 원인을 찾을 때 빌림 경고만 보지 말고 jstack 을 0.5초마다 떠서 region 스레드 맨 위 프레임을 센다(`/tmp/js.*` 로 150장이면 충분).
- 접속 봇 재현: 콘솔 명령을 `tail -f fifo | java` 로 넣으면 tail 이 EOF 까지 내보내지 않아 명령이 종료 때 한꺼번에 실행된다 — `exec 3<>fifo; java < fifo`.
- 따로 남은 것(이번 범위 밖): ItemsAdder `BlockFromToEvent` 처리기가 region 스레드에서 안 올라온 이웃 청크 칸을 읽어 "the chunk is not loaded"
  (새 월드에서 수천 건, 기준 브랜치도 같음). 바닐라는 블록 틱 청크의 이웃이 늘 올라와 있다 — 물이 올라오지 않은 청크 쪽으로 흐름을 시도하는지 확인 필요.
  ItemsAdder 끄기 때 `InventoryView` class→interface `IncompatibleClassChangeError`(Paper Commodore 가 옛 api-version 플러그인의 invokevirtual 을 바꿔 줌, Furnace 에 없음).
