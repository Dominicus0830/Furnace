# 증명기가 못 하는 필드 짝을 사람이 견준 기록 (2026-12-22)

러너의 필드 짝 증명기(`tools/runner/proof/FieldProof.java`)는 명세의 새 `=> server` 줄을 모두 검사하고 하나라도 못 하면 PR 을 떨어뜨린다. 증명되는 것은 원시형·UUID·열거형이고
두 쪽의 쓰는 메서드와 쓰는 값 모양이 똑같은 칸뿐이다. 못 하는 칸은 `=> server` 로 적지 않고 `NmsEntityServerFields` 손 접근자로 잇는다. 이 문서는 그 칸마다 Paper 바이트코드와
서버 소스를 견준 결과다. 로컬에서 미리 돌리는 법(몇 초):

    python3 -I tools/runner/proof/new-redirects.py $(git merge-base origin/<기준> HEAD) furnace-compat-paper/src/shimspec > new.txt
    java -cp <asm>:<asm-tree> tools/runner/proof/FieldProof.java <paper-server-mojmap.jar> furnace-server/build/classes/java/main furnace-server/src/main/java \
         furnace-compat-paper/src/shimspec - out.tsv check new.txt

## 증명이 찾아 준 실제 차이 (서버를 고침)
- `AbstractPiglin.timeInOverworld`(그리고 같은 꼴의 `Hoglin`): Paper `finishConversion` 은 변환 이벤트가 취소되면 0 으로 되돌린다. 서버는 안 되돌려서, 플러그인이 변환을 취소하면
  300틱이 지난 뒤 매 틱 변환 소리와 이벤트가 되풀이됐다. 이제 0 으로 되돌린다(`ItemEntityEventsTest.cancelledZombificationStartsCountingAgain`).

## 형이 바뀌는 칸 (값은 같고 담는 형만 다르다)
위치(`BlockPos`)·벡터(`Vec3`)·방향(서버는 번호)·엔티티 참조·몹이 쥔 목표·피해 원인. 증명기는 이 형을 아예 다루지 않는다. 바꾸는 규칙은 `NmsEntityFields.named<꼴>` 에 있고,
이 region 에 없는 엔티티를 넣으면 던진다.

