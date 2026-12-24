# Bukkit·Paper 플러그인 호환 어댑터 (H1)

`furnace-compat-paper` 모듈은 `plugin.yml`(또는 `paper-plugin.yml`)로 만든 Bukkit·Paper 플러그인 jar 를 Furnace 위에서 로드·실행한다. 이 문서는 **1차(H1)** 의 범위다: 로더, `org.bukkit` API 의 일부, 이벤트 24종. 명령·스케줄러(H2), 아이템·인벤토리·블록·엔티티 어댑터(H3, 아래 "H3" 절), 실제 플러그인 시험(H4)과 NMS·CraftBukkit(H5~H7)은 뒤 묶음이다. CraftBukkit 어댑터(H6 — Bukkit 구현 클래스가 `org.bukkit.craftbukkit.*` 의 `CraftServer`·`CraftWorld`·`CraftEntity`·`CraftPlayer`·`CraftItemStack` 이고 `getHandle()` 이 NMS shim 을 준다, 버전 접미사 `v1_21_R1` 이름도 풀린다)는 [`compat-h6-2026-11-07.md`](../feature-parity/compat-h6-2026-11-07.md).

## 켜고 끄기

`furnace.properties` 의 `plugins.compat.bukkit`(기본 켜짐). 끄면 전처럼 Bukkit jar 를 "건너뛴다"는 경고만 남긴다. 서버 단일 jar(`fatJar`)에 이 모듈이 들어 있다. 모듈이 클래스패스에 없으면(다른 방식으로 서버를 붙일 때) 켜져 있어도 어댑터가 없는 것과 같다.

## 어디에 넣나

`plugins/` 와 `plugins/bukkit-plugins/` 둘 다 읽는다(설명 파일이 `furnace-plugin.*` 이면 Furnace 플러그인, `plugin.yml`·`paper-plugin.yml` 이면 Bukkit 플러그인). 두 설명 파일이 모두 있으면 Furnace 쪽이 이긴다. 플러그인 데이터 폴더는 `plugins/<이름>/`(Bukkit 과 같다).

## 구조

서버는 `PluginFormat`(furnace-api) 서비스 인터페이스만 안다. 호환 모듈이 `META-INF/services` 로 `CompatFormat` 을 내놓는다.

- `CompatFormat` — 설명 파일 해석. `paper-plugin.yml` 의 `dependencies.server.<이름>.load(BEFORE/AFTER/OMIT)·required` 를 Furnace 의 `depend/softdepend/loadbefore` 로 옮긴다. `api-version` 이 1.21.1 보다 새로우면(예 1.21.4) 로드를 거절한다(서버의 `ApiVersion` 검사와 같은 뜻). `api-version` 이 없으면 경고 후 로드(옛 플러그인). 플러그인 이름이 `bukkit`·`minecraft`·`mojang`·`spigot`·`paper`(대소문자 무시)이거나 공백이 들어 있으면 Paper 처럼 불러오지 않는다(`Restricted name, cannot use … as a plugin name.`). 예약 이름은 Furnace 플러그인 설명 파일도 같이 거부한다(`PluginDescription.RESERVED_NAMES` — 이름공간이 바닐라·서버와 겹친다).
- `BukkitPluginAdapter` — Bukkit `JavaPlugin` 한 개를 감싸는 `FurnacePlugin`. `onLoad/onEnable/onDisable` 를 그대로 잇고, 꺼질 때 `HandlerList.unregisterAll` 을 한다.
- `EventBridge`·`Mappings` — Furnace 이벤트 ↔ Bukkit 이벤트. Bukkit 처리기가 등록될 때 해당 Furnace 이벤트를 (플러그인, 우선순위)마다 버스에 구독한다. Furnace 이벤트 하나에 Bukkit 이벤트 객체는 짝마다 하나만 만들어(이벤트의 붙임 칸 `EventSlot` 에 붙인다 — 전역 잠금 없음, T-032) 나눠 쓰고, 처리기가 바꾼 값(취소·메시지·피해량 등)은 Furnace 이벤트에 되돌려 쓴다.
- `Compat*` — `Player/World/Block/Entity/Server/Chunk/CommandSender` 의 Bukkit 보기. 값은 호출 때마다 Furnace 객체에서 읽는다(복사해 두지 않는다).

우선순위(LOWEST~MONITOR), `ignoreCancelled`, 취소 전달은 Furnace 버스가 지킨다. 같은 우선순위의 Furnace 고유 플러그인과는 등록 순이다.

## 지원하는 이벤트 (49)

