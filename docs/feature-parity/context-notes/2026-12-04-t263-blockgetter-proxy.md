# T-263 — BlockGetter 중립 지도 Proxy 와 모양 표 찾기 (2026-12-04)

## 한 일

- O2 정답기 탐침(`VanillaBlockProbe`/`ShimBlockProbe`, 같은 글)의 상태가 아닌 참조 인자: 블록 위치는 고정 위치 `(0, 64, 0)`,
  `net.minecraft` 인터페이스는 두 쪽이 같은 중립 지도를 보는 `java.lang.reflect.Proxy`, 그 밖은 null(전과 같음).
  - 지도: 그 자리는 받은 상태, 바로 아래는 돌, 나머지 공기. 답하는 것: `getBlockState(pos)`, `getFluidState(pos)`(그 상태의 유체).
  - 기본(default) 메서드는 그 인터페이스 몸통 그대로(`InvocationHandler.invokeDefault`) — 결국 모형 메서드나 던짐으로 간다.
  - 그 밖 메서드는 곧바로 `Unmodeled` 를 던진다(기본값으로 답하지 않음, 설계 3.3). 결과는 `UNMODELED:인터페이스.메서드` 로 적고,
    그런 입력이 하나라도 있으면 그 멤버는 "증명 없음"(지도 밖 읽음)이다.
  - 정답기가 Proxy 자체를 되짚는다(`neutralCheck`: 세 자리 상태·유체·지도 밖 메서드 던짐이 정해진 글과 같고 두 쪽이 같음).
- 모양 답(`VoxelShape`)은 상자 좌표로 견준다 — 바닐라 `toAabbs()`, shim `furnaceBoxes()`(이 읽기만 탐침의 같은 글 부분 밖에 둔다).
- 관용구 `block-shape-map(F, P)`·`block-shape-array(F, P)`·`block-shape-pick(P, A, B)`(`NmsBlockStateIdioms`, `pure`) + 추론기
  `LinkInfer.blockShape`: VoxelShape 반환, 유일한 BlockState 인자, javac 꼴 그대로(지도 7명령·배열 8명령·고르기 10명령, goto 꼴과 두 반환 꼴).
  필드는 S5 모양 정적 표 — 연결 줄에는 공개면 이름, 아니면 `#지문`.

## 측정

- 아직 던지는 블록 멤버 중 `BlockGetter` 류·`Level`·`CollisionContext` 인자가 있고 몸통이 20명령 이하인 것 648(꼴 528가지), 그중 모양 반환 106.
- 모양 표 찾기 후보 19, 채택 18(지도 8·배열 7·고르기 3). 못 한 1: 벽 횃불(Paper 가 정적 초기화를 바꿔 모양 표를 안 채움 → 빌드 검사가 "값 없는 정적 필드"로 거름).
- `BlockStateOracleTest`: 60줄 모두 증명(상태 42 + 모양 18), 입력 172,490, 다름 0, 지도 밖 0, 틀린 연결 카나리 37 모두 잡음.

## 검토 권고(반영)

- 모양 답은 상자 좌표로만 견준다 — 상자가 같아도 객체가 같은지(바닐라의 별칭)는 보지 않는다. 모양 객체 같음은 S5 정답기(`ShapeTableOracleTest`)가
  모양 정적 표 전부를 객체 번호까지 견주는 것에 기댄다(관용구는 그 표의 값을 그대로 돌려줄 뿐 새 모양을 만들지 않는다).
- 중립 지도를 넓히면(자리 값·답하는 메서드) `neutralCheck` 의 되짚기 기대 글도 함께 넓힌다 — 그래야 넓힌 모형이 두 쪽에서 정해진 대로 답하는지 확인된다.
- 고르기 관용구의 두 꼴(goto 꼴·두 반환 꼴)을 추론기 단위 시험이 모두 본다.

## 남은 것

- `Shapes.empty()`/`Shapes.block()` 를 그대로 돌려주는 몸통(18): 답이 상태로 갈리지 않아 O2 의 "서로 다른 답 둘 이상" 증명 규칙 밖 — 상수 채움(G0)으로 다룰 일.
- 인스턴스 지도 필드(`this.shapes.get(state)` — 생성자에서 채움), 방향 switch 표(`$SwitchMap`), 오프셋 이동(`getOffset` → `move`), 지도를 읽는 몸통(아래 블록 검사 등)은 관용구 밖.
  지도를 읽는 몸통의 관용구를 만들면 중립 지도의 자리 값을 넓혀야 한다(지금은 아래만 돌).
