# 이벤트 취소 계약 (취소하면 상태는 그대로, 화면 되돌리기는 코어가)

대상: `furnace-api` 의 `Cancellable` 이벤트 전부. 서버 쪽 도우미는 `furnace-server/.../plugin/ClientResync.java`.
배경: Paper·Spigot 에서는 이벤트를 취소해도 클라이언트가 먼저 보여 준 결과(블록·아이템 개수·날기)가 남아 "고스트 블록·아이템"이 생기고,
플러그인이 `updateInventory()` 같은 되돌리기를 직접 불러야 한다(`docs/feature-parity/paper-spigot-dev-complaints-2026-11-06.md` §1.2, 항목 2). Furnace 는 이를 코어 책임으로 못 박는다.

## 1. 규칙

1. **취소하면 그 동작이 일으킬 상태 변경은 하나도 일어나지 않는다.** 블록·아이템·체력·허기·엔티티 생성·내구도·쿨다운이 모두 그대로다.
   발화 지점은 상태를 바꾸기 직전 한 곳이고, 이미 바뀐 것을 나중에 되돌리는 방식은 쓰지 않는다. 한 동작이 여러 단계(활: 탄약 뽑기 → 발사)로 이뤄지면 취소 시 앞 단계도 되돌린다.
2. **클라이언트가 먼저 보여 줬을 수 있는 것은 코어가 서버 값으로 다시 보낸다.** 플러그인은 아무것도 하지 않아도 된다(`updateInventory` 같은 호출이 필요 없다).
3. 이벤트는 **구독자가 있을 때만** 만들고 스레드를 옮긴다(`has()`/`hasSubscribers`). 되돌리기 패킷은 **취소됐을 때만** 나가므로 구독자가 없거나 취소하지 않으면 비용이 없다.
4. 새로 취소할 수 있는 이벤트를 넣을 때는 아래 표에 행을 더하고(종류·되돌리는 것), 종류에 맞는 시험을 쓴다. `CancelContractTest` 가 표·시험·문서가 서로 맞는지 검사해 빠지면 CI 가 실패한다.

## 2. 종류

| 종류 | 뜻 | 코어가 할 일 | 시험 |
|---|---|---|---|
| `CLIENT_PREDICTED` | 클라이언트가 서버 답을 기다리지 않고 결과를 먼저 보여 준다(설치한 블록, 줄어든 아이템, 날기 상태, 움직인 위치) | 취소 시 예측한 칸·블록·능력·위치를 서버 값으로 다시 보낸다 | 진짜 연결 핸들러에 패킷을 넣는 끝-끝 시험(`CancelResyncE2ETest`): 서버 상태 그대로 + 되돌리기 패킷이 나간다 |
| `CLIENT_INPUT` | 클라이언트 입력 그 자체(웅크림·달리기 키) — 클라이언트가 직접 정하므로 되돌려 보낼 방법이 없다 | 서버 상태만 그대로 둔다(Paper 도 같다) | 서버 상태 확인 |
| `SERVER_DRIVEN` | 서버가 시작한 변화(물 흐름, 자라기, 화로 굽기, 폭발, 텔레포트 등)나 클라이언트가 답을 기다리는 동작(창 열기, 침대, 손 바꾸기) | 상태를 바꾸지 않으면 끝. 보낼 것 없음 | 상태가 그대로인지 확인 |

## 3. 되돌리는 도구 (`ClientResync`)

| 메서드 | 보내는 것 | 쓰는 곳 |
|---|---|---|
| `slot(player, 창칸)` / `hand` / `hands` | 플레이어 인벤토리 칸 하나(창 -2 패킷, Inventory 번호로 바꿔서) | 우클릭 취소, 설치 취소, 먹기 취소, 던지기·놓기 취소 |
| `inventory(player)` | 열린 창(없으면 인벤토리 창) 전체 + 커서 | 창 클릭 취소, 드롭 취소, 활·쇠뇌·삼지창 취소 |
| `heldSlot(player)` | 선택한 단축 칸 | 단축 칸 변경 취소 |
| `abilities(player)` | 날기 등 능력 | 비행 전환 취소 |
| `block(player, level, pos)` | 블록 상태 + **갱신 패킷이 있는 블록 엔티티**(표지판 글·배너·머리·침대 색 등) | 부수기·왼쪽 클릭·우클릭 취소 |
| `returnToSlot(player, 창칸, stack)` | (패킷 없음) 취소된 드롭을 든 칸으로 | 드롭 취소(CraftBukkit 처럼 든 칸 먼저, 안 되면 첫 빈 칸) |

블록은 이 밖에 클라이언트의 블록 예측을 `block_changed_ack`(순번)가 통째로 되돌리므로, ack 를 빠뜨리지 않는 것이 첫째다(모든 우클릭·부수기 경로에서 취소 여부와 무관하게 보낸다).
창 -2 패킷의 칸 번호는 **Inventory 번호**(0~8 단축 칸, 9~35 주, 36~39 발·다리·가슴·머리, 40 보조 손)이지 창 칸 번호가 아니다. 이전에는 창 칸 번호(36+선택, 45)를 그대로 보내 엉뚱한 칸(갑옷 칸)을 덮을 수 있었다.

## 4. 이벤트별 표

`되돌리는 것` 은 취소 시 코어가 다시 보내는 것, `상태` 는 취소해도 바뀌지 않는 것이다. 시험 이름은 `CancelContractTest` 표에 있다.

