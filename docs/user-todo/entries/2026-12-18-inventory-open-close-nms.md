# NMS 창 닫기·열기 이벤트 (2026-12-18)

코디네이터 확정(도미니코 위임). 설계 `docs/feature-parity/inventory-open-close-nms-2026-12-18.md`.

- 플러그인이 NMS 로 부른 창 닫기(`handleInventoryCloseEvent`·`closeContainer(까닭)`·`handleContainerClose`)의 닫기 이벤트는 서버가 스스로 닫을 때와 같은 이벤트로 낸다 → Furnace 처리기와 Bukkit 처리기가 모두 본다(Paper 와 같은 관측).
- `doCloseContainer` 는 이제 이벤트를 내지 않는다(Paper 와 같다). 전에는 AnvilGUI 같은 플러그인이 닫을 때 닫기 이벤트가 두 번 났다.
- 블록 상자 창을 다른 region 의 틱 스레드에서 닫으면 기다리지 않고 그 region 에 넘긴다(교착 대신 실패하지 않는 쪽). 이때만 닫은 직후 읽은 열린 창이 잠깐 옛 창일 수 있다.
- "이벤트만" 내고 아직 안 닫은 사이에는 플러그인 메뉴의 보는 사람 목록에 그 사람이 남는다(Paper 는 이벤트 때 뺀다). 세션을 먼저 끊으면 아직 열린 창의 클릭이 끊기기 때문.
- 상자·화로 같은 블록 용기, 상자 배·수레, 말 인벤토리를 열 때도 이제 `InventoryOpenEvent` 가 난다(전에는 안 났다 — Paper 는 낸다). 취소하면 창이 열리지 않는다.
- Paper 의 `InventoryOpenEvent.titleOverride` 로 정한 제목이 열기 화면 제목에 쓰인다(말 인벤토리 제외 — Paper 와 같다).
