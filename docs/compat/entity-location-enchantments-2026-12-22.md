# 위치에 따라 켜지는 마법 부여 (2026-12-22, 엔티티·레벨 열넷째 묶음)

영혼 가속과 차가운 걸음은 엔티티가 다른 블록 칸으로 옮길 때 켜지고 꺼진다. 바닐라는 모든 생물에 돌리는데 서버는 플레이어에게만 돌렸다.

## 서버

- 규칙은 `LocationEffects` 하나로 모았다. 플레이어(`PlayerLocationEffects`)와 몹(`LivingEntity`)은 값이 있는 곳만 이어 준다.
- 도는 때는 바닐라처럼 셋이다.

| 때 | 바닐라 자리 | 전에는 |
|---|---|---|
| 블록 칸이 바뀜 | `LivingEntity.baseTick` | 플레이어만 |
| 떨어진 뒤 땅에 닿음 | `LivingEntity.checkFallDamage` | 없음(플레이어도) |
| 부츠가 바뀜 | `collectEquipmentChanges` | 플레이어만, 한 번 |

- 부츠가 바뀔 때는 그 부츠의 속성 수정자 수만큼 돈다(다이아몬드 2번, 네더라이트 3번). 바닐라가 수정자마다 부르기 때문이다. 돌 때마다 레벨 난수를 하나 쓰므로 횟수도 맞춘다.
- 영혼 가속의 소울 입자와 소리(`tickEffects`)도 몹에게 돌린다.
- 차가운 걸음의 피해 면역(`damage_immunity`, `#burn_from_stepping`: 마그마 블록·모닥불)도 바닐라 자리인 `isInvulnerableTo` 에서 플레이어와 몹 모두에게 본다.
- 켜져 있는지는 따로 기억하지 않고 수정자(`minecraft:enchantment.soul_speed/feet`)가 달려 있는지로 안다. 플러그인이 Paper 코드로 켜거나 꺼도 서버와 어긋나지 않는다.

## 플러그인이 보는 쪽

- `LivingEntity#activeLocationDependentEnchantments()`: 엔티티 객체가 드는 맵 하나다. 부를 때마다 서버가 켜 둔 효과로 맞춘다(`NmsLocationEnchantments`).
- `EnchantmentHelper` 와 `Enchantment` 의 켜기·끄기 메서드는 Paper 몸통이 그대로 돈다.
- 부츠를 닳게 하는 효과와 얼리는 효과는 꺼질 때 하는 일이 없다. 플러그인이 맵에 직접 넣어도 다음에 부를 때 서버 상태로 돌아간다.

## 남은 것

- 데이터 팩이 새로 만든 위치 효과는 서버가 돌리지 않는다(플레이어도 전부터 같다). 플러그인이 직접 돌리면 맵에는 남는다.
