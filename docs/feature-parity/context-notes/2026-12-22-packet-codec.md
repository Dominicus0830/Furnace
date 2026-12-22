## 2026-12-22 NMS 패킷 ↔ 바이트 코덱 층 (packet-codec)

플러그인이 `GameProtocols…bind(…).codec()` 이나 패킷 클래스의 `STREAM_CODEC` 으로 NMS 패킷을 바이트로 쓰고 읽는다(AxGraves 의 AxAPI 등). 바이트는 바닐라 1.21.1 과 같다.

- **종류마다 길을 고르는 규칙**(`NmsPacketCodecs`): 패킷 클래스에 `STREAM_CODEC` 이 있으면 그것(껍데기에서는 Paper 몸통 그대로), 없으면 서버 코덱 다리(shim ↔ Furnace 패킷 ↔ 서버가 접속자와 주고받는 코덱). Paper 몸통이 돌 수 없는 종류는 생성기 표 `PacketShimGenerator.BRIDGED_CODECS` 가 `STREAM_CODEC` 상수에 다리를 넣는다. 어느 쪽이든 못 바꾸는 값은 까닭을 밝혀 던진다 — 틀린 바이트를 내지 않는다.
- 통로의 `PacketEncoder#encode`·`PacketDecoder#decode` 도 이 코덱으로 바이트를 쓰고 읽는다(ViaVersion 처럼 처리기를 직접 부르는 플러그인). 서버가 스스로 주고받는 패킷은 이 길을 지나지 않고, 단계 바꾸기(ProtocolSwapHandler)도 하지 않는다.
- 번호와 예외 문장은 `IdDispatchCodec`(바닐라와 같음)이 맡는다.
- **확인:** `PacketCodecShellTest`(껍데기 시험)가 바닐라 jar 가 쓴 본문 3,240개(182종)를 읽고 다시 써서 바이트를 견준다. AxGraves 는 `tools/plugin-compare/scenarios/axgraves.json` 으로 Paper 와 나란히: 죽기 → 무덤 우클릭 → 시프트 클릭 둘 → 무덤 사라짐 → 인벤토리에 아이템.
- **남은 것**(시험의 `GAPS` 에 까닭과 함께): `player_chat`·`disguised_chat`(ChatType.Bound·글 꾸밈 코덱이 빈 껍데기), 엔티티 데이터 속 진동 입자, 저장 범위를 벗어난 아이템 구성 요소 값(최대 묶음 0). `edit_book` 의 32자 넘는 제목 거절은 Paper 와 같다.
- 아이템에 붙은 구성 요소의 **순서**는 바닐라와 다를 수 있다. 서버 아이템이 넣은 순서를 기억하지 않는다(클라이언트는 이름표로 담아 뜻이 없다). 시험은 `ITEM_KINDS` 만 순서를 무시한다.
- 함정: 플러그인의 netty 처리기는 `packet.type()` 을 부른다. `Packet` 을 구현한 호환 클래스(`PipelineTap.Opaque`)에 `type()` 이 없으면 껍데기의 `Packet#type()` 이 추상으로 되돌아가지 못하고 던지는 몸통으로 남아, 그 처리기가 **모든** 패킷에서 실패한다. 손 `Packet` 인터페이스에 `default type()` 을 두는 것은 답이 아니다(`2026-12-22-plugin-item-mirror.md`). 구현 클래스에 `type()` 을 둔다.
- 함정(시험): 바닐라의 배열·목록 읽기는 남은 바이트를 보지 않고 적힌 길이만큼 자리를 잡는다. 무작위 바이트를 바닐라에 읽히면 몇 GB 를 잡고, 러너는 `ExitOnOutOfMemoryError` 라 시험 JVM 이 꺼져 "껍데기 시험 하나를 건너뜀"으로 보인다. `VanillaPacketProbe.Frame` 이 그런 길이를 미리 거절한다. 로컬 확인은 `JAVA_TOOL_OPTIONS=-XX:+ExitOnOutOfMemoryError` 로.
- 함정(시험): 바닐라는 태그를 못 읽을 때마다 오류 보고서를 만들며 컴퓨터 사양을 조사한다(`SystemReport`, 리눅스는 `lshw` 등). 무작위 조각 수천 개에 그러면 GitHub 기계에서 5분을 넘긴다. 시험의 바닐라 로더 앞자리에 조사하지 않는 `SystemReport` 를 둔다(36초 → 13초).
