# 속성 모음·효과 섞기·끈 정보 (2026-12-22, 엔티티·레벨 열두째 묶음)

## 속성

- `LivingEntity#getAttributes()` 는 지금처럼 서버 속성을 보는 보기다. 아직 월드에 없는 엔티티에서도 된다.
- `getAttributesToSync()`·`getAttributesToUpdate()` 는 서버가 든 대기 목록의 보기다. 비우거나 더하고 빼면 서버에 닿는다. 서버는 틱마다 이 목록을 비운다.
- `AttributeInstance#setDirty()` 는 값이 그대로여도 서버 속성을 바뀐 것으로 친다.
- `new AttributeMap(AttributeSupplier)` 는 엔티티와 이어지지 않은 모음이다. 바닐라처럼 처음 물은 속성만 만들고, 만든 것만 저장한다.
- `AttributeSupplier` 는 바닐라와 같은 모양(속성 → 값)으로 바꿨다. 전에는 이름 → 숫자 표였다. 두 생성자의 지워진 형이 같아서, `AttributeSupplier.Builder` 로
  만든 묶음과 `DefaultAttributes` 가 만들 때는 조용하고 읽을 때 "Can't find attribute" 를 던졌다.
- 서버: 흡수 상한(`max_absorption`)이 내려가면 다음 틱에 지금 흡수량도 자른다(바닐라 `onAttributeUpdated`). 몹에서 빠져 있었다.

## 효과

- `MobEffectInstance` 에 섞기 상태(`BlendState`)를 넣었다. 서버에서는 어둠 효과만 값이 있다(22틱). 서버 엔티티에서 읽어 온 효과는 사본이라 처음 상태다.
- 복사 생성자는 숨은 효과를 옮기지 않는다(바닐라 `setDetailsFrom`). 전에는 옮겼다.
- `LivingEntity#forceAddEffect` 는 서버가 한다. 견주지 않고 갈아 끼우고 이벤트는 없다. 접속한 플레이어는 던진다(바닐라 서버도 부르지 않는 클라이언트용 메서드다).
- `getActiveEffectsMap()` 은 사본이라 이제 바꿀 수 없는 맵이다. 전에는 넣은 효과가 조용히 버려졌다.

## 끈

`Mob.leashData`·`Boat.leashData` 는 `NmsLeashes` 가 준다. 끈이 있으면 그 엔티티의 서버 끈에 묶인 `LeashData` 객체 하나, 없으면 null 이다.

| 하는 일 | 결과 |
|---|---|
| `leashHolder`·`delayedLeashInfo` 읽고 쓰기 | 서버의 붙잡은 쪽·못 이은 끈. 필드 대입만 하고 알림은 없다 |
| `setLeashData(객체)` | 값을 서버에 쓰고 그 객체를 묶는다. 다음 `getLeashData()` 는 같은 객체다 |
| `setLeashData(null)`·`dropLeash` | 떼어 낸 객체는 마지막 값을 제 필드에 남긴다 |
| 월드 밖 엔티티를 매기 | 객체가 들고 있다가 월드에 들어간 직후 서버가 잇고 알린다 |

- 묶음 표의 값은 엔티티를 약하게 쥔다. 엔티티가 그 객체를 들기 때문에 세게 쥐면 둘 다 영영 안 버려진다.
- **`Entity.pluginRemoved`:** 플러그인이 `Entity#remove` 로 지운 엔티티에 맨 끈은 저장하지 않고, 끊길 때 끈 아이템도 떨구지 않는다(Paper). 서버에 빠져 있던 동작이다.

### 끈 이벤트

Furnace API 는 `EntityUnleashEvent`(플레이어가 풀면 `player()` 가 있다)와 `PlayerLeashEntityEvent` 둘이다. Bukkit 쪽은 플레이어가 풀 때만
`PlayerUnleashEntityEvent` 로 바꿔 한 번만 부른다(Bukkit 에서 앞의 것의 하위 클래스이고 처리기 목록이 같다).

| 자리 | 이벤트 | 끈 떨굼 | 취소하면 |
|---|---|---|---|
| 끈 아이템으로 매기 | `PlayerLeashEntityEvent`, 붙잡는 쪽은 플레이어 | | 매지 않고 클라이언트의 끈과 창을 되돌린 뒤 보통 상호작용으로 넘어간다 |
| 내가 맨 끈 풀기 | `PLAYER_UNLEASH`, 플레이어 있음 | 크리에이티브면 안 함 | 그대로 두고 클라이언트의 끈을 되돌린 뒤 보통 상호작용으로 넘어간다 |
| 울타리에 묶기 | 매듭의 `HangingPlaceEvent`(면 `SELF`), 이어서 몹마다 `PlayerLeashEntityEvent` | | 매듭 취소: 매듭을 없애고 끝(있던 매듭도). 몹 취소: 그 몹만 빼고, 하나도 안 남으면 매듭을 없앤다 |
| 매듭 누르기, 내가 끄는 몹 있음 | 몹마다 `PlayerLeashEntityEvent` | | 그 몹은 그대로. "맸다"로 쳐서 매듭이 남는다 |
| 매듭 누르기, 없음 | 매인 몹마다 `PLAYER_UNLEASH`, 플레이어 있음 | 크리에이티브면 안 함 | 그 몹과 매듭이 남는다 |
| 10칸 넘게 멀어짐 | `DISTANCE` | 함 | 안 끊긴다. 앉지 않은 몹의 이동 목표는 취소해도 꺼진다 |
| 탈것에 탐 | `UNKNOWN` | 함 | 타고, 끈도 그대로 |
| 붙잡은 쪽이 없어짐 | `HOLDER_GONE` | 플러그인이 지운 것이면 안 함 | 그래도 풀린다 |
| 묶인 몹이 죽음 | `PLAYER_UNLEASH`, 플레이어 없음 | 함 | 그래도 풀린다 |
| 다른 차원으로 옮김 | `UNKNOWN` | 안 함 | 그래도 풀린다 |

매듭을 누를 때 크리에이티브가 아니어도 매인 몹을 그 자리에서 푸는 것은 Paper 의 동작이다(바닐라는 매듭만 없애고 다음 틱에 끈이 끊긴다).
상인이 떠날 때의 라마, 부서진 배, 플러그인의 `setLeashHolder` 는 Paper 도 이벤트를 내지 않는다.

## 남은 것

- 위치에 따라 켜지는 마법 부여(`activeLocationDependentEnchantments`): 서버는 플레이어의 영혼 가속·서리 걸음만 따로 돌린다. 몹까지 넓히는 설계가 먼저다.