| 이벤트 | 종류 | 되돌리는 것 | 취소하면 바뀌지 않는 것 |
|---|---|---|---|
| `BlockBreakEvent` | `CLIENT_PREDICTED` | 부수려던 블록 + 그 블록 엔티티 | 블록, 드롭, 도구 내구도 |
| `BlockPlaceEvent` | `CLIENT_PREDICTED` | 두 손 칸, 놓으려던 칸·눌린 칸 | 블록, 손 아이템 개수 |
| `BlockIgniteEvent` | `CLIENT_PREDICTED` | 불 자리 블록(부싯돌) | 불. 예외: 부싯돌 내구도는 닳는다(CraftBukkit 과 같다) |
| `BlockBurnEvent` | `SERVER_DRIVEN` | - | 불에 타는 블록 |
| `BlockExplodeEvent` | `SERVER_DRIVEN` | - | 블록, 불, 폭발 패킷 |
| `BlockDestroyEvent` | `SERVER_DRIVEN` | - | 서버가 부수려던 블록(`Level#destroyBlock` 자리 — 받침 잃은 선인장, 엔티티·명령·플러그인 등). 효과·떨굼·경험치도 없다(T-224) |
| `BlockFromToEvent` | `SERVER_DRIVEN` | - | 유체 흐름 |
| `BlockGrowEvent` | `SERVER_DRIVEN` | - | 작물 나이 등 |
| `BlockPhysicsEvent` | `SERVER_DRIVEN` | - | 이웃·모양 갱신 |
| `BlockPistonEvent` | `SERVER_DRIVEN` | - | 피스톤 움직임, 밀리는 블록 |
| `LeavesDecayEvent` | `SERVER_DRIVEN` | - | 잎 |
| `EntitySpawnEvent` | `CLIENT_PREDICTED` | 플레이어가 아이템으로 만든 경우(던지기·배·수레·거치대·액자·불꽃·수정·엔더의 눈·활·쇠뇌·삼지창·낚싯대): 손 칸 또는 전체 인벤토리 | 엔티티, 아이템 소모(활·쇠뇌는 뽑은 탄약과 내구도, 쇠뇌는 장전 상태), 낚시찌 연결 |
| `EntityBreedEvent` | `SERVER_DRIVEN` | - | 새끼, 사랑 상태 |
| `EntityChangeBlockEvent` | `SERVER_DRIVEN` | - | 엔티티가 바꾸려던 블록(떨어지는 블록·엔더맨·문 부수기 등, 하위 `EntityBreakDoorEvent` 포함). 플레이어 도구 쓰기(삽·도끼 등)는 클라이언트가 먼저 그렸어도 use_item_on 순번 응답(block changed ack)으로 되돌아간다 — 가정, 봇 시험 전 |
| `EntityDamageEvent` | `SERVER_DRIVEN` | - | 체력, 피격 효과 |
| `EntityDeathEvent` | `SERVER_DRIVEN` | - | 죽음(체력은 reviveHealth), 드롭·경험치·사망 소리 없음, 장비 그대로 |
| `EntityExplodeEvent` | `SERVER_DRIVEN` | - | 블록, 불, 폭발 패킷 |
| `EntityTameEvent` | `SERVER_DRIVEN` | - | 길들임 |
| `EntityPotionEffectEvent` | `SERVER_DRIVEN` | - | 효과 걸기·갱신·지우기·끝남(끝남을 취소하면 다음 틱에 또 온다). 죽음으로 비우기는 취소와 상관없이 비운다(Paper) |
| `EntityEffectTickEvent` | `SERVER_DRIVEN` | - | 이번 틱의 효과 적용(회복·피해) |
| `EntityToggleSitEvent` | `SERVER_DRIVEN` | - | 앉은 자세(길들인 동물·여우) |
| `EntityTargetEvent` | `SERVER_DRIVEN` | - | 공격 대상 |
| `EntityRegainHealthEvent` | `SERVER_DRIVEN` | - | 체력 회복(처리기가 바꾼 양만큼) |
| `ExplosionPrimeEvent` | `SERVER_DRIVEN` | - | 폭발(크리퍼는 도화선·점화가 꺼지고 남음, TNT 수레는 불이 꺼짐, TNT·불덩이·해골은 그래도 사라짐 — Paper) |
| `CreeperPowerEvent` | `SERVER_DRIVEN` | - | 크리퍼 충전 |
| `CreeperIgniteEvent` | `SERVER_DRIVEN` | - | 크리퍼 점화 |
| `EnderDragonChangePhaseEvent` | `SERVER_DRIVEN` | - | 엔더 드래곤 단계 바뀜(취소·새 단계 바꾸기) |
| `PigZombieAngerEvent` | `SERVER_DRIVEN` | - | 좀비 피글린 화남 |
| `ProjectileHitEvent` | `SERVER_DRIVEN` | - | 적중(계속 난다) |
| `InventoryClickEvent` | `CLIENT_PREDICTED` | 열린 창 전체 + 커서(`CraftItemEvent` 포함) | 모든 칸, 커서 |
| `TradeSelectEvent` | `CLIENT_PREDICTED` | - | 고른 거래 번호와 지불 칸이 그대로, 창 내용을 다시 보낸다 |
| `AnvilDamagedEvent` | `SERVER_DRIVEN` | - | 모루가 손상되지 않고(소리도 없다), 처리기가 손상 뒤 모양(금 간·많이 손상된·사라짐)을 바꿀 수 있다 |
| `InventoryOpenEvent` | `SERVER_DRIVEN` | - | 창이 열리지 않는다(클라이언트는 열기 패킷을 기다림) |
| `InventoryMoveItemEvent` | `SERVER_DRIVEN` | - | 깔때기 이동 |
| `FurnaceBurnEvent` | `SERVER_DRIVEN` | - | 연료, 불 |
| `FurnaceSmeltEvent` | `SERVER_DRIVEN` | - | 재료, 결과 |
| `PlayerInteractEvent` | `CLIENT_PREDICTED` | 허공 우클릭: 그 손 칸. 블록 우클릭: 손 칸 + 눌린 블록·면 너머 블록(+ 블록 엔티티). 왼쪽 클릭 블록: 그 블록(+ 블록 엔티티) | 모든 상호작용 |
| `PlayerInteractEntityEvent` | `CLIENT_PREDICTED` | 그 손 칸 | 모든 상호작용 |
| `PlayerDeathEvent` | `SERVER_DRIVEN` | - (체력 패킷은 틱 끝에 한 번만 나가 클라이언트는 0 을 보지 않는다) | 죽음(체력이 0 이하면 reviveHealth), 사망 메시지·사망 화면·드롭·통계 없음 |
| `PlayerDropItemEvent` | `CLIENT_PREDICTED` | 전체 인벤토리 + 커서. 아이템은 든 칸으로 돌아온다 | 아이템 엔티티 없음, 개수 |
| `PlayerItemHeldEvent` | `CLIENT_PREDICTED` | 선택한 단축 칸 | 선택 칸 |
| `PlayerItemConsumeEvent` | `CLIENT_PREDICTED` | 먹던 칸 | 허기, 효과, 아이템 개수 |
| `PlayerToggleFlightEvent` | `CLIENT_PREDICTED` | 능력 패킷 | 비행 상태 |
| `PlayerJumpEvent` | `CLIENT_PREDICTED` | 보정 텔레포트(처리기가 정한 from 자리) | 점프 속도(서버 속도) |
| `PlayerVelocityEvent` | `SERVER_DRIVEN` | 아무것도 안 함 — 속도 패킷을 보내지 않고 hurtMarked 표시도 그대로(다음 틱 머리에서 다시 시도, 근접 즉시 보내기는 되돌림도 없음) | 취소하지 않으면 처리기가 정한 속도가 서버 속도가 되어 한 번 나감 |
| `PlayerMoveEvent` | `CLIENT_PREDICTED` | 보정 텔레포트(마지막으로 알린 자리·시선) | 서버 위치 |
| `PlayerToggleSneakEvent` | `CLIENT_INPUT` | 없음(되돌릴 방법이 없다) | 서버의 웅크림 상태 |
| `PlayerToggleSprintEvent` | `CLIENT_INPUT` | 없음(되돌릴 방법이 없다) | 서버의 달리기 상태 |
| `PlayerSwapHandItemsEvent` | `SERVER_DRIVEN` | - | 두 손(클라이언트는 손 바꾸기를 먼저 보이지 않는다) |
| `PlayerPickupItemEvent` | `SERVER_DRIVEN` | - | 바닥 아이템 |
| `VehicleDamageEvent` | `SERVER_DRIVEN` | - | 탈것의 피해량 |
| `VehicleDestroyEvent` | `SERVER_DRIVEN` | - | 탈것(부서지지 않고 피해량이 40 으로 고정) |
| `PlayerItemFrameChangeEvent` | `SERVER_DRIVEN` | - | 액자 속 아이템·돌림 상태 |
| `PlayerFoodLevelChangeEvent` | `SERVER_DRIVEN` | - | 허기 수치(음식·케이크·포화 효과·굶주림) |
| `HangingBreakEvent` | `SERVER_DRIVEN` | - | 걸이 엔티티(그림·액자·끈 매듭) |
| `PlayerAttemptPickupItemEvent` | `SERVER_DRIVEN` | - | 바닥 아이템(취소하면 줍지 않는다) |
| `EntityPickupItemEvent` | `SERVER_DRIVEN` | - | 바닥 아이템 |
| `PlayerTeleportEvent` | `SERVER_DRIVEN` | - | 위치. 서버가 스스로 옮기던 이동은 지금 자리로 되돌리는 위치 패킷이 나간다 |
| `PlayerGameModeChangeEvent` | `SERVER_DRIVEN` | - | 게임 모드 |
| `PlayerSpawnChangeEvent` | `SERVER_DRIVEN` | - | 리스폰 지점(취소는 뒤따르는 PlayerSetSpawnEvent 로 옮겨 간다) |
| `PlayerSetSpawnEvent` | `SERVER_DRIVEN` | - | 리스폰 지점·알림 메시지 |
| `PlayerDeepSleepEvent` | `SERVER_DRIVEN` | - | 깊이 잠들기(잠 카운터 100 도달) |
| `EntityCombustEvent` | `SERVER_DRIVEN` | - | 불붙기 직전(불 블록·용암은 블록 쪽, 좀비·불붙은 화살·작은 불덩이·번개·화염 마법 부여는 엔티티 쪽; 취소하면 붙지 않고 불 블록·번개는 불 틱 +1 도 되돌린다) |
| `PlayerAttackEntityCooldownResetEvent` | `SERVER_DRIVEN` | - | 원인이 플레이어인 피해가 들어갈 때 그 플레이어의 공격 쿨다운 초기화 |
| `BlockDamageEvent` | `SERVER_DRIVEN` | - | 부수기 시작(취소하면 시작 안 함, instaBreak 를 켜면 바로 부순다) |
| `BlockDispenseEvent` | `SERVER_DRIVEN` | - | 발사기 기본 던지기(취소하면 아이템 그대로, 종류를 바꾸면 그 아이템의 발사 동작이 대신 돈다; 투사체·부싯돌·뼛가루 전용 동작도 부른다; 양동이·갑옷·보트·가위 등은 아직 안 부른다) |
| `StructureGrowEvent` | `SERVER_DRIVEN` | - | 묘목 성장(자연 성장·뼛가루·발사기 뼛가루; 취소하면 묘목 그대로, 블록 목록을 빼거나 바꿀 수 있다) |
| `BlockDropItemEvent` | `SERVER_DRIVEN` | - | 플레이어가 블록을 부수고 떨어질 아이템이 정해진 뒤 월드에 넣기 전(취소하면 아무것도 안 떨어진다; 목록에서 빼면 그 아이템만 안 떨어진다; BlockBreakEvent 에서 dropItems 를 끄면 부르지 않는다) |
| `BlockPreDispenseEvent` | `SERVER_DRIVEN` | - | 발사기·공급기가 고른 칸을 내보내기 직전(취소하면 아무것도 안 내보내고 스택도 그대로, 실패 소리도 없다; 공급기는 앞에 용기가 없을 때만 부른다) |
| `EntityKnockbackEvent` | `SERVER_DRIVEN` | - | 생물(플레이어 포함)이 밀리기 직전(피해·공격·휩쓸기·방패·폭발·플러그인; 취소하면 밀리지 않고 폭발 패킷의 밀림도 0, 벡터를 바꾸면 그 벡터) |
| `ItemDespawnEvent` | `SERVER_DRIVEN` | - | 바닥 아이템이 나이가 차 사라지기 직전(취소하면 나이를 0 으로 되돌려 처음부터 센다) |
| `ItemMergeEvent` | `SERVER_DRIVEN` | - | 바닥 아이템 둘이 합쳐지기 직전(취소하면 개수도 나이도 그대로) |
| `EntityTransformEvent` | `SERVER_DRIVEN` | - | 몹이 다른 몹으로 바뀌기 직전(좀비류·주민·돼지·호글린·해골 등; 취소하면 옛 몹이 그대로 남고, 장비는 Paper 처럼 이미 새 몹으로 옮겨진 뒤다) |
| `EntityShootBowEvent` | `SERVER_DRIVEN` | - | 활·쇠뇌로 쏜 발사체(취소하면 버리고 쏜 화살은 Paper 처럼 이미 소비된 채, 쇠뇌는 장전도 빈 채; 몹도 부른다) |
| `TargetHitEvent` | `SERVER_DRIVEN` | - | 투사체가 과녁 블록에 맞아 신호 세기를 정한 뒤 켜기 앞(취소하면 신호도 통계·발전 과제도 없다; 세기를 바꾸면 그 세기로 켜지고 발전 과제에도 그 값) |
| `BellRingEvent` | `SERVER_DRIVEN` | - | 종이 울리기 직전(플레이어·투사체·레드스톤 신호; 취소하면 소리·흔들림·통계 없음) |
| `BellRevealRaiderEvent` | `SERVER_DRIVEN` | - | 종이 울려 습격자 하나를 빛나게 하기 직전(취소하면 그 습격자만 빛나지 않는다; 일괄 거르기는 BellResonateEvent 목록) |
| `BlockDispenseArmorEvent` | `SERVER_DRIVEN` | - | 발사기가 앞 생물에게 갑옷을 입히기 직전(취소하면 입히지 않고 아이템을 던진다; 아이템을 바꾸면 스택은 줄지 않고 바뀐 아이템의 다른 발사 동작이 있으면 그것이 대신 돈다) |
| `BlockFertilizeEvent` | `SERVER_DRIVEN` | - | 뼛가루(플레이어·발사기)가 자라게 한 블록 목록(취소하면 아무것도 안 바뀌고 뼛가루는 이미 줄어 있다; 나무면 StructureGrowEvent 와 같은 목록) |
| `SpongeAbsorbEvent` | `SERVER_DRIVEN` | - | 스펀지가 빨아들일 물·해초(취소하면 그대로고 스펀지도 안 젖는다) |
| `PlayerShearBlockEvent` | `SERVER_DRIVEN` | - | 가위로 깎는 호박·벌집(블록·아이템·가위 내구도 그대로) |
| `BlockReceiveGameEvent` | `SERVER_DRIVEN` | - | 진동을 받는 것(취소하면 감지체·워든이 반응하지 않는다) |
| `SculkBloomEvent` | `SERVER_DRIVEN` | - | 스컬크 촉매의 새 덩어리(취소하면 안 생긴다) |
| `TntPrimeEvent` | `SERVER_DRIVEN` | - | TNT 점화(취소하면 TNT 블록이 남는다) |
| `BlockDispenseLootEvent` | `SERVER_DRIVEN` | - | 보상을 내지 않는다(금고에 넣은 열쇠는 이미 쓰였다) |
| `VaultDisplayItemEvent` | `SERVER_DRIVEN` | - | 금고의 전시 아이템을 바꾸지 않는다 |
| `BlockShearEntityEvent` | `SERVER_DRIVEN` | - | 그 동물을 깎지 않고 다음 동물을 본다 |
| `FluidLevelChangeEvent` | `SERVER_DRIVEN` | - | 액체가 그대로이고 그 틱에는 퍼지지 않는다 |
| `SignChangeEvent` | `SERVER_DRIVEN` | - | 표지판 글(취소하면 그대로) |
| `EntityCompostItemEvent` | `SERVER_DRIVEN` | - | 퇴비 아이템, 퇴비통 단계 |
| `PlayerBedEnterEvent` | `SERVER_DRIVEN` | - | 잠자기, 침대 점유. (리스폰 지점은 바닐라처럼 이벤트 앞 단계에서 이미 정해진다. Paper 처럼 못 자는 이유(`result`)가 있어도 불리고, `useBed` ALLOW 는 그 이유를 무시하고 잠든다) |
| `PlayerPickupExperienceEvent` | `SERVER_DRIVEN` | - | 경험치 구슬 줍기, 취소하면 구슬·경험치·대기 시간이 그대로 |
| `PlayerItemMendEvent` | `SERVER_DRIVEN` | - | 수선(구슬 줍기·`applyMending`), 취소하면 고치지 않고 경험치도 안 쓴다 |
| `PlayerStartSpectatingEntityEvent`, `PlayerStopSpectatingEntityEvent` | `SERVER_DRIVEN` | - | 관전 시점(취소하면 시점·텔레포트·패킷 없음) |
| `PlayerKickEvent` | `SERVER_DRIVEN` | - | 연결 |
| `AsyncChatEvent` | `SERVER_DRIVEN` | - | 채팅 방송(스팸 감시는 그대로 센다) |
| `AsyncPlayerSendSuggestionsEvent` | `SERVER_DRIVEN` | - | 자동완성 응답(취소하면 보내지 않음) |
| `PlayerCommandPreprocessEvent` | `SERVER_DRIVEN` | - | 명령 실행 |
| `BlockCauldronLevelChangeEvent` | `SERVER_DRIVEN` | - | 바뀌려던 가마솥 상태 |
| `BlockMoistureChangeEvent` | `SERVER_DRIVEN` | - | 바뀌려던 경작지 습도 |
| `BlockFadeEvent` | `SERVER_DRIVEN` | - | 사라지려던 블록(산호·얼음·불 등) |
| `BlockFormEvent` | `SERVER_DRIVEN` | - | 생기려던 블록(흑요석·눈·번지는 버섯 — `BlockSpreadEvent` 포함) |
| `BrewEvent` | `SERVER_DRIVEN` | - | 병, 재료 |
| `PlayerTeleportEndGatewayEvent` | `SERVER_DRIVEN` | - | 도착 위치, 관문 칸 |
| `GenericGameEvent` | `SERVER_DRIVEN` | - | 알림 반경 |
| `PlayerBedFailEnterEvent` | `SERVER_DRIVEN` | - | 폭발 여부, 메시지 |
| `PlayerLaunchProjectileEvent` | `SERVER_DRIVEN` | - | 아이템 소모 여부 |
| `EntityInteractEvent` | `SERVER_DRIVEN` | - | 블록이 그대로(압력판·밭·레드스톤 광석·스컬크 감지체·큰 흘림잎·거북 알·나무 버튼·주민이 여는 문) |
| `InventoryPickupItemEvent` | `SERVER_DRIVEN` | - | (없음) |
| `HangingPlaceEvent` | `SERVER_DRIVEN` | - | (없음) |
| `PlayerItemDamageEvent` | `SERVER_DRIVEN` | - | (없음, 피해량을 0 이하로 만들면 안 깎인다) |
| `PlayerTakeLecternBookEvent` | `SERVER_DRIVEN` | - | (없음) |
| `PlayerLecternPageChangeEvent` | `SERVER_DRIVEN` | - | (없음, newPage 로 갈 쪽을 바꿈) |
| `EntityToggleGlideEvent` | `SERVER_DRIVEN` | - | (없음, 취소하면 활공 상태가 그대로) |
| `EntityToggleSwimEvent` | `SERVER_DRIVEN` | - | (없음, 취소하면 헤엄 상태가 그대로) |
| `EntityDamageItemEvent` | `SERVER_DRIVEN` | - | (없음, 피해량을 0 이하로 만들면 안 깎인다) |
| `FireworkExplodeEvent` | `SERVER_DRIVEN` | - | (없음, 취소하면 터지지 않고 계속 날아간다) |
| `PlayerTradeEvent` | `SERVER_DRIVEN` | - | (없음, 취소하면 결과가 사라지고 지불 재료는 그대로) |
| `PlayerPurchaseEvent` | `SERVER_DRIVEN` | - | (없음, 플러그인 상인용) |
| `PlayerInsertLecternBookEvent` | `SERVER_DRIVEN` | - | (없음, 책을 바꾸면 그 책이 놓임) |
| `PlayerBucketFillEvent` | `SERVER_DRIVEN` | - | (없음) |
| `PlayerBucketEmptyEvent` | `SERVER_DRIVEN` | - | (없음) |
| `EntityResurrectEvent` | `SERVER_DRIVEN` | - | (없음, 토템이 없으면 처음부터 취소된 채 불리고 취소를 풀면 토템 없이 산다) |
| `PlayerShearEntityEvent` | `SERVER_DRIVEN` | - | (없음, 깎기 전리품 목록은 미지원) |
| `PlayerElytraBoostEvent` | `SERVER_DRIVEN` | - | 아이템 소모 여부 |
| `PlayerArmSwingEvent` | `SERVER_DRIVEN` | - | (없음) |
| `PlayerStatisticIncrementEvent` | `SERVER_DRIVEN` | - | (없음) |
| `PlayerChangeBeaconEffectEvent` | `SERVER_DRIVEN` | - | 주·보조 효과, 지불 소모 여부 |
| `WitchConsumePotionEvent` | `SERVER_DRIVEN` | - | 마신 물약(null 이면 취소) |
| `TurtleStartDiggingEvent` | `SERVER_DRIVEN` | - | 파는 위치 |
| `TurtleLayEggEvent` | `SERVER_DRIVEN` | - | 알 개수(1 미만이면 취소) |
| `EntityPlaceEvent` | `CLIENT_PREDICTED` | - | 개체가 놓이지 않고 손의 아이템을 다시 보낸다 |
| `PlayerCauldronWashEvent` | `CLIENT_PREDICTED` | - | 아이템과 가마솥 물(클라이언트 되돌림) |
| `BlockExtinguishEvent` | `CLIENT_PREDICTED` | - | 켜진 양초(블록을 다시 보낸다) |
| `EntityFireTicksChangeEvent` | `SERVER_DRIVEN` | - | 남은 불 시간 |
| `EntityCollideEvent` | `SERVER_DRIVEN` | - | 그 둘 사이의 밀기 없음 |
| `PlayerOpenBookEvent` | `SERVER_DRIVEN` | - | 읽기 화면이 안 열린다 |
| `PrivateMessageEvent` | `SERVER_DRIVEN` | - | 아무에게도 가지 않는다 |
| `CrafterCraftEvent` | `SERVER_DRIVEN` | - | 제작기 아홉 칸, 결과는 나오지 않는다 |
| `SheepDyeWoolEvent` | `SERVER_DRIVEN` | - | 양털 색, 염료 |
| `BeaconEffectEvent` | `SERVER_DRIVEN` | - | 그 플레이어에게 주는 비콘 효과 |
| `BrewingStandFuelEvent` | `SERVER_DRIVEN` | - | 블레이즈 가루, 연료 |
| `PrepareItemEnchantEvent` | `SERVER_DRIVEN` | - | 제안 세 칸이 모두 비고, 재료는 그대로 |
| `EnchantItemEvent` | `SERVER_DRIVEN` | - | 아이템, 청금석, 경험 레벨, 마법 부여 시드 |
| `EntityUnleashEvent` | `SERVER_DRIVEN` | - | 끈 아이템을 떨구는지. 붙잡은 쪽이나 묶인 쪽이 없어진 때와 다른 차원으로 옮긴 때는 Paper 처럼 취소해도 풀린다 |
| `PlayerLeashEntityEvent` | `SERVER_DRIVEN` | - | (없음, 플레이어의 클라이언트에 끈 상태와 창을 다시 보낸다) |
| `PlayerExhaustionEvent` | `SERVER_DRIVEN` | - | 소모가 쌓이지 않는다 |
| `PlayerRecipeDiscoverEvent` | `SERVER_DRIVEN` | - | 그 조합법만 배우지 않는다. 나머지는 배운다 |
| `PlayerRecipeBookClickEvent` | `SERVER_DRIVEN` | - | 재료를 옮기지 않는다. 클라이언트는 서버의 답을 기다리므로 되돌릴 것이 없다 |
| `PlayerHarvestBlockEvent` | `CLIENT_PREDICTED` | 눌린 블록 | 열매가 남고 아무것도 떨어지지 않는다 |
| `PlayerBucketEntityEvent` | `CLIENT_PREDICTED` | 인벤토리와 엔티티 모습 | 엔티티도 양동이도 그대로다 |
| `RaidTriggerEvent` | `SERVER_DRIVEN` | - | 습격이 생기거나 커지지 않고 습격 징조 효과가 사라진다 |
| `PotionSplashEvent` | `SERVER_DRIVEN` | - | 효과도 깨지는 입자도 없다. 물약은 사라진다 |
| `WaterBottleSplashEvent` | `SERVER_DRIVEN` | - | 적시지 않고 깨지는 입자도 없다. 물약은 사라진다 |
| `LingeringPotionSplashEvent` | `SERVER_DRIVEN` | - | 구름도 깨지는 입자도 없다. 물약은 사라진다 |
| `AreaEffectCloudApplyEvent` | `SERVER_DRIVEN` | - | 아무에게도 걸지 않는다 |
| `ProjectileCollideEvent` | `SERVER_DRIVEN` | - | 뒤이은 ProjectileHitEvent 가 취소된 채 시작한다 |
| `SpawnerSpawnEvent` | `SERVER_DRIVEN` | - | 넣지 않고 스포너는 다음 차례를 기다린다 |
| `TrialSpawnerSpawnEvent` | `SERVER_DRIVEN` | - | 이번에는 넣지 않는다 |
| `EntityZapEvent` | `SERVER_DRIVEN` | - | 바뀌지 않는다 |
| `VillagerCareerChangeEvent` | `SERVER_DRIVEN` | - | 직업이 그대로 남는다 |
| `EntityEnterLoveModeEvent` | `SERVER_DRIVEN` | - | 사랑 모드에 들지 않는다. 먹이는 줄어든다 |
| `EntitySpellCastEvent` | `SERVER_DRIVEN` | - | 주문도 소리도 없다 |
| `BatToggleSleepEvent` | `SERVER_DRIVEN` | - | 지금 상태로 남는다 |
| `PiglinBarterEvent` | `SERVER_DRIVEN` | - | 아무것도 던지지 않는다. 금괴는 돌아오지 않는다 |
| `HorseJumpEvent` | `SERVER_DRIVEN` | - | 앞발을 들지 않는다. 뛰는 움직임은 탄 사람의 클라이언트가 정한다 |
| `StriderTemperatureChangeEvent` | `SERVER_DRIVEN` | - | 떨림이 바뀌지 않는다 |
| `WitchReadyPotionEvent` | `SERVER_DRIVEN` | - | 빈손이 된다 |
| `EntityFertilizeEggEvent` | `SERVER_DRIVEN` | - | 알을 갖지 않고 둘 다 사랑 모드가 풀린다 |
| `ArrowBodyCountChangeEvent` | `SERVER_DRIVEN` | - | 박힌 수가 그대로 남는다 |
| `WhitelistStateUpdateEvent` | `SERVER_DRIVEN` | - | 목록이 그대로다(명령의 답은 성공 문구 그대로) |
| `EntityPushedByAttackEvent` | `SERVER_DRIVEN` | - | 밀리지 않는다 |
| `WitchThrowPotionEvent` | `SERVER_DRIVEN` | - | 물약을 던지지 않는다 |
| `EntityDyeEvent` | `SERVER_DRIVEN` | - | 목줄 색이 그대로고 염료도 줄지 않는다 |
| `WardenAngerChangeEvent` | `SERVER_DRIVEN` | - | 화남 값이 그대로다 |
| `PufferFishStateChangeEvent` | `SERVER_DRIVEN` | - | 이번 틱에는 모양이 바뀌지 않고 다음 틱에 다시 묻는다 |
| `ShulkerDuplicateEvent` | `SERVER_DRIVEN` | - | 새 셜커가 생기지 않는다(원래 셜커는 이미 순간 이동했다) |
| `TameableDeathMessageEvent` | `SERVER_DRIVEN` | - | 주인에게 메시지를 보내지 않는다 |
| `ElderGuardianAppearanceEvent` | `SERVER_DRIVEN` | - | 화면에 나타나지 않는다. 채굴 피로는 걸린다 |
| `EntityLoadCrossbowEvent` | `CLIENT_PREDICTED` | 가방 전체 | 장전하지 않고 화살도 줄지 않는다 |
| `EntityEnterBlockEvent` | `SERVER_DRIVEN` | - | 벌이 들어가지 않고 400틱 동안 다시 들어가려 하지 않는다 |
| `TurtleGoHomeEvent` | `SERVER_DRIVEN` | - | 돌아가기를 시작하지 않는다 |
| `EnderDragonFireballHitEvent` | `SERVER_DRIVEN` | - | 숨결 구름이 생기지 않는다. 화염구는 사라진다 |
| `EnderDragonFlameEvent` | `SERVER_DRIVEN` | - | 숨결 구름이 생기지 않는다 |
| `EnderDragonShootFireballEvent` | `SERVER_DRIVEN` | - | 화염구가 생기지 않는다. 드래곤은 쏜 것으로 치고 다음 행동으로 간다 |
| `PlayerNameEntityEvent` | `SERVER_DRIVEN` | - | 이름이 붙지 않고 이름표도 줄지 않는다 |
| `PlayerShieldDisableEvent` | `SERVER_DRIVEN` | - | 방패를 계속 쓸 수 있다 |
| `PlayerNaturallySpawnCreaturesEvent` | `SERVER_DRIVEN` | - | 그 플레이어 둘레에는 이번 틱에 몹이 저절로 생기지 않는다 |
| `EndermanAttackPlayerEvent` | `SERVER_DRIVEN` | - | 쳐다보지 않은 것으로 친다. 처음부터 취소돼 있으면(바닐라 판정이 아님) 취소를 풀어 화내게 할 수 있다 |
| `EndermanEscapeEvent` | `SERVER_DRIVEN` | - | 순간 이동하지 않는다 |
| `EntityJumpEvent` | `SERVER_DRIVEN` | - | 뛰지 않는다(플레이어가 아닌 엔티티) |
| `EntityPathfindEvent` | `SERVER_DRIVEN` | - | 그 자리로는 길을 찾지 않는다 |
| `ExperienceOrbMergeEvent` | `SERVER_DRIVEN` | - | 두 구슬이 따로 남는다 |
| `SkeletonHorseTrapEvent` | `SERVER_DRIVEN` | - | 함정이 그대로 남아 다음 틱에 다시 살핀다 |
| `SlimeWanderEvent` | `SERVER_DRIVEN` | - | 떠돌며 뛰지 않는다 |
| `SlimeSwimEvent` | `SERVER_DRIVEN` | - | 물·용암에서 떠오르려 뛰지 않는다 |
| `SlimeTargetLivingEntityEvent` | `SERVER_DRIVEN` | - | 그 표적을 쫓지 않는다 |
| `SlimeChangeDirectionEvent` | `SERVER_DRIVEN` | - | 방향을 바꾸지 않는다 |
| `SlimeSplitEvent` | `SERVER_DRIVEN` | - | 작은 슬라임이 나오지 않는다(수도 바꿀 수 있다) |
| `EntityInsideBlockEvent` | `SERVER_DRIVEN` | - | 그 블록의 효과(압력판·철사 덫·선인장·위더 장미·거미줄 …)가 없다. 플레이어의 느려짐은 클라이언트가 스스로 계산해 막지 못한다 |
| `EntityDropItemEvent` | `SERVER_DRIVEN` | - | 아이템이 나오지 않는다 |
| `SheepRegrowWoolEvent` | `SERVER_DRIVEN` | - | 털이 자라지 않는다 |
| `VehicleEntityCollisionEvent` | `SERVER_DRIVEN` | - | 밀거나 태우지 않는다 |
| `PlayerAdvancementCriterionGrantEvent` | `SERVER_DRIVEN` | - | 조건을 채우지 않은 상태로 되돌린다 |
| `PlayerReadyArrowEvent` | `SERVER_DRIVEN` | - | 그 화살을 건너뛰고 다음 화살을 찾는다 |
| `PlayerFlowerPotManipulateEvent` | `CLIENT_PREDICTED` | 클릭한 칸, 그 손 칸 | 심거나 꺼내지 않는다 |
| `PlayerOpenSignEvent` | `SERVER_DRIVEN` | - | 표지판 편집 화면이 열리지 않는다 |
| `PlayerPickItemEvent` | `SERVER_DRIVEN` | - | 칸을 바꾸지 않는다(칸은 서버가 옮긴다) |
| `PrePlayerAttackEntityEvent` | `SERVER_DRIVEN` | - | 피해를 재기 전에 끝난다 |
| `EntityPortalEnterEvent` | `SERVER_DRIVEN` | - | 그 틱에 닿지 않은 것으로 친다(플레이어의 화면 일렁임은 클라이언트가 스스로 그린다) |
| `EntityPortalReadyEvent` | `SERVER_DRIVEN` | - | 대기를 처음부터 다시 센다. 막혀도 재사용 대기가 걸려, 플레이어가 아닌 엔티티는 문에서 벗어났다가 다시 들어와야 한다(Paper 와 같음) |
| `PlayerInteractAtEntityEvent` | `CLIENT_PREDICTED` | 그 손 칸 | 엔티티의 한 지점 클릭(갑옷 거치대 장비 등) |
| `PlayerArmorStandManipulateEvent` | `CLIENT_PREDICTED` | 그 손 칸 | 거치대와 손의 아이템 맞바꾸기 |
| `PlayerTrackEntityEvent` | `SERVER_DRIVEN` | - | 스폰 묶음을 보내지 않는다. 보는 사람 목록에는 남는다(Paper 와 같음) |
| `EntityAirChangeEvent` | `SERVER_DRIVEN` | 남은 공기 | 공기 양 |
| `PlayerPickupArrowEvent` | `SERVER_DRIVEN` | - | 화살 줍기 |
| `VillagerAcquireTradeEvent` | `SERVER_DRIVEN` | - | 그 거래 하나. 다른 거래로 메우지 않는다(Paper 와 같음) |
| `VillagerReplenishTradeEvent` | `SERVER_DRIVEN` | - | 그 거래의 사용 횟수 되돌리기 |
| `PreCreatureSpawnEvent` | `SERVER_DRIVEN` | - | 몹 한 마리. setAbortSpawn 이면 이번 무리 전체 |
| `PreSpawnerSpawnEvent` | `SERVER_DRIVEN` | - | 스포너의 한 마리. 다음 주기는 그대로 기다린다 |
| `PhantomPreSpawnEvent` | `SERVER_DRIVEN` | - | 팬텀 한 마리. setAbortSpawn 이면 이번 무리 전체 |
| `EntityMoveEvent` | `SERVER_DRIVEN` | - | 그 틱의 이동(틱 시작의 자리로 되돌린다) |
| `EntityMountEvent` | `SERVER_DRIVEN` | - | 타는 상태(탈 수 없다) |
| `EntityDismountEvent` | `SERVER_DRIVEN` | - | 타는 상태(자발적 하차만 취소 가능, 죽음·강제 하차는 취소할 수 없다) |
| `VehicleEnterEvent` | `SERVER_DRIVEN` | - | 타는 상태 |
| `VehicleExitEvent` | `SERVER_DRIVEN` | - | 타는 상태 |
| `EntityPortalEvent` | `SERVER_DRIVEN` | - | 엔티티 위치·차원 |
| `EntityTeleportEvent` | `SERVER_DRIVEN` | - | 엔티티 위치·월드·탈것 상태(탈것에서도 내리지 않는다). 차원문으로 건너는 중이면 차원문 안에 그대로 남는다 |
| `EntityPortalExitEvent` | `SERVER_DRIVEN` | - | 이 이벤트에서 바꾼 도착 위치·도착 속도(이동 자체는 막지 않는다 — Paper 와 같다) |
| `PlayerPortalEvent` | `SERVER_DRIVEN` | - | 플레이어 위치·차원(리스폰 패킷이 나가지 않는다) |
| `PortalCreateEvent` | `SERVER_DRIVEN` | - | 원인별: FIRE=지옥문 틀 안이 비어 있다, NETHER_PAIR=도착 지옥문이 만들어지지 않아 이동이 실패한다, END_PLATFORM=엔드 도착 발판이 없다 |
| `WeatherChangeEvent` | `SERVER_DRIVEN` | - | 비가 바뀌지 않는다(값이 같으면 이벤트 자체가 없다). 자연 순환·/weather·밤 건너뛰기·플러그인 API 모두 |
| `ThunderChangeEvent` | `SERVER_DRIVEN` | - | 천둥이 바뀌지 않는다. 원인 구성은 WeatherChangeEvent 와 같다 |
| `TimeSkipEvent` | `SERVER_DRIVEN` | - | 시각이 그대로(/time·API)이고, 밤 건너뛰기는 깨우기도 하지 않는다. skipAmount 를 고치면 그만큼만 건너뛴다 |
| `LightningStrikeEvent` | `SERVER_DRIVEN` | - | 번개가 월드에 들어가지 않는다(삼지창은 소리 효과만 남는다). 명령·API·스포너 번개는 EntitySpawnEvent 대신 이 이벤트가 온다 |
| `WorldUnloadEvent` | `SERVER_DRIVEN` | - | 월드가 그대로 올라와 있고 `unloadWorld` 는 false |
| `PlayerEditBookEvent` | `SERVER_DRIVEN` | - | 책 내용·서명 |
| `PlayerFishEvent` | `SERVER_DRIVEN` | - | 낚시찌 연결·낚싯대 내구도 |
| `LootGenerateEvent` | `SERVER_DRIVEN` | - | 전리품 컨테이너 채우기(굴린 뒤·쪼개기 전 발사, 취소하면 칸 그대로) |
| `LootableReplenishEvent` | `SERVER_DRIVEN` | - | 전리품 용기 다시 채우기(lootables.auto-replenish, 털 수 없으면 취소된 채로 시작, 취소하면 채우지 않음) |
| `StructuresLocateEvent` | `SERVER_DRIVEN` | - | 구조물 찾기(취소하면 못 찾은 것, 답을 정하면 찾지 않고 그 답) |
| `StructureStartEvent` | `SERVER_DRIVEN` | - | 월드 생성의 구조물 시작점(취소하면 그 구조물이 생기지 않고, 다른 후보로 바뀌지도 않는다. 거절은 월드에 남는다) |
| `WorldBorderCenterChangeEvent` | `SERVER_DRIVEN` | - | 월드 경계 중심 바꾸기(취소하면 중심 그대로, 처리기가 고친 새 중심이 쓰임) |
| `WorldBorderBoundsChangeEvent` | `SERVER_DRIVEN` | - | 월드 경계 크기 바꾸기(취소하면 크기 그대로, 고친 새 크기·시간이 쓰임) |
| `PlayerHandshakeEvent` | `SERVER_DRIVEN` | - | 로그인(끊기 패킷만 나가고 Player 도 만들어지지 않는다) |
| `FunctionExecuteEvent` | `SERVER_DRIVEN` | - | 데이터 팩 함수 본문 실행(통째로 건너뜀) |
| `GameRuleChangeEvent` | `SERVER_DRIVEN` | - | /gamerule 규칙 값(명령은 성공하고 지금 값을 알린다, 값 바뀜 처리는 지금 값으로 한 번 돈다) |
| `FunctionCommandEvent` | `SERVER_DRIVEN` | - | 함수 안 명령 한 줄 실행(그 줄만 건너뜀) |
| `ServerListPingEvent` | `SERVER_DRIVEN` | - | 서버 목록 응답(취소면 응답 없이 연결을 닫는다) |
| `ServerCommandEvent` | `SERVER_DRIVEN` | - | 콘솔 명령 실행 |
| `RemoteServerCommandEvent` | `SERVER_DRIVEN` | - | RCON 명령 실행(취소면 빈 응답) |
| `AsyncTabCompleteEvent` | `SERVER_DRIVEN` | - | 자동완성 응답(취소·후보 없는 handled 면 응답 없음, 콘솔은 명령 트리 후보만) |
| `AsyncPlayerSendSuggestionsEvent` | `SERVER_DRIVEN` | - | 후보를 만든 뒤 보내기 직전(취소면 응답 없음, 후보가 비면 취소된 채로 불린다) |

