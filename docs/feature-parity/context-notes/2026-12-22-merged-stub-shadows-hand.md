# 합친 던지는 몸통이 손 하위의 몸통을 가린 고장 (2026-12-22)

- 증상: 기준 45e94f26b 에서 FastAsyncWorldEdit 2.16.3 의 `//set`·`//paste` 가 아무것도 안 바꿈. `CraftBlockData#getAsString()` 호출이 `UnsupportedNmsCall`.
- 원인: `ShellMerge` 가 "추상 선언만 물려받으면 몸통이 없는 것"으로 보게 된 뒤, 손 하위(`CompatBlockData`)가 몸통을 가진 `CraftBlockData` 에도 던지는 몸통을 덧붙였다.
  로더는 그 이름의 호출을 "없음"으로 보고 덫으로 바꾼다 — 가상 호출이면 하위 몸통이 돌았을 자리다.
- 고침: 객체가 되는 손 하위가 모두 몸통을 가지면 덧붙이지 않는다(`handSubtypesImplement`). 막는 시험: `ShellMergeTest`(가짜 표), `FullShellsShadowTest`(실제 표, vanilla-gates).
- 러너 대조는 손 shim 의 값을 견주므로 "플러그인이 그 호출에 닿는가"는 못 잡았다. 껍데기 합치기를 바꾸면 `FullShellsShadowTest` 를 함께 돌린다.
