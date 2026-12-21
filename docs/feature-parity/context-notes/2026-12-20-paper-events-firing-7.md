# Paper 이벤트 발사 7 (2026-12-20): 아이템 내구도

## PlayerItemDamageEvent · PlayerItemBreakEvent (Paper 1.21.1 빌드 133 javap, ItemStack.hurtAndBreak)
- 순서: 무한 재료(크리에이티브)면 건너뜀 → 원래 피해(amount>0 일 때만) → 내구성(unbreaking)으로 줄임(난수) → 플레이어면 `PlayerItemDamageEvent(player, item, 줄인 뒤, 줄이기 전)` → 피해량이 바뀌었거나 취소면 인벤토리 다시 보냄(updateInventory) → 취소면 끝 → 피해 0 이하면 끝 → 발전 과제 item_durability_changed → 내구 증가 → 최대 이상이면 `count == 1` 이고 플레이어일 때 `PlayerItemBreakEvent`(내구가 최대인 모습) → shrink. 줄인 뒤 0 이어도 이벤트는 불리고 처리기가 올리면 깎인다.
- 비플레이어 생물은 Paper 가 `EntityDamageItemEvent` 를 부른다(이번엔 안 함, 서버 hurtAndBreak 가 몹 쪽도 같은 경로라 다음에 이어 붙이면 됨). 발사기(entity null)는 이벤트 없음.
- Furnace 는 hurtAndBreak 복사본이 네 곳이라 모두 맞춤: `BlockBreaking.hurtAndBreak`(도구·무기·가위 등 BlockActor), `Shields.hurtAndBreak`(방패·겉날개), `EnchantEffects.hurtStack`(가시 등 갑옷). 공통 자리는 `entity/ItemDamage`(fire/broken). `DispenseBehaviors.hurtAndBreak` 은 주인이 없어 안 부름(Paper 와 같다).
- 시험: `ItemDamageEventTest`(바꾸기·취소·0, 마지막 한 개만 부서짐), 호환 EventBridgeTest·RecorderPlugin, CancelContractTest 표.

## VehicleUpdateEvent · VehicleMoveEvent (Paper 1.21.1 javap, Boat.tick·AbstractMinecart.tick)
- 둘 다 틱 끝쪽에서 부른다. 수레: 틱 시작 때 x/y/z/yRot/xRot 을 담아 두고, `setRot` 뒤(밀치기·물 처리 앞)에서 VehicleUpdateEvent, 위치·방향이 하나라도 다르면(Location.equals: double/float 비트 비교) VehicleMoveEvent(from=시작, to=지금). 보트: 움직임(`move`) 뒤·`tickBubbleColumn` 앞에서 Update, `lastLocation`(지난 틱 같은 자리에서 저장, 첫 틱엔 null)과 다르면 Move 후 lastLocation 갱신.
- Furnace: `GameEvents.vehicleTracked/vehicleUpdate/vehicleMove`. 구독자가 없으면(`vehicleTracked()==false`) 위치 비교도 안 한다(수레·보트 틱 비용 0). 보트는 `lastTracked` 를 구독자가 있을 때만 채운다(Paper 는 늘 채움 — 중간에 구독자가 생기면 첫 틱엔 Move 가 안 불리는 작은 차이).
- 시험 `VehicleMoveEventTest`: 수레는 첫 틱에 자리를 잡으며 y 가 바뀌어 Move 가 불린다(Paper 도 같다고 가정 — 시험은 시작 위치와 from 의 일치만 단언).

## PlayerArmorChangeEvent (Paper 1.21.1 javap, LivingEntity.collectEquipmentChanges)
- 플레이어일 때 방어구 칸(HUMANOID_ARMOR: 머리·가슴·다리·발)이 지난번과 달라진 걸 알아챈 자리에서 `PlayerArmorChangeEvent(player, SlotType.valueOf(slot.name()), 옛 asBukkitCopy, 새)` 를 부른다(취소 없음). 지난 값은 처음에 빈 칸이라 접속 직후 첫 동기에 입은 방어구마다 불린다(Paper 도 같다고 javap 로 읽음 — 접속 때 따로 지난 값을 채우는 코드를 못 찾음, 실제 접속 시험은 안 함).
- Furnace: `Player.equipmentChanges()`(syncEquipment 의 일부, region 틱)에서 부른다. 같음 판정은 기존 `equals`(Paper 는 `ItemStack.matches` 에 가까운 equipmentHasChanged)라 개수만 바뀐 경우는 방어구엔 해당 없음(방어구는 1개).

