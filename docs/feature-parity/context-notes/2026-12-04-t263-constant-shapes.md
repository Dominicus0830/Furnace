# T-263 — 상수 모양 관용구와 O2 상수 증명 규칙 (2026-12-04)

## 한 일

- 관용구 `block-shape-empty`·`block-shape-full`(`NmsBlockStateIdioms`, `pure`): `return Shapes.empty()` · `return Shapes.block()` — 그 객체 그대로.
  추론기 `LinkInfer.blockShape` 가 VoxelShape 반환·유일한 BlockState 인자·몸통이 정확히 `invokestatic Shapes.empty|block; areturn` 일 때만 낸다.
- O2 상수 규칙(`BlockStateOracleTest.CONSTANTS`): 상수 관용구 줄은 "서로 다른 답 둘 이상" 대신, 모든 입력에서 두 쪽 답이 그 상수 객체 하나뿐이면 증명.
  탐침의 모양 정준 글이 `Shapes.empty()/block()` 와 **같은 객체**인지 먼저 본다(`shape:EMPTY`/`shape:BLOCK`, 아니면 상자 좌표).
  구분력은 다른 증명된 줄과 섞인 틀린 연결 카나리로 본다(빈 모양 ↔ 꽉 찬 블록 ↔ 모양 표 찾기).

## 측정

- 채택 18(빈 모양 12·꽉 찬 블록 6), 상수 규칙으로 18 모두 증명. `BlockStateOracleTest` 78줄 모두 증명(입력 203,120, 다름 0, 카나리 54).

## 함정

- 상수 줄에는 기반 클래스 `BlockBehaviour` 의 기본 몸통(`getShape`·`getInteractionShape` 등)이 들어와, 탐침의 메서드 찾기(`getDeclaredMethods`)가
  shim `BlockBehaviour` 에 합친 Paper 멤버의 형식(`com.mojang.serialization…` 등 시험 로더에 없는 라이브러리)을 풀다 `NoClassDefFoundError` 로 실패했다.
  탐침의 찾기를 메서드 핸들(`privateLookupIn` → `findStatic`/`findVirtual` → `revealDirect` 로 선언 클래스)로 바꿔 그 멤버 하나만 찾는다(두 탐침 같은 글).
  `findStatic` 은 정적이 아닌 메서드에 `IllegalAccessException` 을 던지니 그것도 잡아 `findVirtual` 로 넘어가야 한다.
