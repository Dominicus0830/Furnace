# 패킷 API 필드 기반 타입 래퍼 (2026-12-17)

- 현황(12-17 측정): play 패킷 179종 중 손 타입 래퍼 34종, 나머지 145종은 `GenericPacket`(이름 붙은 필드)으로 읽고·바꾸고·보낼 수 있다(손 코덱 포함).
- 문제: 자주 쓰는 패킷이 `get("food")` 같은 문자열 필드로만 다뤄졌다. 타입 래퍼를 손 코덱으로 하나씩 쓰면 서버 코덱·ProtocolLib 다리(TypedPacketBridge)를 따로 또 써야 한다.
- 해법: `FieldBacked` — 와이어는 범용 코덱(스키마)이 그대로 맡고, 레코드는 `fields()`/`PacketType.ofFields` 로 필드 묶음과 오간다. 서버 `ProtocolTable.registerFieldBacked`, compat `SchemaPacketReverse/Bridge` 가 자동으로 따라온다(레코드 + `PacketTypes.fields(...)` 한 줄이면 끝).
- 함정: `GenericPacket` 생성자는 타입 레코드 종류를 거부한다 — 필드 기반 종류는 compat 에서 `GenericPacket` 을 만들지 말고 `PacketStruct` 로 넘길 것(SchemaPacketBridge.convert).
- 1차 6종: entity_event·game_event·hurt_animation·block_destruction·set_health·tab_list. 게임 이벤트 번호 상수는 바닐라 ClientboundGameEventPacket 순서(0~13).