## PlayerTakeLecternBookEvent (Paper 1.21.1 javap, LecternMenu.clickMenuButton 3)
- Paper: 버튼 3 → `player.mayBuild()` 확인 → `PlayerTakeLecternBookEvent(player, lectern 블록 상태)` → 취소면 false(책 그대로) → 책 빼서 인벤토리에 넣고 못 넣으면 던짐. Furnace `menu/LecternMenu` 의 같은 자리에서 `entityPlayer().vitals().env().gameEvents().playerTakeLecternBook(…)` (메뉴 쪽엔 region 문맥이 없는 시험도 있어 플레이어의 env 로 간다).
- 같은 메뉴의 쪽 넘기기(PlayerLecternPageChangeEvent)·책 놓기(PlayerInsertLecternBookEvent)는 아직. 시험 `LecternTakeBookEventTest`(+ 다른 패키지 시험용 `entity/TestPlayers`).
- 호환: 독서대 상태는 블록 소유 스레드에서만 읽혀 EventBridgeTest 가 그 칸 스케줄러에서 부른다.

## 독서대 쪽 넘기기·책 놓기 (PlayerLecternPageChangeEvent·PlayerInsertLecternBookEvent)
- Paper LecternMenu.clickMenuButton: 버튼 1·2(이전/다음)만 이벤트(LEFT/RIGHT, 옛 쪽, 옛±1). 취소면 false, 아니면 setData(0, newPage). 100 이상(쪽 직접 고르기)은 이벤트 없음.
- Paper LecternBlock.placeBook: 플레이어가 놓을 때 PlayerInsertLecternBookEvent(책 1권 복사). 취소면 그대로 끝(손·독서대 변화 없음), 책을 바꿔도 손은 1개 줄어든다.
- 서버: GameEvents.playerLecternPageChange(취소는 PAGE_CHANGE_CANCELLED)·playerInsertLecternBook(취소는 null). 시험 LecternPageEventTest·LecternInsertBookEventTest. 쪽 수는 책의 pages 로 잘리므로 시험 책에 쪽을 넣을 것.

## 거래 결과 가져가기 (PlayerTradeEvent·PlayerPurchaseEvent)
- Paper MerchantResultSlot.onTake: 이벤트가 checkTakeAchievements 보다 먼저. 주민·떠돌이 상인(AbstractVillager)은 PlayerTradeEvent(rewardExp 참), 플러그인 상인(CraftMerchantCustom)은 PlayerPurchaseEvent(rewardExp 거짓). 둘 다 사용 횟수 올림 참. 취소하면 stack.setCount(0)+updateInventory 로 끝(지불 재료·사용 횟수 그대로).
- 서버: GameEvents.playerTrade → TradeDecision(취소·rewardExp·increaseUses). Merchant.processTrade(offer, rewardExp, increaseUses)가 Paper AbstractVillager.processTrade(사용 횟수 → rewardTradeXp → notifyTrade). Furnace 이벤트는 둘로 나눔(PlayerTradeEvent 는 주민 엔티티 포함).
- setTrade: Paper 는 toMinecraft(getTrade())로 거래를 다시 만든다. 이벤트가 준 거래 객체(CraftMerchantRecipe=상인의 그 거래를 비춤)를 고치면 상인의 거래가 바뀌고(editTrade → 목록 그 자리 교체), 다른 거래를 setTrade 하면 목록과 무관한 새 거래로 take·processTrade 한다(replacement).
- 차이(남음): 취소 때 Furnace 는 불변 스택이라 "커서에 든 결과"만 비운다(빠른 이동·숫자키 교환 경로에선 이미 인벤토리에 든 것이 남음).

## 이동 실패 (PlayerFailMoveEvent)
- Paper ServerGamePacketListenerImpl.fireFailMove(reason, to…, logWarning): from=lastPos(Furnace 는 이동 이벤트 기준), to=패킷 자리. 기본 allowed=false. 너무 빠름·어긋남은 log=true, 벽 속(CLIPPED)은 log=false. 허용하면 그 검사를 건너뛰고, 로그는 허용 안 했을 때만.
- CLIPPED 는 "어긋남 + 옛 상자와 충돌 없음" 경로와 hasNewCollision 경로 둘 다에서 한 번 불리고, 허용하면 둘 다 풀린다 → PlayerMoveValidator 의 bad 한 값.
- 안 한 것: MOVED_INTO_UNLOADED_CHUNK(prevent-moving-into-unloaded-chunks 설정이 Furnace 에 없음).

## 활공·헤엄 전환 (EntityToggleGlideEvent·EntityToggleSwimEvent)
- Paper: 활공은 Player.startFallFlying(취소하면 켰다 꺼 깃발 다시 보냄)·stopFallFlying(취소하면 아무것도 안 함)·LivingEntity.updateFallFlying(값이 바뀔 때만)·travel 의 땅 닿음/창조 비행 해제(깃발이 켜져 있을 때만). 헤엄은 Entity.setSwimming 이 살아 있는 LivingEntity 의 값이 바뀔 때만. 취소하면 그대로.
- Furnace: 플레이어는 ElytraFlight.toggleGlide·PlayerPose, 몹은 Entity.setSwimming(LivingEntity). 몹 활공은 서버에 없다(깃발만 API 로 쓸 수 있음 — 이벤트 없음).

