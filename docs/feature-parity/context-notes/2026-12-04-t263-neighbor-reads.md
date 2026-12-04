# T-263 — 가짜 월드 넓히기와 이웃 블록 읽기 관용구 (2026-12-04)

## 한 일

- O2 탐침의 중립 지도를 여섯 판으로 넓혔다(`WORLDS`, 두 탐침 같은 글). 판마다 {아래, 위, 북, 남, 동, 서}의 블록(기본 상태), 그 자리는 받은 상태, 나머지 공기:
  0 돌/공기/옆 공기(첫판과 같음) · 1 공기/공기/옆 공기 · 2 물/돌/옆 유리 · 3 흙/물/옆 참나무 울타리 · 4 모래/흙/옆 돌 · 5 공기/공기/북만 돌.
  판 5 는 검토에서 더했다: 앞 다섯 판은 옆 넷이 같아 방향 속성으로 옆을 고르는 몸통(`block-back-solid`)이 방향을 틀려도 답이 같다.
  확인: shim 관용구에서 `getOpposite()` 를 빼면 판 5 로 2줄이 다름으로 잡힌다(91 중 89 증명, 시험 실패).
  지도 Proxy 를 받는 멤버(인자에 `net.minecraft` 인터페이스가 있는 것)만 판마다 부르고 입력 열쇠에 `@w판` 을 붙인다.
  되짚기(`neutralCheck`)와 정답기의 기대 글(`NEUTRAL_CHECK`)을 함께 넓혔다(그 자리·아래·위·북·남·동·서·두 칸 위, 아래 유체가 빈가, 지도 밖 던짐).
- 관용구(`NmsBlockStateIdioms`, `read=any`): `block-neighbor-solid(D)`·`block-neighbor-air(D)`·`block-neighbor-fluid-empty(D)`·`block-back-solid(P)`.
  추론기 `LinkInfer.blockNeighbor`: boolean 반환, 인자가 읽기(BlockGetter·LevelReader·LevelAccessor)·BlockPos·BlockState 하나씩뿐, 몸통이 javac 꼴 그대로
  (`pos.below()|above()` → `Direction.DOWN|UP`). 검사 `read=any` — 넘어온 읽기 인자(서버 월드 등)가 스스로 규칙을 지킨다.

## 측정

- 아직 던지는 블록 멤버 중 짧은 몸통이 이웃을 읽는 것 68(꼴 여럿), 이 관용구 꼴 15 → 13 채택(공기 6·고체 4·유체 1·방향 뒤 2).
- `BlockStateOracleTest` 91줄 모두 증명(상태 42 + 모양 표 찾기 18 + 상수 모양 18 + 이웃 읽기 13), 입력 413,048(여섯 판), 다름 0, 지도 밖 0, 카나리 61.

## 함정 — 태그

- `level.getBlockState(pos.below()).is(BlockTags.X)` 꼴(대나무 2)을 처음엔 이었는데 정답기가 다름을 잡았다(판 3 흙 위: 바닐라 거짓, shim 참).
  정답기의 바닐라 쪽은 `Bootstrap.bootStrap()` 만 해서 **태그가 묶이지 않는다**(태그는 데이터 팩을 실을 때 묶인다) — 바닐라 답이 늘 거짓이라 견줄 수 없다.
  그래서 태그 꼴은 잇지 않는다(추론기 주석). 잇으려면 정답기 바닐라 쪽에 바닐라 데이터 팩 태그를 싣는 일이 먼저다.
- 다른 남은 이웃 읽기 꼴: `isFaceSturdy`(모양·지지 판정), 위로 몇 칸 세기(반복), 다른 메서드로 넘기기(`canSurviveOn` 등), `Level`(클래스 — Proxy 불가) 인자.
