# 블록 엔티티 필드 리다이렉트 9개 (2026-12-19)

- `=> server port write` 로 서버 블록 엔티티의 같은 이름 숫자·UUID 필드에 잇는다: 화로 cookSpeedMultiplier, 종 lastRingTimestamp, 명령 블록 powered, 비교기 output, 직소 placement/selectionPriority, 스컬크 감지기 lastVibrationFrequency, 표지판 playerWhoMayEdit, 구조 블록 powered.
- 필드 짝 증명기(FieldProof)가 쓰기 짝을 이름·인자 수로 맞추는데, 서버 블록 엔티티는 NBT 읽기를 `load(태그)` 한 곳에 둔다. Paper `loadAdditional(태그, 조회)` 를 그 짝으로 보도록 `pairName` 을 더했다. 이걸로 새로 증명된 것만 줄에 넣었다(못한 것은 serverTick·람다 등 짝 구조가 달라서 — 줄을 넣지 않음).
- 시험: `PortBridgeLevelTest.blockEntityFieldRedirectReadsAndWritesTheServerField`.
