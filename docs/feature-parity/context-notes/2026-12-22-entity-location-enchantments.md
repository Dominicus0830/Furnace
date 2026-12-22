# 위치 마법 부여 (2026-12-22)

- 바닐라 `collectEquipmentChanges` 는 `stopLocationBasedEffects`·`runLocationChangedEffects` 를 `ItemStack.forEachModifier` 의 소비자 안에서 부른다. 그래서 장비 하나가 바뀔 때
  부르는 횟수가 그 장비의 속성 수정자 수다. 수정자가 없는 부츠(`attribute_modifiers=[]`)는 갈아 신어도 켜지지도 꺼지지도 않는다.
- `runIterationOnEquipment` 는 이미 `matchingSlot` 으로 거른다. `Enchantment.runLocationChangedEffects` 안의 "칸이 안 맞으면 끄기" 갈래는 이 길로는 안 탄다.
- Paper 몸통은 맵에 빈 집합을 먼저 넣고 나중에 그 집합에 더한다. 서버에 바로 쓰는 맵 보기를 주면 뒤의 더하기를 놓친다. 진짜 맵을 주고, 부를 때마다 서버 상태로 맞추는 쪽이 맞다.
