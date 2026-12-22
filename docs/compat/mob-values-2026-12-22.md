# 몹·발사체가 드는 값 잇기 (2026-12-22, ⑧ 묶음)

Paper 몸통이 읽고 쓰는 몹·발사체 필드 가운데 서버와 꼴이 달라 막혀 있던 것을 잇는다. 형식은 앞 묶음과 같다: 서버 `CommonNamedFields` 가 원시형·UUID·글로 주고받고,
호환 쪽 `NmsMobValueFields` 가 Paper 형으로 바꾼다. 양쪽을 같은 칸에 묶으므로 플러그인이 쓴 값이 서버 동작을 실제로 바꾼다.

## 1. 이은 값
| 필드 | 서버 칸 | 주고받는 꼴 |
|---|---|---|
| AbstractArrow piercingIgnoreEntityIds · piercedAndKilledEntities | 화살의 꿰뚫음 목록 | **살아 있는 모음**(원소를 더하면 서버 목록이 바뀐다), 목록이 없으면 null |
| LightningBolt hitEntities · isEffect | 맞은 엔티티, 효과만 내는 번개 | 맞은 목록은 사본(바닐라 안에서만 채움), isEffect 는 참·거짓 |
| FireworkRocketEntity spawningEntity | 새 칸(Paper `SpawningEntity`) | UUID. 소유자를 바꿔도 남고 저장된다 |
| Creeper entityIgniter | 불붙인 이 | 엔티티 하나. 같은 레벨에 없으면 쓰기를 거절 |
| MushroomCow stewEffects · Panda rollDelta | 버섯 스튜 효과, 구르는 속도 | 사본 |
| ZombieVillager tradeOffers · gossips | 치료되면 돌려줄 거래와 소문 | 거래는 `MerchantRecipe` 목록, 소문은 NBT. 사본이고 통째로 갈아 끼운다 |
| Interaction attack · interaction | 마지막으로 때린·누른 플레이어와 틱 | `PlayerAction` 사본 |
| Mob lootTable · lootTableSeed | 죽을 때 쓸 전리품 표 | 열쇠 글과 씨앗 |
| Player fishing | 던져 둔 낚시찌 | 접속한 플레이어 표. 이 레벨에 없는 낚시찌는 거절 |
| Squid xBodyRot · xBodyRotO, ShoulderRidingEntity rideCooldownCounter | 몸통 기울기, 앵무새의 어깨 대기 | 실수, 정수 |

서버에 뜻이 없어 보기가 드는 값: `Slime.targetSquish`, `Breeze.jumpTrailStartedTick`(둘 다 그리기에만 쓴다), `Level.lastPhysicsProblem`(감시 스레드의 진단 값, 기록이 없으면 null).

## 2. 함께 고친 서버 동작
값만 이으면 서버가 그 값을 쓰지 않아 조용히 틀리는 자리였다.
1. **오징어 먹물**: 난수만 쓰고 입자를 보내지 않았다. 몸통 기울기를 계산하고 바닐라처럼 30개를 보낸다(발광 오징어는 발광 먹물). 난수 소비 수와 순서는 그대로다.
2. **효과만 내는 번개**(`World#strikeLightningEffect`): 바닐라의 `visualOnly` 로 대신해 피뢰침을 켜고 구리의 녹을 벗겼다. CraftBukkit 의 `isEffect` 를 따로 두어 소리와 모양만 낸다.
   바닐라 `visualOnly` 는 피뢰침과 구리를 그대로 건드린다.
3. **번개 진동**: 실제 번개가 `lightning_strike` 게임 이벤트를 내지 않아 스컬크 감지체가 듣지 못했다.
4. **폭죽을 쏜 엔티티**: 소유자를 그대로 돌려주었다. 따로 들고 저장한다.

## 3. 일부러 막아 둔 것
- 형이 공개되지 않은 필드(`Phantom.attackPhase`, `Bee.beePollinateGoal`, 판다·오실롯·고양이·좀벌레의 목표, `MobEffectInstance.blendState`): 서명표에 형이 없어 생성기를 넓혀야 한다.
- `Entity.preserveMotion`: 서버의 밀림 계산에 대응하는 단계가 없다.
- `ServerLevel.handlingTick`: 여러 스레드가 한 레벨을 나눠 도는 서버에서 참·거짓 하나로 답할 수 없다.

## 4. 시험
- `MobValuesShellTest`(`ShimMobValuesProbe`): 전체 껍데기 세계에서 Paper 몸통을 실제로 불러 서버 값과 견준다.
- `MobValuesTest`(서버): 먹물 입자, 효과 번개와 `visualOnly` 의 차이, 폭죽 저장.
