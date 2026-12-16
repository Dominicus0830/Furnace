# 레벨 shim 2차 — RandomState 를 Paper 몸통 통째로 (2026-12-16)

설계: `docs/compat/level-shim-roots-design-2026-12-16.md` 3.2(처음 안 "서버 라우터 어댑터"를 접은 까닭 포함). Paper 1.21.1-133 바이트코드로 확인.

- **막힌 곳은 칸뿐이었다:** 껍데기 보고서(`build/full-shells/body-copies*.tsv`)에서 `NoiseData`·`NoiseRouterData`·`NoiseGeneratorSettings` 부트스트랩, `NormalNoise`·`Climate$Sampler`·밀도 함수가
  이미 복사돼 있었고 `RandomState` 생성자·`NoiseWiringHelper` 만 "필드 없음"으로 막혀 있었다 → 손 shim 에 Paper 칸 9개(이름·서술자 같게)만 두면 껍데기가 몸통을 옮겨 온다.
  어댑터를 새로 쓰기 전에 그 클래스 주변이 껍데기에서 얼마나 사는지부터 볼 것.
- **바닐라와 같은 길:** Paper `ChunkMap` 생성자 = `CustomChunkGenerator` 면 delegate, 노이즈 생성기면 그 설정, 아니면 `NoiseGeneratorSettings.dummy()` + `Registries.NOISE` 조회기 + 시드로
  `RandomState.create`. Furnace 는 `ScratchWorlds#noiseSettings(월드)`(노이즈 생성기만, 평지 null)로 같은 선택.
- **설정 값은 부트스트랩 코드로:** `RegistrySetBuilder#build` 는 껍데기에서 막혀 있다(`Holder$Reference` 생성자 — 손 Holder 가 이긴다). 그래서 `NmsNoiseData` 가 작은 `BootstrapContext`
  구현으로 노이즈 → 밀도 함수 → 노이즈 설정 차례로 돌린다(뒤가 앞을 찾을 뿐 앞으로 찾는 참조 없음 — 바로 묶인 손 `Holder.Reference` 로 충분).
- **손 컴파일 틀에 없는 Paper 정적 메서드 부르기:** `RandomState.create` 는 손 소스에 없어 컴파일 때 못 부른다 → `MethodHandles.publicLookup().findStatic` 로 찾고, 없으면(일반 시험) 월드 손잡이만.
  `ref` 레코드(`NoiseRouter`·`Climate$Sampler`·`NoiseGeneratorSettings`)는 성분 형식(`DensityFunction`·`NoiseSettings`·`SurfaceRules$RuleSource`)도 ref 로 적어야 `shimLock` 이 통과.
- **대조(full-shells `RandomStateShellTest`):** 오버월드(살아 있는 월드)·네더·엔드(legacy 난수, 서버 생성기를 따로 만듦)에서 칸 160개마다 라우터 15칸 `compute`·기후 6값·광석/대수층 난수가
  서버 생성기와 비트까지 같다. dummy(평지)는 기후 0. 탐침에서 Paper 멤버를 리플렉션으로 부를 때 공개 아닌 클래스에 선언된 공개 메서드는 `setAccessible` 필요.
- 측정(클라우드 재현, T-263, 1차 PR 918 위): 살아 있음 46,703 → 46,852, 던짐 8,439 → 8,311(−128). 안정 기준 37,072 → 37,201.
