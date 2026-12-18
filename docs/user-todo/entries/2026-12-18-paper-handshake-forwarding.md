# Paper PlayerHandshakeEvent — 포워딩 맡기기는 아직 안 됨 (2026-12-18)

- 하는 것: Paper `PlayerHandshakeEvent` 처리기가 불리고, `setFailed(true)` 하면 failMessage 로 접속을 끊는다.
- 안 하는 것: Paper 에서 처리기가 `setCancelled(true)` + serverHostname·socketAddressHostname·uniqueId·propertiesJson 을 채워 BungeeCord 포워딩 파싱을 **대신 맡는** 기능. Furnace 는 이 이벤트를 포워딩 검사 뒤에 부르고 값을 서버에 적용하지 않는다.
- 안 하면? 커스텀 포워딩(Velocity 식 자체 구현) 플러그인이 값을 넣어도 무시된다.
- 추천: 다음 PR 에서 이벤트를 BungeeForwarding 앞으로 옮기고 값 적용을 구현(서버 접속 흐름을 건드리므로 별도 PR).
