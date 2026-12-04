# T-263 — 상태 정의 짓기 관용구와 정답기 (2026-12-04)

## 한 일

- 손 shim `StateDefinition.Builder`: 생성자·`add(Property...)` 와 바닐라의 속성 검사(이름이 `^[a-z0-9_]+$` 인가, 가능한 값이 둘 이상인가,
  값 이름 꼴, 중복)를 예외 종류·문구(문자열 이어 붙이기 상수까지 javap 로 대조)까지 같게 이식했다. 속성 지도는 바닐라처럼 `HashMap`
  (돌기 순서가 같다). `create` 는 아직 없다(합치기가 던지는 몸통을 붙인다).
- 관용구 `block-state-define(P1, …, Pn)`(`NmsBlockStateIdioms`, n = 1…8 겹침, `pure`): `builder.add(P1…Pn)`.
- 추론기 `LinkInfer.stateDefinition`: 인스턴스 `createBlockStateDefinition(StateDefinition$Builder)V` 몸통이 정확히
  `aload1; n; anewarray Property; (dup; i; getstatic P; aastore)×n; invokevirtual Builder.add; pop; return` 일 때만. 속성 값은 블록 상태 관용구와
  같은 별칭 규칙(`BlockStateProperties.X`). Paper 몸통도 같은 후보를 내야 한다.
- 정답기 `StateDefinitionOracleTest`(fullShellsTest): 줄마다 그 선언에 닿는 블록 **모두**에서 새 짓는 이를 넘겨 부르고, 짓는 이의 속성 지도
  (돌기 순서·열쇠·속성 클래스·이름·값 클래스·가능한 값 이름)와 같은 짓는 이에 두 번째로 부른 결과(중복 예외 문구)를 바닐라와 견준다.
  탐침 몸통은 S4 의 `VanillaBlockProbe`/`ShimBlockProbe` 에 글자 그대로 같게 더했다(`define`·`instances`).

## 측정

- 바닐라 `createBlockStateDefinition` 144개, 모두 껍데기(던짐). 그중 이 꼴 129, 채택 128(속성 필드 값을 못 정한 것 1 — 피스톤 이동 블록).
  나머지는 `super.createBlockStateDefinition` 을 먼저 부르거나, `add` 를 사슬로 여러 번 부르거나, 반복문으로 속성을 더한다(이 관용구 밖).
- 정답기: 128줄 모두 증명, 받는 블록 676, 다름 0. 카나리(검토 권고로 강화): 줄 A 의 받는 블록에서 shim 관용구 몸통을 직접 부른다 —
  A 의 값이면 바닐라 A 와 같고(되짚기 128 모두 통과), 이웃한 줄 B 의 값이면(바닐라 A·B 가 갈릴 때) 달라야 한다 — 122 모두 잡음.

## 함정

- **super 로만 닿는 선언**: `AbstractSkullBlock` 의 선언은 등록된 블록 어디서도 가상 호출로 닿지 않는다(하위 클래스가 덮어쓰고 `super` 로 부른다).
  탐침이 `Method.invoke`(가상 호출)를 쓰면 하위 클래스 몸통을 재게 되므로, `MethodHandles.privateLookupIn(..).unreflectSpecial` 로 선언 그대로 부른다.
  가상 호출로 닿는 블록이 없을 때만 소유 클래스의 인스턴스 블록 모두를 받는 쪽으로 쓴다.
- S4 정답기(`BlockStateOracleTest`)의 줄 고르기가 `@idiom(block-state-` 접두라 새 관용구 줄까지 집어 상태 인자로 부르려 했다 —
  관용구 이름으로 거르게 했다(`block-state-define` 은 이 정답기만).
- 유체의 `createFluidStateDefinition` 도 같은 꼴이지만 받는 쪽이 블록 등록이 아니어서 이번 정답기로 증명할 수 없다 — 추론기가 이름으로 뺀다.