| Bukkit | Furnace | 되돌려 쓰는 값 |
|---|---|---|
| `PlayerJoinEvent` / `PlayerQuitEvent` | 같은 이름 | 입·퇴장 메시지 |
| `PlayerKickEvent` | `PlayerKickEvent` | 사유, 취소 |
| `AsyncPlayerChatEvent` | `AsyncChatEvent` | 메시지, 서식(`setFormat`), 취소 |
| `PlayerCommandSendEvent` | `PlayerCommandSendEvent` | 빼낸 최상위 명령 이름(클라이언트 명령 트리에서 사라진다). 접속(구독자가 있으면 `PlayerJoinEvent` 뒤 — Paper 와 같은 순서, 접속 트리는 걸러서 한 번만)·권한 변경·명령 등록 변경·`updateCommands` 때. 언제나 전역 스레드. 더한 이름은 무시(Paper 와 같다) |
| `com.destroystokyo.paper.event.server.AsyncTabCompleteEvent` | `AsyncTabCompleteEvent` | 후보 문자열·handled·취소. 플레이어 Tab 과 콘솔 입력줄(콘솔은 Paper 처럼 덮어쓰지 않고 명령 트리 후보 뒤에 handled 후보를 덧붙인다). Adventure 판 `Completion`·`completions()` 는 없다(NoSuchMethodError) |
| `PlayerMoveEvent` / `PlayerTeleportEvent` | 같은 이름 | 취소. `PlayerMoveEvent` 는 CraftBukkit 간격(거리² > 1/256 또는 회전 합 > 10°, 시선만 돌려도 발화)으로 온다 |
| `PlayerRespawnEvent` | 같은 이름 | 부활 위치(다른 월드 포함), 까닭·깃발 |
| `PlayerChangedWorldEvent`, `PlayerGameModeChangeEvent`, `PlayerToggleSneak/Sprint/FlightEvent` | 같은 이름 | 취소 |
| `PlayerCommandPreprocessEvent` | 같은 이름 | 명령 문자열, 취소 |
| `PlayerLevelChangeEvent`, `PlayerExpChangeEvent` | 같은 이름 | 경험치 양 |
| `PlayerItemMendEvent` | 같은 이름 | 수선으로 고치기 직전(구슬 줍기·`Player#applyMending`/`giveExp(n, true)`). 고칠 양을 바꾸거나 취소할 수 있고, 쓴 경험치는 처음 값 그대로 뺀다(Paper 와 같음) |
| `PlayerStartSpectatingEntityEvent`, `PlayerStopSpectatingEntityEvent` (Paper) | 같은 이름 | 관전 시점이 바뀌기 직전(관전 대상 클릭·/spectate·`setSpectatorTarget`·웅크리기 복귀), 취소하면 시점 그대로. 시점 이동 보정 텔레포트는 `PlayerTeleportEvent`(원인 SPECTATE)로 거친다 |
| `PlayerExpCooldownChangeEvent` | 같은 이름 | 구슬 줍기 쿨다운이 바뀌기 직전(구슬 줍기·`setExpCooldown`), 새 쿨다운 바꾸기. 틱마다 줄 때는 안 불린다(Paper 와 같다) |
| `BlockBreakEvent` | `BlockBreakEvent` | 취소 (플레이어가 깬 것만) |
| `BlockPlaceEvent` | `BlockPlaceEvent` | 취소 또는 `setBuild(false)`(둘 다 막는다), 플레이어가 놓은 것만. `getBlockPlaced()` 가 놓일 상태를 보인다([아래](#세계-변화·스폰·버리기-이벤트-o12-h1-2026-11-12)) |
| `BlockGrowEvent` / `BlockFadeEvent` | 같은 이름 | 취소. `getNewState()` 는 바뀐 뒤 스냅숏 |
| `BlockExplodeEvent` | `BlockExplodeEvent` | 취소, `blockList()` 편집(`yield` 는 읽기만) |
| `com.destroystokyo.paper.event.block.BlockDestroyEvent` | `BlockDestroyEvent` | 취소·`setEffectBlock`·`setPlayEffect`·`setWillDrop`·`setExpToDrop`. 서버가 블록을 부수는 모든 길(NMS `Level#destroyBlock` 자리 — 받침 잃은 선인장, 엔티티·명령·플러그인 `destroyBlock` 등, 플레이어 손 부수기는 아님). 처리기가 있으면 Paper 처럼 경험치를 이벤트 전에 먼저 뽑는다(T-224). 효과 블록을 null·남의 구현으로 바꾸면 Paper 는 예외로 터지고 Furnace 는 효과 블록을 그대로 둔다 |
| `EntityExplodeEvent` | `EntityExplodeEvent` | 취소, `blockList()` 편집(`yield` 는 읽기만) |
| `BlockPistonExtendEvent` / `BlockPistonRetractEvent` | 같은 이름 | 취소 |
| `BlockFormEvent` / `BlockSpreadEvent` (처리기 목록은 각각 따로) | 같은 이름 | 취소 |
| `ProjectileHitEvent` | `ProjectileHitEvent` | 취소 |
| `EntitySpawnEvent`(`ItemSpawnEvent`·`CreatureSpawnEvent` 같은 처리기 목록) | `EntitySpawnEvent` 와 하위 | 취소 |
| `PlayerDropItemEvent` | `PlayerDropItemEvent` | 취소(아이템은 인벤토리로 돌아간다) |
| `EntityDamageEvent` | 같은 이름 | 피해량, 취소 |
| `PluginEnableEvent` / `PluginDisableEvent` | 같은 이름 | — (Bukkit 플러그인만 알린다) |
| `ServerCommandEvent` | 같은 이름 | 명령 문자열, 취소 |
| `ServerLoadEvent` | 같은 이름 | — |
| `WorldLoadEvent`, `WorldUnloadEvent`, `ChunkLoadEvent`, `ChunkUnloadEvent` | 같은 이름 | 월드 내림 취소(`WorldUnloadEvent` 만) |
| `PlayerRegisterChannelEvent` / `PlayerUnregisterChannelEvent` (처리기 목록은 `PlayerChannelEvent`) | `PlayerChannelEvent` | — (연결 스레드) |
| `PlayerInteractEvent` | 같은 이름 | 취소 — 두 결과(블록 쓰기·아이템 쓰기)를 하나로 합친다(아래) |
| `PlayerItemHeldEvent` | 같은 이름 | 취소 |
| `BlockPhysicsEvent`, `BlockFromToEvent`, `BlockBurnEvent`, `BlockIgniteEvent`, `LeavesDecayEvent` | 같은 이름 | 취소 |
| `BlockRedstoneEvent` | 같은 이름 | 새 세기 |
| `io.papermc.paper.event.block.BlockLockCheckEvent` | `BlockLockCheckEvent` | 결과(`ALLOW`·`DEFAULT`·`DENY`), 따로 정한 열쇠(`setKeyItem`·`resetKeyItem`). 용기·신호기를 열 때 잠기지 않았어도 불리고, 큰 상자는 반쪽마다(type=right 부터). 기본 열쇠는 누를 때 주 손. Adventure 판 알림 글·소리(`getLockedMessage`·`setLockedSound`·`denyWithMessageAndSound`)는 없다(NoSuchMethodError) — Furnace 이벤트의 `setLockedMessage`·`setLockedSound` 를 쓴다 |
| `FurnaceBurnEvent` | 같은 이름 | 태우는 시간, 불붙음, 취소 |
| `FurnaceSmeltEvent` (처리기 목록은 `BlockCookEvent`) | `FurnaceSmeltEvent` | 결과 아이템, 취소 |
| `CraftItemEvent` (처리기 목록은 `InventoryClickEvent` — 클릭 처리기도 받는다) | `CraftItemEvent` | 취소. `getRecipe()` 는 키(`Keyed`)와 결과만 아는 레시피 |
| `PrepareItemCraftEvent` | 같은 이름 | 결과 칸(`getInventory().setResult`) |
| `PrepareAnvilEvent` (처리기 목록은 `PrepareInventoryResultEvent`) | `PrepareAnvilEvent` | 결과, 비용(`getView().setRepairCost`) |
| `PrepareItemEnchantEvent` · `EnchantItemEvent` (`org.bukkit.event.enchantment`) | 같은 이름 | 제안 세 칸, 취소 · 부여할 마법·비용, 취소 |
| `BrewEvent` · `BrewingStandFuelEvent` | 같은 이름 | 결과 목록(`getResults`), 취소 · 연료 횟수·소모 여부, 취소 |
| `InventoryMoveItemEvent` | 같은 이름 | 옮길 아이템, 취소 |

인벤토리 창 이벤트(클릭·끌기·열기·닫기, 닫힌 까닭 `getReason()`)와 위 결과 이벤트의 상세·Paper 와 다른 점: [`compat-h4d-inventory-events-2026-11-12.md`](../feature-parity/compat-h4d-inventory-events-2026-11-12.md).

**PlayerInteractEvent 의 취소(FAWE 묶음, 2026-11-11).** Bukkit 은 결과가 둘이다: `useInteractedBlock()`(블록이 없으면 처음부터 DENY — 그래서 공기 클릭은 `isCancelled()` 가 처음부터 true)와 `useItemInHand()`. Furnace 서버 이벤트는 취소 하나라 CraftBukkit 이 결과를 읽는 방식대로 합친다: 공기 클릭은 아이템 쓰기만, 왼쪽 블록 클릭은 블록 쓰기 DENY 거나 (창조 모드가 아닐 때) 아이템 쓰기 DENY 면 — CraftBukkit 은 캐기 시작에서 블록 DENY 를 보고, 창조 모드면 바로 부수고, 아니면 아이템 DENY 를 본다 — 막고, 오른쪽 블록 클릭은 둘 중 하나라도 DENY 면 막는다(`PHYSICAL` 은 CraftBukkit 처럼 블록 쓰기만 본다). 마지막은 "블록만 막고 아이템은 쓰기"(예: 보호 구역 상자는 막고 음식은 먹기)를 나눠 하지 못해 더 막는 쪽을 고른 것이다 — Paper 와 다른 점. 빈 손이면 `getItem()` 은 null, 공기 클릭의 면은 `SOUTH`(CraftBukkit 과 같다). 클릭한 점(`getClickedPosition`·`getInteractionPoint`)은 서버 이벤트가 알리지 않아 null, `PHYSICAL`(압력판 밟기)은 아직 오지 않는다.

오른쪽 블록 클릭에서 CraftBukkit 과 실제로 결과가 달라지는 조합은 둘이다. 블록 DENY + 아이템 DEFAULT(흔한 보호 플러그인 꼴)와 `setCancelled(true)` 는 같다.

| 플러그인이 건 값 | CraftBukkit | Furnace |
|---|---|---|
| 블록 ALLOW/DEFAULT + 아이템 DENY | 상자·문은 열리고 아이템만 안 쓰임 | 둘 다 안 됨 |
| 블록 DENY + 아이템 ALLOW | 블록은 안 쓰이고 아이템은 쓰임(보호 구역에서 음식 먹기·진주 던지기 허용) | 둘 다 안 됨 |

**세계 변화·스폰·버리기 이벤트 (O12 H1, 2026-11-12).** 서버가 이미 내던 여섯 이벤트가 목록에서 빠져 있어 Bukkit 보호·기록 플러그인(WorldGuard·GriefPrevention·CoreProtect 류)이 설치·자람·사라짐·폭발·스폰·버리기를 막지도 기록하지도 못했다. 이제 잇는다. 규칙은 CraftBukkit/Paper 1.21.1 기준이다.

- `BlockPlaceEvent`: 막는 것은 `isCancelled()` 이거나 `canBuild()` 가 거짓일 때다(`CraftEventFactory.callBlockPlaceEvent`). 푸는 쪽(Furnace 처리기가 취소를 풀면)은 둘 다 되돌린다. CraftBukkit 은 블록을 놓은 *뒤에* 부르고 Furnace 는 *전에* 부르므로 `getBlockPlaced()` 는 "놓일 블록"(종류·속성)을 보이게 만든 블록이다 — 이벤트가 끝나도 그 상태를 계속 보이므로 취소된 뒤에도 월드의 원래 블록으로 돌아가지 않는다(Paper 는 되돌린 뒤 월드를 읽는다). 이벤트 처리기 안에서 `world.getBlockAt(x, y, z)` 로 그 칸을 다시 읽으면 아직 놓기 전이라 원래 블록이다(CraftBukkit 은 놓인 블록) — 보호 플러그인이 쓰는 이벤트 자신의 블록은 놓일 상태다. `getBlockReplacedState()` 는 그 자리의 원래 상태(소유 스레드에서 읽어 알린다), `getItemInHand()` 는 놓는 손의 아이템 복사본, `getHand()` 는 `HAND`/`OFF_HAND`. 침대·문처럼 두 칸을 놓는 `BlockMultiPlaceEvent` 는 아직 없다(한 칸 이벤트로 온다).
- `BlockGrowEvent`·`BlockFadeEvent`: `getNewState()` 는 이벤트 시점 스냅숏(`CompatBlockState`). `update()` 는 Paper 처럼 종류가 같을 때만(또는 `force`) 월드에 쓴다. 블록 엔티티 내용은 스냅숏에 담지 않는다.
- `BlockExplodeEvent`: `blockList()` 는 Paper 처럼 서버 목록의 뒤에서부터·공기를 뺀 목록이다. 고치면 서버가 그 목록 순서로 따른다(Paper 와 같다 — 넣은 칸도 부서진다. 고치지 않았으면 서버는 바닐라 목록 그대로). `getYield()`·`getExplosionResult()` 는 읽을 수 있고(DESTROY_WITH_DECAY 는 1/반지름) `setYield` 는 서버가 적용하지 않는다. `getExplodedBlockState()` 는 터진 블록 종류의 기본 상태다(속성은 서버가 알리지 않는다).
- `EntitySpawnEvent`: 서버의 하위 이벤트가 같은 처리기 목록으로 온다 — 아이템은 `ItemSpawnEvent`(`getEntity()` 가 `Item`), 살아 있는 것은 `CreatureSpawnEvent`(`getSpawnReason()`), 투사체 등은 `EntitySpawnEvent`. 플레이어는 Bukkit 도 이 이벤트를 내지 않는다.
- `PlayerDropItemEvent`: CraftBukkit 순서대로 던질 아이템 엔티티(속도·난수까지)를 만든 뒤 이벤트를 부르고, 취소하면 엔티티는 들어가지 않고 아이템은 인벤토리로 돌아간다. 구독자가 없으면 이전과 같이 난수를 쓰지 않는다. `getItemDrop()` 은 `Item`(`CraftItem`)이고 `getItemStack()`·`getPickupDelay()` 는 읽기만 된다 — `setItemStack`·`setPickupDelay` 는 `UnsupportedFeature`(Furnace 핸들에 쓰는 길이 아직 없다).

**보호 이벤트 여섯 (T-040a, 2026-11-13).** 어댑터에 클래스가 없어 보호 플러그인이 폭발·피스톤·퍼짐·투사체를 막지 못했다. 규칙은 Paper 기준이다.

- `EntityExplodeEvent`: `BlockExplodeEvent` 와 같다 — `blockList()` 는 Paper 처럼 서버 목록의 뒤에서부터·공기를 뺀 목록이고(처리기가 고치지 않았으면 서버는 바닐라 목록 그대로), 고치면 서버가 그 목록(순서 포함)으로 부수고, 취소하면 블록·불·패킷이 모두 없다. `getYield()`(DESTROY_WITH_DECAY 는 1/반지름)·`getExplosionResult()` 는 읽기만, `setYield` 는 서버가 적용하지 않는다.
- `BlockPistonExtendEvent`/`BlockPistonRetractEvent`: `getBlocks()` 는 밀리거나 부서질 블록(바꿀 수 없는 목록). `getDirection()` 은 Paper 가 넘기는 값 그대로 — 확장은 피스톤이 바라보는 쪽, 블록을 끄는 수축은 그 반대(미는 방향), 끌 블록이 없는 수축(일반 피스톤)은 바라보는 쪽이다.
- `BlockFormEvent`(콘크리트 굳음·흑요석·조약돌·현무암)/`BlockSpreadEvent`(잔디·균사체·버섯·덩굴·불): 둘 다 `BlockGrowEvent` 의 하위 클래스지만 처리기 목록이 각자라 서로의 처리기에는 오지 않는다(Bukkit 과 같다). `getNewState()` 는 이벤트 시점 스냅숏.
- `ProjectileHitEvent`: `getEntity()` 는 `org.bukkit.entity.Projectile`(새로 둠 — 종류 서브 인터페이스 `Arrow`·`Snowball` 등은 아직 없다). `getShooter()` 는 Furnace 원인 사슬의 SHOOT 항목에서 읽는다 — 플레이어는 늘, 그 밖의 쏜 엔티티는 투사체의 월드에서 UUID 로 찾는다(T-040b, `World#entityByUuidNow`/`entityByUuid` — 틱 스레드에서는 그 엔티티를 가진 region 에서만 보여 서버의 투사체 주인 찾기와 같은 답이고, 그 밖의 스레드는 소유 region 의 답을 최대 `furnace.compat.entityLookupWaitMillis`(기본 1000ms) 기다린다. 실행 이력·캐시와 상관없다. Paper 는 곧바로 돌려주므로, Netty 스레드(ProtocolLib 수신기 등)에서 부르면 부를 때마다 최대 한 틱쯤 막힐 수 있다 — 그런 곳에서는 부르지 말 것), 디스펜서가 쏜 것은 null. `setShooter`·`launchProjectile`(Paper 의 Consumer 판 포함)·`hasLeftShooter`·`hitEntity` 등은 `UnsupportedFeature`.
- `EntityChangeBlockEvent`(T-040b): 서버가 Paper 1.21.1 과 같은 자리에서 낸다(떨어지는 블록 시작·착지, 엔더맨 들기·놓기, 좀벌레, 양·염소 풀 먹기, 주민 농사·퇴비통, 개구리 알, 벌·벌집, 여우·동굴 덩굴 열매, 토끼, 거북 알, 위더, 파괴수, 번개, 투사체가 맞힌 블록(후렴꽃·장식 단지·뾰족 점적석·TNT), 가루눈, 수련잎, 레드스톤 광석, 큰 흘림잎, 밭 밟기, 도구·꿀벌집 조각·물병·엔더의 눈·케이크·퇴비통 손 쓰기 등 — 표는 `docs/feature-parity/context-notes/2026-11-14-t040b-entity-change-block.md`). 문 부수기는 하위 `EntityBreakDoorEvent`(처리기 목록을 같이 쓴다). 취소만 오간다(바뀔 상태는 Bukkit 에서도 못 고친다). `mobGriefing` 이 막는 자리(양·파괴수 작물·가루눈 불)는 Paper 처럼 취소된 채로 와서 처리기가 풀 수 있다. `getBlockData()` 는 사본.
- `Bukkit.getEntity(UUID)`·`Server#getEntity(UUID)`·`World#getEntity(UUID)`: 위 getShooter 와 같은 규칙으로 찾는다.

**리스너 통째 탈락 방지 (T-040a).** 리스너 클래스의 메서드 서명을 읽다가 없는 클래스(`NoClassDefFoundError`, 대개 어댑터에 없는 이벤트)를 만나면 Bukkit·Paper 는 그 리스너 클래스를 통째로 버린다(Paper 에서는 그 클래스가 다 있어 일어나지 않는 일). Furnace 는 이때만 클래스 파일을 ASM 으로 읽어 `@EventHandler` 메서드를 하나씩 풀고(`ListenerFallback`), 매개변수 형이 풀리는 것만 `MethodHandles.privateLookupIn(...).findVirtual` 로 등록한다 — 우선순위·`ignoreCancelled`·비공개·정적·부모 클래스의 공개 처리기까지 `getMethods()` 와 같은 가시성이다(자식의 주석 없는 덮어쓰기가 부모 처리기를 가리는 것도 같다). 건너뛴 처리기의 이름과 없는 클래스는 한 줄 경고에 남는다. 정상 경로(서명이 다 풀리는 리스너)는 그대로다. 인터페이스 default 메서드의 `@EventHandler` 도 같은 규칙으로 찾는다.

**클래스만 있고 아직 알리지 않는 이벤트.** `BlockCanBuildEvent`·`BlockExpEvent`·`NotePlayEvent`. (`WorldInitEvent` 는 T-141 E4d 부터 추가 월드에도 `WorldLoadEvent` 바로 앞에 알린다. 기동 때 기본 차원은 아래 "기동 순서" 대로다.) 리스너 클래스 하나에 이 이벤트 처리기가 섞여 있어도 나머지 처리기는 등록되도록 클래스를 두었다(Bukkit 은 리스너 클래스의 모든 처리기 서명을 한꺼번에 읽어서, 클래스 하나가 없으면 리스너 전체가 빠진다). 처리기를 달면 플러그인·이벤트마다 한 번 "이 이벤트는 아직 알리지 않는다" 경고를 남긴다(`EventBridge.isKnownButNotFired`).

플러그인이 만든 자기 이벤트는 `PluginManager#callEvent` 로 그대로 돈다(Furnace 이벤트와 이어지지 않는 순수 Bukkit 이벤트).

## 기동 순서·대화·Spigot 설정 (2026-11-14, 시작 로그 FAWE·ProtocolLib 묶음)

**기동 순서.** Paper 처럼 모든 플러그인의 `onLoad` 와 `load: STARTUP` 플러그인의 `onEnable` 은 월드보다 먼저다. 이 동안 `Bukkit.getWorlds()` 는 빈 목록이고 `Bukkit.getWorld(..)` 는 null 이다. STARTUP 켜기가 끝나면(없으면 나머지 플러그인을 켜기 직전) 기본 차원(overworld·nether·end, 데이터 팩 차원 포함) 하나씩 목록에 넣으며 `WorldInitEvent` 를 알리고, 다 넣은 뒤 차례로 `WorldLoadEvent` 를 알린 다음 `POSTWORLD`(기본) 플러그인을 켠다(Paper `MinecraftServer.loadWorld0` 순서). 받는 것은 그때 처리기를 단 플러그인(onLoad 에서 단 것·STARTUP 플러그인)뿐이다. `worlds.autoload` 추가 월드는 그 뒤 보이게 되며 `WorldInitEvent`·`WorldLoadEvent` 를 한 번씩 받는다. Furnace 의 월드는 이때 이미 올라와 있으므로 순서만 Paper 와 같게 보여 준다. 이 덕에 FAWE·ProtocolLib 등이 "서버 리로드 감지" 오탐을 내지 않는다. 그 밖의 플랫폼(Furnace 플러그인)은 영향이 없다(`PluginFormat#beforePluginsLoad`·`enablesBeforeWorlds`·`worldsReady`).

**대화(`org.bukkit.conversations`).** Bukkit 대화 API 전체(숫자 대답은 Paper 처럼 commons-lang3 3.14.0 `NumberUtils` 규칙)(`Conversation`·`ConversationFactory`·각종 `Prompt`·취소자·접두사)를 둔다. 플레이어가 대화 중이면 채팅 입력은 채팅 이벤트·방송 없이 대화로 가고(Paper `broadcastChatMessage` 와 같은 자리: 빈 메시지 무시, 스팸 계산은 그대로), 모달 대화 중에는 `sendMessage` 가 숨겨진다(`sendRawMessage` 는 보인다). 콘솔도 `ServerCommandEvent` 뒤에 대화가 입력을 가져간다. 대화 처리는 Paper 처럼 전역 스레드(Bukkit 주 스레드)에서 돈다. Furnace API 쪽 다리는 `Player#chatInputHandler`·`Furnace#consoleInputHandler`.

**`org.spigotmc.SpigotConfig`.** 플러그인들이 "Spigot 위에서 도는가" 를 이 클래스의 존재로 판별한다(ProtocolLib 업데이트 확인 등). `bungee` 는 서버 설정 `bungeecord`, `config` 는 그 값만 담은 YAML 이다.

**다른 버전 NMS 탐색 잡음.** 플러그인이 다른 버전 어댑터(`v1_20_R3`, `v26_1` 같은 이름)를 정의·호출하는 것은 버전 고르기라 DEBUG 로 내린다. 플러그인이 켜지는 동안(onLoad·onEnable) 리플렉션으로 찾다가 없는 NMS 클래스(대개 Paper 1.21.1 에도 없는 것)는 켜기가 끝날 때(실패했거나 켜기 전에 꺼졌으면 끌 때) WARN 한 줄로 모아 보인다.

## 지원하지 않는 것과 실패 방식

Furnace 이벤트가 알리지 않는 값은 지어내지 않는다. 읽기는 정직한 기본값(예: 순간이동 원인 `UNKNOWN`), 쓰기는 `UnsupportedFeature`(= `UnsupportedOperationException`)로 무엇이 없는지 말하며 던진다. 예: `PlayerMoveEvent#setTo`. (`AsyncPlayerChatEvent#getRecipients()` 는 바꿀 수 있다 — P3, `docs/feature-parity/context-notes/2026-11-08-p3-chat.md`.)

아직 없는 `org.bukkit` 영역: 엔티티 종류별 하위 인터페이스, 커스텀 `Inventory` 생성(`createInventory`; 서버에 메뉴 API 연결 전이라 `UnsupportedFeature`), 나머지 수백 개 이벤트, `Bukkit.getOnlinePlayers` 이외의 대부분의 서버 보조(권한은 아래 "권한 체계와 접속·RCON 이벤트" 절). 없는 클래스를 부르면 플러그인 쪽에서 `NoClassDefFoundError` 가 나 그 플러그인만 실패한다.

## Material

`org.bukkit.Material` 은 1.21.1 의 블록 레지스트리와 아이템 레지스트리의 합집합이다. 생성기 `tools/compat/gen-bukkit-material.py` 가 `furnace-server` 의 `blocks/1.21.1.txt`·`items/1.21.1.txt`·`items/properties_1.21.1.txt` 로 만든다. 레지스트리가 바뀌면 다시 돌려 커밋한다(`ApiValueTypesTest.materialMatchesTheRegistries` 가 어긋남을 잡는다). Bukkit 의 옛 이름(`LEGACY_*`)·세대 변환 이름은 두지 않았다.

## H3: 아이템·인벤토리·블록·엔티티·월드

설계·한계·Bukkit 과 다른 점은 `docs/feature-parity/compat-h3-2026-11-07.md`, 결정 항목은 `docs/user-todo/entries/2026-11-07-h3.md`.

- **아이템**: `ItemStack`(가변)·`ItemMeta`(`Damageable`·`Repairable` 포함, 복사 의미)·`ItemFlag`·`Enchantment`(42종 생성)·`PersistentDataContainer`(`PersistentDataType` 상수들, 아이템은 `custom_data/PublicBukkitValues`). 서버 `ItemStack`(불변 record)과는 `ItemSlot` 으로 잇는다.
- **인벤토리**: `Player#getInventory`(`PlayerInventory`: 핫바·주 칸·갑옷·왼손·`addItem`·`removeItem`·`getItemInMainHand` 등)는 칸을 거울로 비춘다. 소유 스레드가 아닌 곳의 쓰기는 예약되고 읽기에 겹쳐 보인다. `Bukkit#createInventory` 는 `UnsupportedFeature`.
- **블록**: `Block#setType/getBlockData/setBlockData/getRelative/getFace/getChunk`, `BlockData`(`Material#createBlockData`, 문자열 `matches`).
- **엔티티·월드**: `Entity#getType`(`EntityType` 130종 생성)·`getNearbyEntities`·`setCustomName`·엔티티 영속 데이터(소유 region 에서만 읽기), `World#spawnEntity/getNearbyEntities/getChunkAt`. 서버 API 에 동기 쌍 `World#spawnEntityNow`·`nearbyEntitiesNow`, `Entity#editPersistentDataNow`, `Player#heldSlot/setHeldSlot` 을 더했다.
  - region 스레드에서 부르는 동기 조회(`getNearbyEntities`·`entitiesInBoxNow` 같은 엔티티 상자, `rayTraceBlocks`·`rayTraceBlocksNow` 같은 광선, 블록 읽기)는 지금 region 만 본다. 기본 설정(`region-section-shift=3`)에서 다른 region 은 적어도 129블록 떨어져 있으므로, 부르는 위치 둘레 128블록 이내 조회는 Paper 와 결과가 같다. 그보다 긴 광선(총·레이저 플러그인의 100~300블록 등)은 129블록부터 잘린다(`nearbyEntitiesNow` 는 원래 반경 128 까지만 받는다). 그보다 넓게 찾는 플러그인은 전역 스레드의 `openRegionAccess` 빌림 구간에서 부르거나 서버 운영자가 `region-section-shift=4`(256블록)로 둘 수 있다(2026-11-14 전 기본).
- **플레이어별 거리(T-141 E4c)**: `Player#get/setViewDistance`·`get/setSendViewDistance`·`get/setSimulationDistance`·`getClientViewDistance`, `World` 의 같은 이름들. 서버 값 이하로 낮추기만 Paper 공식대로 되고 넘는 값은 잘린다(경고) — `docs/api/view-distance.md`.
- **블록 상태 영속 데이터·이름(T-141 E6)**: `TileState#getPersistentDataContainer`(스냅숏 — `update` 때 실림, NBT `PublicBukkitValues`, 저장·`/data` 에는 있고 클라이언트로는 안 감), `isSnapshot`(`getState()` 는 true, `Block#getState(false)` 는 false — 그 상태의 영속 데이터는 살아 있는 블록 엔티티의 것이라 고치는 즉시 반영. 이름·표지판 글 등 다른 값은 Furnace 에서는 여전히 `update` 가 필요해 처음 한 번 경고), `Nameable#getCustomName`·`setCustomName`(용기·현수막·신호기, 엔티티도 Nameable). Adventure `customName(Component)` 은 없음.
- **잠금(T-141 E7a)**: `Lockable#isLocked`·`getLock`·`setLock`(용기·신호기, `update` 때 실림). 서버가 바닐라처럼 잠긴 용기·신호기를 열쇠 이름 아이템 없이는 열지 않는다(관전자 제외). `BlockLockCheckEvent` 는 없음.
- **현수막(T-141 E9)**: `Banner`(바탕 색·무늬 겹 읽기·쓰기, `update` 때 실림 — 바탕 색은 블록 종류가 정해 Paper 처럼 저장되지 않음), `org.bukkit.block.banner.Pattern`(설정 직렬화 `Pattern`), `PatternType`(`OldEnum` 인터페이스, 상수 43개, `getIdentifier`·`getByIdentifier`·`valueOf`·`values`), `Registry.BANNER_PATTERN`(데이터 팩 무늬 포함). 아이템 `BannerMeta` 는 아직 없음.
- **머리(T-141 E10)**: `Skull`(`hasOwner`·`getOwner`·`setOwner`·`getOwningPlayer`·`setOwningPlayer`·`getPlayerProfile`·`setPlayerProfile`·`getOwnerProfile`·`setOwnerProfile`·`get/setNoteBlockSound`·`getRotation`·`setRotation`, `update` 때 실림. 사람 머리(`PLAYER_HEAD`·`PLAYER_WALL_HEAD`)만 `profile` 을 쓰고, 프로필을 비우면 서버가 옛 값을 지우도록 `SkullBlockEntity.beforeSnapshotLoad` 훅이 있다). `PlayerProfile`(Spigot `org.bukkit.profile` 와 Paper `com.destroystokyo.paper.profile` 둘 다, 설정 직렬화 `PlayerProfile`), `PlayerTextures`·`ProfileProperty`, `Bukkit#createPlayerProfile`·`createProfile`·`createProfileExact`, `OfflinePlayer#getPlayerProfile`, `Player#getPlayerProfile`. `BlockFace` 는 Paper 처럼 19개(대각·16방위·`SELF`). 서버 API `Furnace#profileByName`·`profileById`·`fetchProfileByName`·`fetchProfile`·`verifyProfileProperty`. 한계: `setOwner(이름)` 은 서버 사용자 캐시만 읽고(Mojang 에 묻지 않음), `PlayerProfile#update`·`complete` 만 Mojang 에 묻는다 — 기본 플래그는 서버가 온라인 모드이거나 BungeeCord·Velocity 포워딩일 때 참(Paper usesAuthentication, 프록시 뒤 `online-mode=false` 포함)이고 `complete(textures, true)` 로 직접 켤 수도 있다. `complete(...)` 는 부른 스레드를 최대 약 20초 막는다(이름 조회와 세션 조회 각 최대 10초, Paper 도 같음) — region 스레드에서는 `update()` 를 쓴다. 조회는 공용 스레드 4개로 돈다. 호환 계층에 authlib 가 없어 `getGameProfile`·`buildGameProfile` 은 없다. `isSigned` 는 서버가 Mojang 속성 공개키를 받은 뒤에만 참이다. `Player#setPlayerProfile`·`SkullMeta` 는 아직 없음.
- **사본 인벤토리·큰 상자(T-141 E7b)**: `getSnapshotInventory`(사본 NBT Items 의 메모리 칸, `update` 때 실림, 화로류·양조대는 FurnaceInventory·BrewerInventory, 주인·위치 null), 놓이지 않은 상태의 `getInventory` 도 사본. 큰 상자 `Chest#getInventory` 는 `DoubleChestInventory`(54칸, 왼쪽 = type=right 상자, 주인 `DoubleChest`), 블록 인벤토리 `getLocation` 은 그 칸. Paper 와 다른 점: 큰 상자 짝 칸이 다른 region 이면 `Chest#getInventory` 가 `ThreadOwnershipException`(반쪽은 `getBlockInventory`).
- **월드 만들기(T-141 E4d)**: `Bukkit#createWorld`·`WorldCreator#createWorld`·`WorldType`. Paper 처럼 돌아올 때 월드가 돌고 있고 `WorldInitEvent`·`WorldLoadEvent` 가 지나갔다(서버 API `Furnace#createWorldNow`). 같은 이름(대소문자 무시)이 있으면 그 월드, 이름·키 중 하나만 겹치면 `IllegalArgumentException`, 폴더에 level.dat 이 있으면 저장된 생성기·구조물·시드(키·환경만 설명서 값), `load: STARTUP` 켜기 중이면 `IllegalStateException`, `CUSTOM` 환경은 `IllegalArgumentException`. `type` 은 오버월드에만 쓰이고 `FLAT` 의 `generatorSettings` 는 바닐라 평지 JSON(`layers`·`biome`). `BiomeProvider`(T-210)·`ChunkGenerator`(T-217 — `generate*`·`shouldGenerate*`·옛 `generateChunkData`·`getBaseHeight`·기본 공급자·`getDefaultPopulators`·`getFixedSpawnLocation`, 모든 월드의 `getPopulators`·`LimitedRegion`, 난수 씨앗까지 Paper `CustomChunkGenerator` 와 같다)로도 만든다 — `docs/feature-parity/compat-t217-chunk-generator-worlds-2026-11-17.md`. `WorldCreator` 에 생성기·공급자를 안 주면 Paper 처럼 이름별 설정(`world-generator.name.<이름>`·`world-biome-provider.name.<이름>`, T-222)에서 `CraftServer#getGenerator`·`getBiomeProvider` 로 채운다(둘은 따로 — 생성기를 줘도 공급자는 설정에서). 기본 세 월드도 생성기·공급자 플러그인으로 만든다(T-219 — bukkit.yml `worlds.<이름>.generator`·`biome-provider` 대신 `furnace.properties` `world-generator.<차원>`·`world-biome-provider.<차원>`, Paper 설정 가져오기가 옮긴다. `load: STARTUP` 플러그인만 쓸 수 있고 못 쓰면 `CraftServer#getGenerator` 와 같은 문구 — `docs/feature-parity/compat-t219-default-world-generators-2026-11-17.md`). 남은 것: 옛 `populate(World, Random, Chunk)`·`LimitedRegion` 엔티티 등(T-218). 하드코어·`keepSpawnLoaded` 는 서버 값을 따른다.
- 생성 파일(`Material`·`EntityType`·`Enchantment`)은 `tools/compat/gen-bukkit-material.py`·`gen-bukkit-registries.py` 로 다시 만든다.
- 시험: `InventoryAdapterTest`·`BlockEntityWorldAdapterTest`·`KitPluginTest`(키트 플러그인 jar)·`RegistryValueTypesTest`.

## Bukkit 비동기 작업의 스레드 (Paper 와 같은 풀)

`runTaskAsynchronously` 등 옛 비동기 작업은 이름 붙은 **플랫폼 스레드 풀**에서 돈다(Paper 1.21.1 `CraftAsyncScheduler` 모양: 코어 4·최대 무제한·30초 놀면 정리·대기열 없음). 스레드 이름은 `Craft Scheduler Thread - N`, 작업이 도는 동안 `… - 플러그인이름`. 서버 옵션 `plugins.compat.scheduler.async-threads=virtual` 이면 가상 스레드(`Craft Scheduler Virtual Thread - N`)를 쓴다(서버의 `asyncExecutor` 는 `plugins.async-threads` 를 따로 따른다, T-034). 가상 스레드는 JDK 21 에서 `synchronized` 안에서 소켓·파일을 기다리면 운반 스레드를 붙잡는다(옛 JDBC 드라이버·풀 라이브러리가 그런 모양이라 몇 개만 겹쳐도 모든 비동기 작업이 멈출 수 있다). 서버를 끌 때는 모든 `onDisable` 이 끝난 뒤 돌고 있는 비동기 일꾼을 최대 5초 기다리고, 남은 플러그인마다 `Nag author(s)…` 오류를 남긴다(Paper `Wait-for-Async-Tasks-during-shutdown`). `BukkitScheduler#getMainThreadExecutor(Plugin)`(Paper API)도 있다. 설계·남은 차이: `docs/feature-parity/context-notes/2026-11-08-p2.md`. 시험: `LegacySchedulerTest`, `AsyncSchedulerShutdownTest`.

## JavaPlugin 의 명령·스케줄러·서비스 (H4 다음 묶음 A)

`JavaPlugin#getCommand`(plugin.yml 의 `commands:` → `PluginCommand`, 기본 실행기는 플러그인 본체)·`getProvidingPlugin`·`getPlugin(Class)`, `Command`·`CommandMap`/`SimpleCommandMap`(명령 트리에 이어짐, `getKnownCommands()` 에서 지우면 트리에서도 빠짐), `BukkitScheduler`·`BukkitRunnable`·`BukkitTask`, `ServicesManager`, `Bukkit.getScheduler/getServicesManager/isPrimaryThread/getCommandMap/getPluginCommand`. 설계·Bukkit 과 다른 점 10가지: `docs/feature-parity/compat-javaplugin-wiring-2026-11-07.md`. 시험: `JavaPluginWiringTest`(시험 안에서 컴파일한 플러그인 jar).

## 플러그인 메시징 (H4 묶음 E)

`Bukkit.getMessenger()`(`Messenger`/`StandardMessenger`), `PluginMessageListener`, `Player`·`Server` 의 `sendPluginMessage`·`getListeningPluginChannels`, `"BungeeCord"` ↔ `bungeecord:main` 이름 바꿈, 채널 등록 이벤트. 받은 메시지 리스너는 전역 스레드("주 스레드")에서 돌고, 보내기는 클라이언트가 그 채널을 알렸을 때만 나간다(Bukkit 과 같다). 설계·Bukkit 과 다른 점: `docs/feature-parity/compat-h4e-messaging-2026-11-08.md`. 시험: `PluginMessagingTest`.

## 권한 체계와 접속·RCON 이벤트 (LuckPerms, 2026-11-11)

`PermissibleBase`·`PermissionAttachment`·`PermissionAttachmentInfo`·`PermissionRemovedExecutor` 와 `Permissible` 의 첨부 메서드, `CraftHumanEntity.perm`(정확히 `PermissibleBase`, 권한 플러그인이 리플렉션으로 바꿔 끼운다), `Bukkit.getUnsafe()`(`UnsafeValues`/`CraftMagicNumbers`), `getOnlineMode`·`getOfflinePlayer`·`getOperators`, `Player#locale`·`updateCommands`. Bukkit 첨부는 같은 플러그인의 Furnace 첨부로 옮겨져 Furnace 쪽 판정에도 들어가고, 권한 객체를 바꿔 끼우면(LuckPerms) Furnace 쪽 판정도 그 객체에 맡긴다(서버 API `PermissionOverride`). 정확한 `PermissibleBase` 는 지금 끼워져 있을 때만 Furnace 판정에 묻는다(바꿔 끼운 객체가 옛 객체에 되물어도 재귀 없음). 아직: RCON 으로 친 Bukkit 플러그인 명령의 발신자는 `ConsoleCommandSender` 이고 출력이 콘솔로 간다(Paper 는 RCON 응답).

이벤트 표에 더하는 것: `AsyncPlayerPreLoginEvent`(Furnace `AsyncPlayerPreLoginEvent`, 결과·사유 되돌림, 접속 이벤트 전용 스레드 `User Authenticator #N`), `PlayerLoginEvent`(Furnace `PlayerAdmitEvent` — 로그인 단계에서 Player 가 처음 생기는 때, 처음 값은 서버의 접속 검사 결과이고 허용·거부를 바꿀 수 있음), `RemoteServerCommandEvent`(Furnace `RemoteServerCommandEvent`, RCON 연결 스레드, 취소·명령 바꾸기; 발신자는 `RemoteConsoleCommandSender`). 설계·Paper 와 다른 점: `docs/feature-parity/compat-luckperms-2026-11-11.md`. 시험: `BukkitPermissionsTest`, 봇 `tools/bot-test/round-lp/lp.js`.

## 스레드 (H2 가 H1 에 넘긴 D1·D2 에 대한 결정)

Bukkit 은 메인 스레드 하나를 가정한다. 이 1차는 Furnace 이벤트가 불리는 스레드(region·global·채팅은 비동기) 그대로 Bukkit 처리기를 부른다. `Block#getType` 같은 월드 읽기는 소유 region 스레드와 전역 스레드(처리기 동안 region 을 빌린다)에서 안전하다. 접속·퇴장 이벤트는 Paper 처럼 전역 스레드("주 스레드")에서 불린다(2026-12-22).

- **D1(옛 "주 스레드" 직렬화): (c) 경쟁을 감수하고 문서화한다.** 옛 플러그인이 정적 필드·`HashMap` 을 여러 region 스레드에서 동시에 만지면 경쟁이 날 수 있다. `PrimaryThread.enter()` 로 처리기를 감싸 상호 배제하는 방식(a)은 교착 위험이 있어 이 PR 에서 하지 않았다. 실제 플러그인으로 문제가 확인되면(H4) 후속에서 정한다.
- **D2(기본 실행기·`JavaPlugin.getCommand`·`getScheduler`): 위 "JavaPlugin 의 명령·스케줄러·서비스" 절에서 해결했다.** `PluginCommand` 가 Bukkit 규칙대로 실행기를 만들 때 플러그인 본체로 정한다.

## 알아 둘 점

- `plugins.compat.bukkit` 이 기본 켜짐이라 예전에 경고 후 건너뛰던 Bukkit jar 가 이제 로드를 시도한다. 아직 없는 API 를 쓰는 플러그인은 로드에 실패해 `failures` 에 들어가므로, `plugins.fail-fast=true` 인 서버는 부팅이 멈출 수 있다(그럴 때는 `plugins.compat.bukkit=false`).
- 읽기 기본값이 있는 곳(정직한 기본값): `PlayerKickEvent#getLeaveMessage`(영어 고정 "<이름> left the game"; Furnace 킥 이벤트에 없는 값), `CraftPlayer#getLocale`(없으면 `en_us`), `CraftEntity#teleport` 는 Paper 처럼 진짜 결과(승객·사라짐·`PlayerTeleportEvent` 취소·다른 region/차원이면 `false`, 탈것은 먼저 내림) — 소유 스레드가 아닐 때만 맡기고 `true`(P4), `isDead` 는 `!isValid()`(언로드된 엔티티도 죽음으로 본다). `paper-plugin.yml` 의 `load: OMIT` 인 `required: true` 의존은 순서도 강제된다(Paper 는 순서 없음).
- 이벤트 값 되돌려 쓰기: 처리기 전달 직전에 Furnace 의 현재 값을 Bukkit 이벤트에 맞추고(그래서 사이에 낀 Furnace 처리기의 변경이 보인다), 전달 뒤 달라진 값만 Furnace 에 쓴다.

## Paper 서버 판별·도움말 지도 (FAWE 묶음, 2026-11-11)

- **Paper 판별:** 플러그인들은 "Paper 서버인가"를 클래스 유무로 본다(PaperLib `isPaper()`, FastAsyncWorldEdit `PaperSupport`: `com.destroystokyo.paper.PaperConfig` 또는 `io.papermc.paper.configuration.Configuration`). 호환 계층에 `io.papermc.paper.configuration.Configuration`(상수만 있는 final 클래스)을 두어 Paper 로 판별된다. 그 결과 Paper 용 jar(예: `FastAsyncWorldEdit-Paper`)가 "Spigot 서버에서 Paper jar 를 돌린다"며 멈추지 않고, Paper 전용 경로(`teleportAsync` 등)를 탄다 — 그 경로에서 아직 없는 Paper API 는 부를 때 `NoSuchMethodError` 로 드러난다. PaperLib 경로 중 `Entity.teleportAsync(Location, TeleportCause)`·`teleport(Location, TeleportCause)` 는 있다(원인은 버려져 `PlayerTeleportEvent#getCause` 가 `UNKNOWN`). **`World.getChunkAtAsync(...)`·`Block.getState(boolean)` 은 아직 없다** — PaperLib `getChunkAtAsync` 는 Paper 로 판별되기 전에는 동기 `getChunkAt`(Furnace 에서는 불러오지 않는 핸들)으로 돌았고 지금은 `NoSuchMethodError` 다. 청크 티켓으로 불러오는 구현을 다음 작업으로 둔다.
- **`Server#getHelpMap()`**(`HelpMap`·`HelpTopic`·`HelpTopicFactory`): 넣은 항목·공장은 보관하고 돌려주지만 Furnace 의 `/help` 는 아직 이 항목을 보이지 않는다.
- FAWE 로 잰 결과와 남은 것: `docs/feature-parity/compat-fawe-2026-11-11.md`.

## H4: 실제 플러그인으로 잰 호환 정도

실제 Bukkit·Paper API 로 컴파일된 jar(Central 의 실제 플러그인 helper·CommandAPI 와 흔한 플러그인 라이브러리 11종)를 바이트코드로 대조하고 plugin.yml jar 는 헤드리스 서버에 올려 잰 표·우선순위·한계는 `docs/feature-parity/compat-h4-2026-11-07.md`, 생성 대조표는 `docs/feature-parity/compat-h4-coverage-2026-11-07.md`. H4 측정 때 helper·CommandAPI 둘 다 켜지지 못했다(첫 장애물: `JavaPlugin.getProvidingPlugin`, Brigadier 클래스 없음). A 묶음 뒤 helper 의 첫 장애물은 Guava(`com.google.common.base.Supplier`, 서버 제공 라이브러리 B — 사용자 결정), CommandAPI 는 그대로 Brigadier. B 묶음(2026-11-08)부터 Paper 가 싣는 라이브러리(Guava·Adventure·SnakeYAML·Brigadier 등)는 호환 플러그인이 쓸 때만 받아 공유 로더에 붙인다(`docs/api/plugin-libraries.md`) — 그 뒤 둘 다 `PluginMessageListener`(묶음 E)에서 멈췄고, E 묶음(2026-11-08) 뒤 helper 는 `SimplePluginManager`, CommandAPI 는 Spigot 이름 NMS(H7d)에서 멈춘다. `SimplePluginManager`(2026-11-08, `docs/feature-parity/compat-h4-simplepluginmanager-2026-11-08.md`) 뒤 helper 는 켜지고 `/helper` 가 돈다(라이브러리 캐시를 준 상태). 호환 API 를 더하는 묶음은 `./gradlew -PskipOracle=true :furnace-compat-paper:compatReport` 로 대조표와 기준표(`realworld-baseline.properties`)를 새로 쓴다 — 기준표 시험(`RealWorldCompatTest`)이 후퇴를 막는다.

## 시험

`./gradlew -PskipOracle=true :furnace-compat-paper:test` — 헤드리스 서버(`furnace-test`)에 시험용 `plugin.yml` jar 를 올려 로드 순서·설정·이벤트 25종 전달·쓰기 되돌림·우선순위·취소·미지원 오류를 확인한다. 서버 쪽 SPI 는 `PluginFormatSpiTest`.

## 격리 보장 (Bukkit·Paper 플러그인이 없으면 호환 클래스는 올라오지 않는다)

호환 모듈(`org.bukkit.*`·어댑터·ASM, 약 0.6 MB)은 서버 `fatJar` 에 함께 실리지만 서버 핵심과 얽히지 않는다.
- **모듈 방향:** `furnace-server` 와 `furnace-api` 는 호환 모듈에 의존하지 않는다(호환 모듈 → API 한 방향. 서버 `fatJar` 만 둘을 합친다). `CompatIsolationStaticTest` 가 서버·API 클래스 파일에 `org/bukkit/` 등 호환 패키지 이름이 없음을 확인한다.
- **넣으면 바로 돈다, 비면 아무것도 안 켠다(2026-11-12 도미니코 결정):** Bukkit·Paper 플러그인 jar 를 `plugins/bukkit-plugins/`(또는 Paper 처럼 `plugins/`)에 넣고 서버를 켜면 따로 설정할 것이 없다. 필요한 것은 그 플러그인이 있을 때만 준비한다 — 호환 어댑터·호환 jar 꺼내기, Paper 가 싣는 라이브러리(`plugins.compat.libraries=needed`), Spigot 이름 NMS 플러그인용 Spigot → Mojang 대응표(`plugins.compat.nms.spigot-mappings=download`, 기본). fat jar(`java -jar furnace-server.jar`)와 `start.sh`·`start.bat`(installDist, `lib/furnace-compat-embedded.jar`) 둘 다 같다. Bukkit 플러그인이 하나도 없으면 이 중 아무것도 하지 않는다(클래스를 올리지 않고, 파일을 꺼내지 않고, 네트워크에 나가지 않는다). 예전 기본 `off` 로 자동 기록된 furnace.properties 줄은 설정 형식 2 마이그레이션이 `download` 로 옮긴다(원본은 `furnace.properties.v1.bak`).
- **설정 경로 구분자와 addDefault 기본값(2026-11-12 결정 "둘 다 지원"):** 플러그인이 `options().pathSeparator('/')` 처럼 구분자를 바꾸면 Bukkit 설정은 그 문자로 경로를 나눈다. 기본값 트리(`addDefault`)는 Paper 가 언제나 '.' 로 쪼개는데(그래서 `addDefault("groups/default/x", 1)` 를 `copyDefaults` 로 저장하면 `groups/default/x: 1` 한 줄 키가 된다), Furnace 기본은 플러그인이 정한 구분자로 쪼갠다(`groups:` 아래 중첩). `furnace.properties` 의 `plugins.compat.config.paper-default-separator=true` 로 켜면 Paper 와 똑같이 '.' 로 쪼개고 `getDefaults().options().pathSeparator()` 도 '.' 이다. 켜면 저장 파일 모양·`contains`·`getKeys`·`isConfigurationSection` 뿐 아니라 `setDefaults` 와 섞어 쓸 때·저장한 파일을 다시 읽을 때의 값도 Paper 와 같아진다. 예: 파일을 읽고 `addDefault("groups/default/x")` 한 뒤 `copyDefaults` 로 저장하면 한 줄 키가 앞에 쓰이고, 그 파일을 '/' 로 다시 읽을 때 뒤의 `groups:` 트리가 앞 키를 덮어 기본값이 사라질 수 있다(Paper 도 같다). 시험: `A15DefaultSeparatorOptionTest`(기대값은 Paper 설정 클래스 실행 결과).
- **지연 로딩:** 서버는 시작할 때 호환 어댑터(`PluginFormat`)를 만들지 않는다. `PluginFormats` 가 클래스패스에 `META-INF/services` 자원이 있는지만 보고(클래스를 읽지 않는다), Furnace 설명 파일이 없는 jar(= Bukkit·Paper 플러그인)를 처음 만났을 때 한 번만 `ServiceLoader` 로 만든다. 그 전에는 호환 모듈 클래스가 JVM 에 하나도 올라오지 않는다 — `plugins/` 가 비었거나 Furnace 플러그인뿐이거나 `plugins/bukkit-plugins/` 가 비어 있어도 마찬가지다. 단 설명 파일이 없는 다른 jar(라이브러리 jar 를 잘못 둔 경우 등 — 원래 오류 jar)가 `plugins/` 나 `plugins/bukkit-plugins/` 에 있으면 그 판정을 위해 어댑터가 올라온다. 호환 모듈 자원은 있는데 어댑터를 만들 수 없으면(깨진 호환 모듈) Bukkit jar 는 실패로 세지 않고 경고 후 건너뛴다.
- **모듈이 없어도 된다:** 호환 모듈이 클래스패스에 아예 없어도(서버를 호환 없이 붙일 때) 서버 관측 결과는 같다. Bukkit jar 가 있으면 "클래스패스에 없어 불러오지 않는다" 경고만 남긴다.
- **증거:** `CompatIsolationTest` 가 별도 JVM 을 `-Xlog:class+load` 로 띄워 서버 기동·접속·명령·종료 동안 올라온 클래스에 `org.bukkit.`·`org.domi.furnace.compat.`·`org.objectweb.asm.` 등이 없음을 센다(대조군: Bukkit 플러그인을 넣으면 `CompatFormat` 이 올라온다). `PluginFormatsLazyTest` 는 어댑터 생성 횟수를 센다.
- **네이티브 플러그인에는 호환 클래스가 보이지 않는다(도미니코 결정 2026-11-08):** 지향점은 Furnace 네이티브 플러그인이 Furnace API 만 쓰는 것이다. 서버 `fatJar` 에 호환 모듈이 함께 실려 있어도, `furnace-plugin.*` 로 읽은 네이티브 플러그인의 클래스로더는 `org.bukkit.`·`io.papermc.`·`com.destroystokyo.`·`org.domi.furnace.compat.`·`org.objectweb.asm.`·`net.minecraft.` 이름을 서버 jar(부모)에서 찾지 않는다(`CompatPackages`, `PluginClassLoader.loadClass`). 네이티브 플러그인이 같은 이름의 클래스를 자기 jar 에 넣으면(다른 버전 ASM 등) 이제 서버 사본에 가려지지 않고 자기 것이 올라온다. Bukkit·Paper 플러그인 쪽 로더는 그대로 본다. `NativeCompatHidingTest` 가 확인한다. 시험 전용 문 `PluginSettings.withExposeCompatToNative(true)`(`FurnaceTestServer.Builder.exposeCompatToNative`)는 호환 코어를 네이티브 시험 플러그인으로 직접 부리는 호환 모듈 시험(`CompatTestPlugin`)만 켠다 — `furnace.properties` 에는 없다.

## 법적 메모

`org.bukkit` 클래스의 공개 이름·서명은 호환을 위해 필요한 만큼만 새로 썼다(Bukkit 소스를 복사하지 않았다). `furnace-compat-paper` 는 GPL-3.0-only (확정, `docs/policy/licensing.md`). 이 문서는 법률 자문이 아니다.

## Tag 와 자동완성 (2026-11-14, FAWE 시작 로그에서)
- **`org.bukkit.Tag`·`Bukkit.getTag`/`getTags`·`Server.getTag`/`getTags`·`Fluid`·`GameEvent`.** `Tag` 상수는 바닐라 1.21.1 태그마다 하나(블록은 태그 경로 대문자, 아이템 `ITEMS_`·유체 `FLUIDS_`·엔티티 종류 `ENTITY_TYPES_`·게임 이벤트 `GAME_EVENT_`) — `tools/compat/gen-bukkit-tag.py` 가 `tags-1.21.1.txt` 에서 만든다. 구현은 Furnace 게임 레지스트리(`gameRegistries().tag()`)를 그때그때 읽어 데이터 팩 리로드가 잡고 있던 `Tag` 객체에도 보인다. 없는 태그는 `null`, 레지스트리와 클래스가 안 맞으면 `IllegalArgumentException`(CraftServer.getTag 규칙). `Fluid` 는 Paper 처럼 `EMPTY` 가 맨 앞, `Tag`·`GameEvent` 에는 1.21.1 의 옛 이름 별칭(`CARPETS`·`BLOCK_PRESS` 등)이 같은 객체로 있고 `GameEvent#getRange`·`getVibrationLevel` 은 바닐라 표 값이다. `isTagged(null)` 은 블록·아이템 태그에서 `false`(Paper EnumMap 조회), `getValues()` 는 순서 있는 집합(Paper 는 순서 없는 집합 — 관측 영향 없음). `damage_types` 레지스트리는 호환 계층에 `DamageType` 이 없어 `IllegalArgumentException`. `Registry.FLUID`·`Registry.GAME_EVENT` 는 아직 없다.
- **NMS `PackResources`(연 데이터 팩).** 서버 팩 읽기로 간다. Furnace 는 데이터 팩만 읽으므로 `PackType.CLIENT_RESOURCES` 쪽은 늘 비어 있다(Paper 는 팩의 `assets/` 도 보임). 내장 `vanilla` 팩은 서버가 추출한 데이터를 읽어 `pack.mcmeta` 같은 루트 파일이 없을 수 있다.
- **자동완성.** `AsyncTabCompleteEvent` 는 후보를 채웠거나 handled 면 그 후보만 보내고(Brigadier 규칙: 마지막 공백 뒤가 바뀔 자리·정렬 대소문자 무시·10진 정수 꼴은 정수 후보), 취소면 응답 없음, 아무것도 안 하면 평소처럼 명령 트리로 후보를 만든다. 처리기가 없으면 서버는 이벤트를 만들지 않고 스레드도 건너지 않는다. 동기 `TabCompleteEvent`·Paper `MaterialTags`·`EntityTags` 는 아직 없다.
