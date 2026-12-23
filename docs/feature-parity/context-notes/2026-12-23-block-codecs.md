# 블록 코덱 (2026-12-23)

설계: `docs/compat/block-codecs-2026-12-23.md`.
- 가마솥 표는 `NmsCauldrons` 가 만들고, 처음 읽거나 쓸 때 Paper `bootStrap()` 을 한 번 부른다.
- 명세 값 줄을 가진 클래스는 정적 초기화가 값 줄로 바뀐다. `INTERACTIONS` 도 값 줄이 있어야 하고 표 줄보다 앞에 둔다.
- 남은 차이: 플러그인이 `CauldronInteraction.WATER.map().put(…)` 으로 더한 동작은 게임의 가마솥 클릭에 쓰이지 않는다(서버는 자기 표를 본다).
