# 마법 부여 효과(effects) shim (2026-12-05)

- 손 `Enchantment#effects()` 는 서버 정의 JSON(`gameRegistries().definitionJson("minecraft:enchantment", id)`)의 `"effects"`(없으면 `{}`)를
  NBT 값으로 바꿔 Paper 몸통 `EnchantmentEffectComponents.CODEC` 으로 읽는다. 처음 읽을 때 한 번 짓고 둔다.
  - 이 코덱은 인터페이스 정적 필드라 `ref` 틀로 이름을 못 쓴다(생성기 오류 "ref interface fields are not supported") →
    `NmsEnchantments.effectsCodec()` 가 반사로 한 번 읽는다.
  - JSON→NBT: 숫자는 `NbtOps.createNumeric`(DoubleTag). 바닐라 코덱은 Number 로 읽으므로 int·float 칸도 같은 값.
- 효과 안의 `minecraft:game_event` 같은 내장 레지스트리는 `RegistryAccess.SERVER` 의 16개 목록에 없었다 →
  `NmsRegistryAccess` 가 모르는 키를 `BuiltInRegistries` 정적 필드 전부에서 찾는다(`registries()` 흐름은 그대로 16개).
- 옵션 없는 입자 종류(`SimpleParticleType`)의 코덱을 바닐라처럼 단위 코덱으로(soul_speed·wind_burst 가 입자 칸을 쓴다).
  맵 코덱은 처음 쓸 때 짓는다 — 일반 시험 classpath 의 DFU 대역은 `MapCodec.unit` 이 던지므로 생성자에서 지으면 입자 상수가 초기화 실패.
  옵션 있는 입자(먼지·블록 등) 코덱은 아직 없음.
- 정답기 `EnchantmentOracleTest`: 바닐라 jar 내장 팩 JSON 과 shim 효과 지도를 같은 코덱으로 JSON 에 다시 쓴 값을 견준다(숫자는 값으로, 키 순서 무관).
  42/42 같음.