## 플레이어가 아닌 개체의 아이템 내구도 (EntityDamageItemEvent)
- Paper ItemStack.hurtAndBreak: 플레이어는 PlayerItemDamageEvent, 그 밖의 살아 있는 개체(holder≠null)는 EntityDamageItemEvent(개체, 아이템, 내구성으로 줄인 피해량). 취소면 끝, 피해량을 바꾸면 그 값(0 이하면 안 깎음). ItemDamage.fire 가 holder 종류로 갈라 부른다.

## 쓰기 놓기·급류 (PlayerStopUsingItemEvent·PlayerRiptideEvent)
- Paper LivingEntity.releaseUsingItem: 플레이어면 useItem 이 비지 않을 때 PlayerStopUsingItemEvent(아이템, getTicksUsingItem=사용 시간−남은 틱)를 releaseUsing 전에. Furnace 는 Region.handleReleaseUsing(player_action 5)에서만 부른다(다른 경로의 사용 끝은 Paper 도 이벤트를 안 부르는 stopUsingItem). 서버 단위 시험은 Region 틀이 무거워 EventBridgeTest 로 다리만 확인.
- Paper TridentItem.releaseUsing: 급류 돌진 push 직전 callPlayerRiptideEvent(스택, j,k,l 방향×세기). 시험 FishingTridentTest.

## 불꽃 로켓 터짐 (FireworkExplodeEvent)
- Paper FireworkRocketEntity: tick(수명 초과)·inactiveTick(비활성 구간 수명 초과)·onHitEntity·onHitBlock(폭발 효과가 있을 때) 네 곳에서 explode 전에 부르고, 취소하면 안 터진다. Furnace 는 inactiveTick 이 없어 같이 만듦. 시험 FireworkExplodeEventTest.

## 경작지 습도 (MoistureChangeEvent)
- Paper FarmBlock.randomTick: 마르며 습도 −1, 물·비로 7 이 될 때 handleMoistureChangeEvent(새 상태, 플래그 2) → 취소하면 안 바뀐다. 흙으로 마르는 것은 BlockFadeEvent(기존). Furnace 이벤트 BlockMoistureChangeEvent, B.moistureChange. 시험 PluginApiFormEventsTest.

## CauldronLevelChangeEvent (BlockCauldronLevelChangeEvent)
- Paper 처럼 가마솥 내용물이 바뀌기 직전에 불린다. reason: BUCKET_FILL/EMPTY, BOTTLE_FILL/EMPTY, BANNER/ARMOR/SHULKER_WASH, EXTINGUISH, NATURAL_FILL(비·고드름 방울), UNKNOWN.
- 서버 훅은 `LayeredCauldronBlock.changeLevel`(이벤트→setBlockAndUpdate→선택적 게임 이벤트). 이벤트는 아이템 교환·통계·소리 앞에서 불리고, 취소하면 SUCCESS 로 끝난다(Paper 동일). 자연 변화는 entity null.
- newState 를 바꾸면 그 상태로 설정된다(호환 다리가 CompatBlockData 로 되돌림).

## PlayerEditBookEvent (Bukkit) + BookMeta
- Furnace 쪽 이벤트·서버 훅(ConnectionHandler.handleEditBook)은 이미 있었고 호환 계층에 Bukkit 클래스·BookMeta 가 없었다. 이번에 `BookMeta`(문자열·Adventure 두 API, Generation), `CraftMetaBook`(깃펜 책, BOOK)·`CraftMetaBookSigned`(서명한 책, BOOK_SIGNED, Paper 와 같은 클래스 이름), `MetaKind.BOOK/BOOK_SIGNED`, Bukkit `PlayerEditBookEvent` 를 넣었다.
- Paper handleEditBookEvent 맞춤: 칸은 핫바만 0~8, 보조 손은 -1, 새 메타는 고친 뒤의 책, isSigning 은 새 책이 written_book 인가. 서명 쪽은 글 그대로(Component.literal) → § 서식을 풀지 않는다.
- 한계: Furnace API 이벤트의 쪽이 순수 글자라 처리기가 서식 있는 Component 쪽으로 바꾸면 서명 책에서는 글자만 저장된다. BookMeta.Spigot·toBuilder 는 아직 없다. 깃펜 책 한 쪽은 1024자·최대 100쪽, 제목 32자(Paper 와 같다).
