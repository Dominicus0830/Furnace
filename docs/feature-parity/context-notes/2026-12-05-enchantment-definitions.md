# 마법 부여 정의를 서버 데이터 팩 정의에 잇기 (2026-12-05)

## 무엇
- API `GameRegistries.enchantment(key)`: 서버의 `minecraft:enchantment` 정의(바닐라 내장 팩·데이터 팩·플러그인)를 효과 빼고 `EnchantmentDefinition` 으로 준다.
  서버는 `DynamicRegistries` 의 JSON 을 `GameRegistryHooks.enchantmentDefinition` 으로 읽는다(`enchantmentJson` 의 반대).
- NMS 손 `Enchantment`: 이름만 든 객체가 처음 읽힐 때 서버 정의로 바닐라 꼴 `description()`·`definition()`·`exclusiveSet()` 을 짓는다
  (`EnchantmentDefinition`·`Cost` 는 손 중첩 레코드, 장비 칸 묶음은 `ref EquipmentSlotGroup`). 몸통 복사가 이 접근자를 불러
  getMaxLevel·getMinCost·getMaxCost·getWeight·getAnvilCost·canEnchant·isSupportedItem·isPrimaryItem·areCompatible·getFullname·matchingSlot 등을 Paper 몸통으로 채운다.
- `NmsEnchantments`: 마법 부여 레지스트리 shim(서버가 클라에 보내는 순서). `ItemEnchantments` 손잡이도 이 레지스트리의 것 — 바닐라처럼 같은 이름이면 같은 손잡이.
  `RegistryAccess.SERVER` 에도 보인다. `Registries.ENCHANTMENT` 는 `ResourceKey<Registry<Enchantment>>`.
- Bukkit `Enchantment`: getMaxLevel·getStartLevel·canEnchantItem 이 던지던 것을 서버 정의로(Paper CraftEnchantment 가 NMS 정의에서 읽는 것과 같은 값),
  conflictsWith·isTreasure·isCursed·getWeight·getAnvilCost·getMin/MaxModifiedCost 더함. 파일은 `tools/compat/gen-bukkit-registries.py` 가 만든다(둘 다 고침).

## 정답기
- `o3/EnchantmentOracleTest`(full-shells): 정답은 바닐라 서버 jar 의 내장 데이터 팩(`data/minecraft/enchantment/*.json`, 아이템·마법 부여 태그).
  shim 쪽은 같은 `data/` 를 바닐라 뿌리로 `DataPackManager.start` 한 서버에서 NMS(손 접근자 + Paper 몸통)·Bukkit 값을 읽는다.
  견주는 것: 최대 레벨·최소 레벨·무게·모루 비용·레벨별 최소/최대 비용·칸·붙는/앞 아이템 묶음 꼴·함께 못 붙는 묶음 꼴·설명 JSON,
  표본 아이템 23개의 isSupportedItem/isPrimaryItem(Bukkit canEnchantItem), 42×42 areCompatible(Bukkit conflictsWith), treasure·curse 태그.
- 결과: 마법 부여 42개 NMS 42 같음·Bukkit 42 같음·다름 0. 몸통 복사 메서드 +307(17,321 → 17,628, PR 805 머리 기준).

## 함정
- FurnaceTestServer 는 데이터 팩을 시작하지 않는다 → `DynamicRegistries.current()` 가 null 이라 정의가 없다. 정답기 탐침이 직접 `DataPackManager.start` 한다.
- 손 클래스의 안쪽 형식은 ref 로 적을 수 없다(바깥이 생성 shim·조각일 때만) → 바닐라 꼴 손 중첩 레코드로 선언.
- 효과(effects)는 아직 — 서버가 효과를 바닐라 코덱 꼴로 주지 않는다(modify*·doPostAttack 등은 여전히 막힘).
