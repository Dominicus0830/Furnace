# Paper 이벤트 발사 다리 2~3차 (2026-12-18)

- PlayerHandshakeEvent·PlayerSpawnLocationEvent 다리(PR 1097). 핸드셰이크 포워딩 맡기기는 user-todo 항목.
- ServerTickStart/End: `ServerCore.scheduledTick` 에서 구독자가 있을 때만(전역 스레드). tick 번호 = 전역 틱 기록 수 + 1, 남은 시간 = 50ms − 걸린 시간.
- ServerResourcesReloadedEvent 는 PR 1095(DataPacksReloadedEvent)가 발사한다 — 겹치지 않게 이 묶음에서 뺐다.
- UnknownCommandEvent (4차): Paper `Commands.finishParsing` 는 **문법 오류가 나면 전부**(없는 명령만이 아님) 이 이벤트를 부르고, 기본 문구는 `사유\n문맥` 한 문구다(javap 로 확인). 구독자가 없어도 Paper 와 같은 한 문구(사유+줄바꿈+문맥)로 보낸다(코디네이터 지시) — 기존에는 두 번 나눠 보냈고, 시험의 기대값을 한 문구로 고쳤다. SpigotConfig.unknownCommandMessage 가 빈 문자열이면 null 문구인 것은 Furnace 에 해당 설정이 없어 아직 반영 안 함.
- PlayerPickupExperienceEvent (5차): Paper `ExperienceOrb.playerTouch` — takeXpDelay==0 일 때만 이벤트, 취소면 대기 시간·경험치·구슬 그대로(javap 확인). Furnace `ExperienceOrb.playerTouch` 에 후크.
- 보류(선행 설계 필요): PlayerElytraBoostEvent·PlayerLaunchProjectileEvent 는 Paper 가 **월드에 넣기 전** 발사체(Firework 등)를 Bukkit 엔티티로 이벤트에 넘기고(shouldConsume 포함) 취소하면 addFreshEntity 를 건너뛴다. 월드 밖 엔티티의 Bukkit 핸들(detached)을 이벤트에 싣는 길이 먼저 필요하다. PlayerArmSwingEvent 는 Furnace 에 PlayerAnimationEvent 부터 없다.

## BrewingStartEvent (PR 후속)
- Paper `BrewingStandBlockEntity.serverTick`: 연료를 1 줄인 직후 `BrewingStartEvent(block, 재료 사본, 400)` → `recipeBrewTime`·`brewTime` 를 이벤트 값으로 덮고 `ingredient` 기록. 취소 불가. 서버 훅은 같은 자리.
- 함정: `getHandlerList` 를 직접 갖지 않는 Bukkit 하위 이벤트(InventoryBlockStartEvent 계열)는 부모 목록에 등록되는데, `EventBridge.owners()` 가 이를 걸러 처리기가 안 이어졌다 → 가장 가까운 부모 목록(`registrationClass`)으로 묶게 고침. FurnaceStartSmelt·CampfireStart 도 같은 길.

## FurnaceStartSmeltEvent·CampfireStartEvent
- Paper `AbstractFurnaceBlockEntity.serverTick`: 불이 켜져 있고 canBurn 이고 recipe != null 이고 cookingProgress==0 일 때 진행을 올리기 직전 `FurnaceStartSmeltEvent(block, 재료 사본, 레시피, getTotalCookTime)` → `cookingTotalTime = event.getTotalCookTime()`. Furnace 서버도 같은 자리(`FurnaceBlockEntity.tick`).
- Paper `CampfireBlockEntity.placeFood`: 빈 칸을 찾은 뒤 `CampfireStartEvent` → `cookingTime[i] = event.getTotalCookTime()`(진행 0). 둘 다 취소 불가.
- 이벤트는 레시피 키를 싣고 호환 쪽이 서버 레시피 표에서 Bukkit 레시피로 바꾼다(`InventoryResultMappings.recipeLookup` — 레시피 데이터가 없는 시험 서버용 바꿔 끼움 지점).

## BeaconActivated·Deactivated·Effect
- Paper `BeaconBlockEntity.tick`: 80틱 점검 직후 `before<=0 && levels>0` 이면 Activated, `before>0 && levels<=0` 이면 Deactivated(둘 다 취소 불가). `applyEffect`: 범위 안 플레이어마다 `BeaconEffectEvent(block, 효과(ambient·particles 켬), 플레이어, primary)` → 취소면 건너뜀, 아니면 이벤트의 효과로 BEACON 원인 addEffect. 1차 전원 먼저, 2차 다음(서버와 같은 순서).
- 미구현: Paper `setRemoved` 는 비콘이 치워질 때(청크 내림 포함) 켜짐 여부와 상관없이 Deactivated 를 한 번 더 부른다. 서버 `BlockEntity.setRemoved` 는 레벨을 모르고 청크 내림 경로에서도 불려 따로 설계가 필요해 남김. 또 BeaconMenu 의 PlayerChangeBeaconEffectEvent 도 남음.

## 염료로 양 염색 + SheepDyeWoolEvent
- 서버에 염료로 양을 물들이는 동작 자체가 없어 바닐라대로 먼저 넣음(`Sheep.interact`): Mob.checkAndHandleImportantInteractions 순서대로 내가 맨 끈 풀기 뒤, 살아 있고 깎이지 않았고 색이 다를 때만. 소리 `item.dye.use`(플레이어 제외), 크리에이티브는 염료 그대로.
- Paper `DyeItem.interactLivingEntity`: 소리 → `SheepDyeWoolEvent(양, byWoolData(염료 id), 플레이어)` → 취소면 PASS(소리는 이미 났다), 아니면 이벤트 색(getWoolData)으로 setColor 하고 shrink(1).

## PlayerDeepSleepEvent
- Paper `Player.tick`: 자는 동안 `sleepCounter++` 직후 값이 정확히 100 이면 이벤트, 취소면 `sleepCounter = Integer.MIN_VALUE`(깨어난 뒤에도 `> 0` 이 아니라 그대로 남고 다음 `startSleeping` 이 0 으로 되돌린다). 서버는 `PlayerSleeping.tick` 같은 자리.
- 미구현: `PlayerBedFailEnterEvent`(BedBlock 쪽 호출), `PlayerChangeBeaconEffectEvent`, 비콘이 치워질 때 Deactivated.

## CompostItemEvent·EntityCompostItemEvent
- Paper `ComposterBlock.addItem`: 호출한 쪽이 난수(`nextDouble`)를 **늘** 먼저 뽑아 넘기고, `willRaise = (level==0 && chance>0) || roll < chance`. 엔티티(플레이어·주민 포함)가 없으면 `CompostItemEvent`, 있으면 `EntityCompostItemEvent`(취소 가능). 취소면 null(아이템·통 그대로), 아니면 이벤트의 willRaiseLevel 로 단계 +1 여부를 정하고 그 뒤 EntityChangeBlockEvent.
- 서버는 바닐라 단락 평가라 난수를 덜 뽑는다. 구독자가 있을 때만 Paper 순서(먼저 뽑기)를 따르고 없으면 바닐라 난수열 그대로(`GameEvents.wantsCompostEvent`).
- 함정: Furnace 의 `EntityCompostItemEvent` 가 `CompostItemEvent` 의 하위 클래스라 기본 매핑이 또 잡는다 → 기본 매핑 create 에서 하위 인스턴스는 null. Bukkit 쪽 처리기 하나가 둘 다 받는다.
