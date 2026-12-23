# `restoreFrom` 과 `lastSectionPos` — 대조와 함정 (2026-12-23)

대조: Paper 1.21.1 빌드 133 바이트코드.

- `Entity#restoreFrom`: 옛 Bukkit 객체의 핸들을 새 엔티티로 옮기고, 저장 데이터("Dimension" 뺌)를 읽고, 포털 쿨다운·처리기를 옮긴다.
  Furnace 는 저장 데이터를 먼저 읽는다(월드의 엔티티가 다른 UUID 를 받으면 거절하고 아무것도 바꾸지 않는다).
- Paper 와 다른 점: 옛 shim 은 옛 서버 엔티티를 보는 새 Bukkit 객체를 갖는다(같이 쓰면 옛 것을 지우는 호출이 새 것을 지운다). 옛 엔티티에 이미 예약한
  엔티티 스케줄러 작업은 따라오지 않는다. 접속한 플레이어의 Bukkit 객체는 옮기지 않는다.
- 점화 TNT 주인·아이템 던진 사람·발사체 주인은 Furnace 저장 데이터에 UUID 가 있어 따로 옮길 것이 없다. 벡스 주인만 저장되지 않아 따로 옮긴다.
- `ServerPlayer#restoreFrom`: Paper 는 객체(허기·경고 추적·엔더 상자)를 넘기고 옛 플레이어를 버린다. 여기서는 값을 베낀다. 채팅 세션(접속의 서명
  열쇠)과 청크 보기 범위(서버가 정함)는 옮기지 않는다. 능력 알림은 Paper 처럼 연결이 없으면 건너뛴다.
- 함정: 속성 기본값을 바꾼 바로 뒤의 `setHealth` 는 옛 최대 체력으로 잘린다(서버의 최대 체력 입력은 틱에서 맞춘다) — `Player#syncAttributes` 로 먼저 맞춘다.
  플러그인이 `setBaseValue` 뒤 곧바로 `setHealth` 를 부르는 경우는 그대로 남아 있다.
- 월드 밖 플레이어의 이름 필드 읽기·쓰기가 `ThreadOwnershipException` 이었다 — `InternalsImpl#entityNow` 가 월드 밖 플레이어는 바로 준다.
- `lastSectionPos`: 청크 지도가 움직일 때마다 지금 구역으로 고치는 값이라, 쓴 값은 다음에 움직일 때까지만 남는다.
