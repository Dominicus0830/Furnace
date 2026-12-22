# 게임 규칙 묶음과 엔티티·레벨의 남은 작은 값 (2026-12-22)

⑥ 묶음. 앞 묶음은 `entity-common-fields-2026-12-22.md`. 풀린 메서드는 로컬 측정으로 70개(막힌 몸통 2,672 → 2,602)다.

## 게임 규칙(`GameRules`)
- `getRule` 이 주는 값은 지금처럼 그 월드의 규칙을 가리키는 보기다. `new BooleanValue(type, 값)`·`type.createRule()`·`copy()` 로 만든 값은 제 값을 든다.
- `createTag`·`copy`·`assignFrom`·`new GameRules(DynamicLike)`·`visitGameRuleTypes` 는 이 보기만 거친다. 월드에 쓰는 길은 `/gamerule` 과 같은 하나뿐이라 알림·스폰 청크 다시 잡기를 두 번 하지 않는다.
- 규칙의 갈래(`Category`)와 정수 범위(`spawnChunkRadius` 0~32)는 바닐라 1.21.1 표 그대로이고, 기본값은 서버의 규칙 표에서 처음 물을 때 읽는다.
- `updateFromArgument` 는 Paper 처럼 `WorldGameRuleChangeEvent` 를 내고 이벤트에 남은 값을 쓴다.
- 알리는 규칙(`reducedDebugInfo`·`doLimitedCrafting`·`doImmediateRespawn`·`spawnChunkRadius`)의 `onChanged` 를 월드에 속하지 않은 값으로 부르면 `UnsupportedNmsCall`. 바닐라라면 접속자가 월드와 다른 값을 듣게 된다.
- `GameRules.register`(플러그인 규칙)는 막아 둔다. Furnace 의 규칙 등록은 주인 플러그인과 이름공간이 필요하다.

## 서버에 새로 생긴 것
| 값 | 서버 | 관측 |
|---|---|---|
| `ServerPlayer.isChangingDimension` | `Player.changingDimension` | 포털을 건넌 뒤 클라이언트가 위치를 확인할 때까지 피해 없음, 포털 대기 시간 멈춤 |
| 닭·앵무새 `flap…nextFlap` | `Chicken`·`Parrot` 의 같은 이름 | `flap` 진동, 앵무새 날갯짓 소리 |
| `isFlapping` | 박쥐·알레이·팬텀·벡스 | `flap` 진동 |

플러그인 다른 월드 텔레포트(`PlayerList.respawn`)는 Paper 도 `isChangingDimension` 을 켜지 않아 켜지 않는다.

## 나머지
- `ServerLevel.setDefaultSpawnPos` 는 Bukkit `setSpawnLocation` 과 같은 서버 길로 간다.
- `Zombie.babyModifier` 는 Paper 생성자가 만드는 값(0.5, 기본값 배수)이다. 서버 `setBaby` 도 같은 값이다.
- `Parrot.MOB_SOUND_MAP` 36개, `Attribute.sentiment`(설명 글자 색), 풀·잎 색 표(서버는 0 으로 시작)는 값만 채웠다.

## 시험
`EntityLevelValuesShellTest`(전체 껍데기), 서버 `DimensionChangeTest`·`MobGameEventsTest`.
