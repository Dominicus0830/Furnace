# 1.21.3 내부 클래스 값 연결 — 확인한 것 (2026-12-25)

- **순간이동 패킷에 속도가 들어간다.** 1.21.3 의 위치 패킷은 도착 속도와 "상대값" 깃발 11개를 함께 보낸다. `sendTeleport`·`correctTo` 는 서버 속도도 같이 맞춘다. 플러그인이 `TeleportTransition` 을 넘기면 속도와 깃발이 그대로 간다.
- Bukkit `RelativeTeleportFlag` 의 옛 이름(X·Y·Z·YAW·PITCH)은 1.21.3 Paper 에서 **속도** 깃발의 다른 이름이다. 위치는 언제나 절대값이다.
- **수레 마찰(`Minecart#setFrictionState`)** 은 `OldMinecartBehavior.getSlowdownFactor` 에서 읽는다. 새 수레(`NewMinecartBehavior`)를 합칠 때도 같은 줄이 필요하다.
- **던진 엔더 진주 목록(`ServerPlayer.enderPearls`)** 을 플러그인이 고치면 서버 목록이 바뀐다. 다른 region 에 있는 진주는 이 플레이어의 스레드가 만질 수 없어 거절한다.
- `TeleportTransition` 의 짧은 생성자는 얇은 껍데기에서는 몸통이 없다. `:test` 에서는 정식 레코드 생성자를 쓴다.
- 가짜 플레이어에게 가는 패킷은 통로의 이벤트 루프를 거쳐 도착한다. 시험은 틱 수를 못 박지 말고 도착할 때까지 기다린다.
- **판을 올릴 때 이름만 바뀌고 내용은 옛 판으로 남는 것**(1.21.3 에서 실제로 있던 것): Spigot 이름표 번들(`tools/compat/gen-spigot-names.md` 로 다시 만든다), `SpigotMappingFiles` 의 Mojang 매핑 sha1·크기(버전 파일의 `server_mappings`), 손으로 적은 블록 엔티티 순서(`BlockEntity.TYPES`, 새 종류는 끝이 아니라 중간에 들어갈 수 있다). `kind-classes` 는 추출기로, `kind-menus` 는 `MenuType` 을 javap 로 다시 확인했고 1.21.1 과 창 종류가 같다.
