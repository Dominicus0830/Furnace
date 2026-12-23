# 2026-12-23 발전 과제 비공개 메서드 (설계 player-advancements-internals 2장)

- 서버를 비추는 객체의 `asData`·`applyFrom`·`startProgress`·`load`·`markForVisibilityUpdate`·`updateTreeVisibility` 를 채웠다. 진행은 저장 파일 모양 JSON 으로 오간다.
- 함정: 서버를 비추는 `NmsAdvancementProgress` 는 코덱이 읽는 필드가 비어 있다. 코덱으로 그대로 쓰면 빈 진행이 나간다 → 공개 메서드로 읽는다.
- 남은 것: 생성자(스스로 든 객체). `AdvancementCommands$Action` 둘은 이미 추상 + 상수 하위 클래스로 만들어지고 있었다.
- 시험 서버는 데이터 팩을 안 읽는다. 과제 표가 필요하면 probe 에서 `DataPackManager.start(...)` 를 붙인다(`ServerResourcesProbe` 참고).