## 원시형인데 모양이 다른 칸
| 칸 | 증명기가 멈춘 까닭 | 견준 결과 |
|---|---|---|
| WanderingTrader canDrinkMilk·canDrinkPotion, EyeOfEnder life·surviveAfterDeath, ZombieVillager conversionStarter, Entity hasVisualFire·freezeLocked | 서버에만 쓰는 메서드가 더 있음 | 그 메서드는 Bukkit API 가 부르는 설정 메서드. Paper 는 CraftBukkit 이 필드에 바로 쓴다 |
| ZombieVillager villagerConversionTime | 서버 `stopConverting` | CraftVillagerZombie.setConversionTime(음수)가 하는 일과 같음 |
| Villager increaseProfessionLevelOnUpdate | Paper 는 `rewardTradeXp`, 서버는 `processTrade` 에서 씀 | 서버가 두 메서드를 한 몸통으로 합쳤을 뿐 같은 조건·같은 값 |
| Panda sitAmount | 쓰는 횟수 2 대 1 | if/else 두 대입과 삼항식 하나. 같은 식 |
| ShulkerBullet targetDeltaX·Y·Z | 0 상수 대 `?` | 서버는 `a = b = c = 0.0` 으로 이어 써서 상수로 안 보임. 같은 값 |
| Entity numCollisions | 서버는 `PushScratch` 가 씀 | Paper `pushEntities` 와 같은 식. 다른 region 의 플레이어만 안 센다(문서화된 규칙) |
| Entity verticalCollisionBelow·wasOnFire | 이름 있는 짝 메서드의 인자 모양이 다름 | `move` 안의 같은 자리·같은 식 |
| Entity preserveMotion | Paper `DragonStrafePlayerPhase.doServerTick` 의 서버 짝 클래스가 다름 | 서버는 드래곤 단계를 한 클래스(`DragonPhase`)에 모았다. 불덩이를 쏘는 같은 자리에서 같은 값 |
| Entity xRot | Paper `saveWithoutId` 가 NaN 이면 0 으로 고쳐 씀 | 서버 `setXRot` 은 유한한 값만 받는다 |
| LivingEntity skipDropExperience | Paper `ServerPlayer.reset` 이 되살아날 때 끔 | 서버 플레이어는 죽음마다 새 기록(`PlayerVitals` 의 죽음 객체)이라 끌 것이 없다 |
| LivingEntity lastDamageStamp | Paper `handleDamageEvent` | 클라이언트만 부르는 메서드 |
| Zombie canBreakDoors | 메서드 참조 `canBreakDoors()` 를 필드 핸들로 봄 | 같은 이름의 메서드라 필드와 무관 |
| Boat isAboveBubbleColumn, EvokerFangs lifeTicks, Entity xOld·yOld·zOld·walkDist·persistentInvisibility, ArmorStand noTickEquipmentDirty | 바이트코드 정렬이 옆 필드도 가리킴 | 같은 메서드에서 나란히 쓰는 이웃 필드 때문. 쓰는 자리와 식은 짝끼리 같음 |
| AbstractMinecartContainer·ChestBoat maxStack | 서버에 쓰는 메서드가 없음 | Paper `setMaxStackSize` 는 플러그인만 부르고, 서버 칸은 이 접근자로만 바뀐다. 처음 값 99 도 같다 |
| Sheep eatAnimationTick | Paper `aiStep`·`handleEntityEvent` 도 씀 | 두 곳 모두 클라이언트 쪽만(`isClientSide`, 엔티티 사건 받기). 서버 쪽 `customServerAiStep` 은 같음 |
| LivingEntity swimAmount·fallFlyTicks | 쓰는 횟수 2 대 1 | if/else 두 대입과 삼항식 하나. 같은 식 |
| Chicken flap·flapSpeed·flapping | 바이트코드 정렬이 옆 필드도 가리킴 | 세 칸을 한 메서드에서 이어 쓰기 때문. 식은 같음 |
| Parrot flap·oFlap·flapSpeed·oFlapSpeed·flapping | Paper 는 `calculateFlapping`, 서버는 `aiStep` 안에 펴 씀 | 부르는 자리·순서·식이 같음 |
| ServerPlayer isChangingDimension | 서버 플레이어는 엔티티 폴더의 `ServerPlayer` 가 아니라 `Player`·`PlayerVitals` | 접속한 플레이어 표(`PlayerNamedFields`)가 그 칸을 읽고 쓴다. ServerPlayer 의 칸은 모두 증명기 대상 밖이다 |
| ServerPlayer lastSentHealth·lastSentFood·lastSentExp·newExp·newLevel·newTotalExp·keepLevel·spawnExtraParticlesOnFall·containerCounter·timeOffset·relativeTime·levitationStartTime | 위와 같이 서버 엔티티 클래스가 아님 | 까닭과 서버 칸은 [플레이어 자체 값 설계](../../compat/player-own-values-2026-12-22.md) |
| ShoulderRidingEntity rideCooldownCounter | 서버에 `ShoulderRidingEntity` 클래스가 없음 | 바닐라에서 이 형은 앵무새뿐이라 서버 `Parrot` 이 든다. 틱마다 1 더하기, 100 넘으면 앉기가 같다 |
| AbstractArrow·LightningBolt·FireworkRocketEntity·Creeper·MushroomCow·Panda·ZombieVillager·Interaction·Mob·Player 의 ⑧ 묶음 필드 | 값의 형이 서버와 달라 증명기 대상 밖 | 필드마다 주고받는 꼴은 [몹 값 설계](../../compat/mob-values-2026-12-22.md) |
| Entity packetPositionCodec | 클라이언트가 이동 패킷을 풀 때만 쓰는 값, 서버에 짝이 없음 | 엔티티 보기가 처음 값(ZERO)을 든다. Paper 서버도 바꾸지 않는다 |
| LivingEntity eatStartTime·totalEatTimeTicks | Paper `onSyncedDataUpdated` 도 씀 | 그 자리는 클라이언트 쪽만(`isClientSide`). 서버 쪽 `startUsingItem`·`stopUsingItem` 은 같음. 플레이어는 `Player` 가 든다 |
| Bee·Panda·Ocelot·Cat·Silverfish·Guardian·Witch 의 목표 필드, Phantom attackPhase | 값의 형이 서버와 달라 증명기 대상 밖 | [몹 안쪽 목표 설계](../../compat/mob-own-goals-2026-12-22.md) |
| FoodData 필드 여덟 개 | 엔티티가 아니라 플레이어의 허기 객체 | 서버 `FoodData` 의 같은 이름 칸을 그대로 읽고 쓴다(`PlayerNamedFields`) |
| Entity trackedEntity·sectionX·sectionY·sectionZ | 서버에 같은 칸이 없음 | 추적기는 `ChunkMap.entityMap`, 칸은 지금 자리에서 센다. 읽기만 |
| AbstractArrow lastState | 값의 형이 서버와 다름(번호) | 박힌 블록 상태, 안 박혔으면 null |
| PrimedTnt usedPortal | 바이트코드 정렬이 `isIncendiary` 를 가리킴 | 서버 `PrimedTnt.usedPortal`. 도착할 때 켜고 폭발이 읽는 자리를 눈으로 견줬다 |
| Entity pluginRemoved | Paper 는 `CraftEntity#remove`, 서버는 API `EntityState#remove` 가 씀(서로 다른 층) | 서버 `Entity.pluginRemoved`. 끈이 끊길 때·저장할 때 읽는 자리를 눈으로 견줬다. 플레이어는 늘 거짓 |
| Mob·Boat leashData | 서버는 객체 하나가 아니라 붙잡은 쪽·못 이은 끈 두 칸 | [끈 정보 설계](../../compat/entity-attributes-leash-2026-12-22.md) |
| Entity lastDamageCancelled | Paper 는 `CraftEventFactory` 와 `Explosion` 이 씀 | 서버는 피해 이벤트를 부르는 자리(`LivingEntity`·`PlayerVitals`·`Entity`)와 `Explosion` 이 쓴다. 뜻과 순서(피해 앞에서 지우고 뒤에 읽음)는 같음 |
| EndCrystal generatedByDragonFight | Paper 는 지형 생성 `SpikeFeature` 도 씀 | 서버 지형 생성은 엔티티 객체 없이 저장 태그(`Paper.GeneratedByDragonFight`)로 적고 읽을 때 같은 필드가 된다 |
| ServerPlayer clientBrandName | Paper 는 패킷 처리기가 씀 | 서버 `Player.clientBrand`. 연결 처리기가 같은 채널(`minecraft:brand`)에서 채운다 |
| Entity chunkStatus·updatingSectionStatus·isHardColliding | 서버에 같은 칸이 없음 | 읽기만. 단계는 지금 청크에 묻고, 단단한 충돌은 Paper 와 같은 식으로 센다 |
| Display cullingBoundingBox, ItemDisplay slot | 위치·크기와 아이템에서 늘 다시 나오는 값 | `NmsDisplays` 가 그때 만든다 |
