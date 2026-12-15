# MapMeta·MapInitializeEvent·주민 소지품 (2026-12-15)

- MapMeta(CraftMetaMap)는 컴포넌트 패치만 읽는다. filled_map 의 기본 map_color(4603950)는 정한 값이 아니므로 `hasColor` 는 거짓 — `work.get(ItemComponents.MAP_COLOR)` 는 기본값을 돌려주니 쓰지 말고 `work.components()` 를 본다. 기본값과 같은 색을 직접 정해도 남도록 SNBT 로 둔다(`setComponent`).
- map_post_processing 은 서버가 문자열 `"scale"`/`"lock"` 으로 두고(카르토그래피 창), 바닐라 코덱은 저장 안 함(네트워크 전용). Paper 처럼 정하지 않음/확대/잠금 셋이고 `isScaling` 은 확대일 때만 참.
- MapInitializeEvent: 바닐라 `ServerLevel.getMapData`(디스크에서 처음 읽을 때)·`setMapData`(새 지도·잠근 복사본) 자리 = `MapStore.get` 첫 적재·`MapStore.put`. 서버 `MapInitializeEvent(mapId)` → 호환 다리가 `Bukkit.getMap(id)` 로 보기를 준다.
- 주민 소지품: `Entity.containerNow()` — 엔티티 대기열은 항상 다음 틱이라 `container()` 는 동기 읽기가 안 된다. 소유 스레드(빌림 포함)에서는 곧바로 끝난 Future, 아니면 대기열. Bukkit `getInventory()` 의 유형은 CHEST, 주인·위치는 그 엔티티.