## 5. 알려진 한계

- **웅크림·달리기**: 클라이언트 입력이라 서버가 화면을 되돌릴 수 없다. 취소하면 클라이언트는 웅크린 채 보이고 서버는 서 있다고 안다. Paper 도 같다.
- **부싯돌·불 붙이기**: 취소해도 내구도 1이 닳는다(CraftBukkit 동작 그대로). 규칙 1의 유일한 의도적 예외다.
- **블록 엔티티**: 갱신 패킷이 있는 블록 엔티티(표지판·배너·머리·침대·시련 생성기 등)만 다시 보낸다. 나머지(상자 내용 등)는 열 때 따로 보낸다.
- **활·쇠뇌 여러 발**: 한 발이라도 나가면 정상 처리하고, 전부 취소됐을 때만 탄약·장전을 되돌린다.
- 클라이언트 모드가 서버 몰래 상태를 바꾸는 경우(예: 모드가 만든 칸 변화)는 계약 밖이다.

## 6. 시험

- `CancelResyncE2ETest`: 진짜 `ConnectionHandler` + 플러그인으로 클라이언트 패킷을 넣고, 나간 패킷과 서버 상태를 본다. 되돌리기 코드를 빼면 11개가 실패함을 확인했다.
- `CancelContractTest`: 취소 가능 이벤트가 표에 모두 있고, 표의 시험이 실제로 있으며, 이 문서 표와 종류가 같은지 검사한다.
- 서버 주도 이벤트는 기존 `PluginApi*Test`, `FurnaceBlockEntityTest`, `PlayerSleepingTest` 가 맡는다.
- 실제 클라이언트로만 볼 수 있는 화면(고스트 블록·아이템이 정말 사라지는지)은 `docs/user-todo.md` 의 "플러그인 취소 화면" 항목.
