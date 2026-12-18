# 누락 Paper 이벤트 클래스 복사 1단계 (2026-12-18)

목록 `furnace/research-2026-12-18/missing-paper-events.txt` 65개 중 **56개**를 Paper API 1.21.1 소스(repo.papermc.io paper-api -128 sources jar)에서 그대로 복사했다(jspecify 표지만 jetbrains 로).
`PaperServerListPingEvent` 가 기대는 `StatusClient`·`NetworkClient`·`TransformingRandomAccessList` 도 함께 복사했다(그래서 PaperServerListPingEvent 도 들어감).
이 단계는 클래스 모양만이다 — 플러그인 Listener 가 `NoClassDefFoundError` 없이 등록된다. 서버가 부르는 다리는 다음 PR 들.

## 선행 형식이 없어 뺀 7개 (빠진 형식이 생기면 그때 복사)
- PlayerEditBookEvent — `BookMeta` 없음
- SmithItemEvent — `SmithingInventory` 없음
- CartographyItemEvent·PlayerLoomPatternSelectEvent·PlayerStonecutterRecipeSelectEvent — `CartographyInventory`·`LoomInventory`·`StonecutterInventory` 없음
- AsyncStructureGenerateEvent — `BlockTransformer`·`EntityTransformer` 없음
- EntityDamageByBlockEvent — `EntityDamageEvent` 손 클래스에 DamageSource 생성자 없음
