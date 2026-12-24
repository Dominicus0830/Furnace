# 장면 대조(tools/scene-diff) 만들며 겪은 함정 (2026-12-24)

- `tick freeze` 중에도 **플레이어와 엔티티 추적기는 실제 시간대로 돈다**: 효과 남은 시간, 제자리 이동 패킷(`rel_entity_move` 0,0,0) 횟수가 흔들린다. 게임 시각(`time query gametime`)은 `tick step` 만큼만 는다.
- 콘솔에 답이 없는 명령이 있다(`tellraw`). 답 줄을 기다리는 도구는 짧은 상한이 필요하다.
- 바닐라 저장본의 `attributes`·`PlayerScores`·`Forced`·recipeBook 목록과 `multi_block_change` 기록 순서는 해시 순서다. 번호로 견주면 거짓 차이가 난다.
- TNT·블록 부수기 드롭과 폭발로 깨지는 블록은 레벨 난수라 바닐라끼리도 갈린다. 장면에는 흑요석 바닥·유리처럼 결과가 정해진 배치를 쓴다.
- Furnace 를 바닐라와 견줄 때는 `furnace.properties` 에 `config.preset=vanilla`(엔티티 활성 범위·밀기 상한 끔).
- 클라우드에서 Maven Central 429 는 구글 미러 init 스크립트를 `-I` 로 주면 지나간다(`furnace-build-env` 메모와 같음).
