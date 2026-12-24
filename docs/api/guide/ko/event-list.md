+++
title = "이벤트 전체 목록"
description = "Furnace 의 모든 이벤트: 언제 불리는지, 취소할 수 있는지, 무엇을 바꿀 수 있는지."
+++

Furnace 의 이벤트는 모두 377개입니다. 사용법은 [이벤트](api:events)를, 각 메서드의 자세한 설명은 [이벤트 레퍼런스](ref:event)를 참고하세요.

- **취소** 열의 ○ 는 `setCancelled(true)` 로 동작을 막을 수 있는 이벤트입니다.
- **바꿀 수 있는 것** 열은 핸들러에서 결과를 바꾸는 메서드입니다. 이벤트가 돌려주는 목록처럼 객체를 직접 고쳐 바꾸는 값은 설명에 적혀 있습니다.
- 호출되는 스레드는 설명에 적혀 있습니다. 규칙 전체는 [이벤트](api:events#어느-스레드에서-호출되나)에 있습니다.

## 플레이어 이벤트

상위 타입 `PlayerEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `AsyncChatEvent` | 채팅. 채팅 실행기 스레드("Async Chat Thread")에서 서버 틱과 무관하게 불립니다. 한 플레이어의 채팅은 보낸 순서대로 하나씩 옵니다. 전역 스레드나 region 스레드가 아니므로 처리기가 오래 걸려도 서버가 멈추지 않습니다. | ○ | `renderer`·`message` |
| `AsyncPlayerConfigureEvent` | 구성 단계의 마지막(레지스트리, 태그, server.properties 리소스 팩이 끝나고 구성 끝 패킷을 보내기 직전)에 불립니다. 비동기 스레드(접속 이벤트 전용 "User Authenticator #N")에서 불립니다. |  | `disallow`·`allow` |
| `AsyncPlayerPreLoginEvent` | 인증이 끝난 뒤 접속을 받기 전에 불립니다. 블로킹 작업(DB 조회 등)을 해도 되는 비동기 스레드에서 불립니다. 거부하면 사유와 함께 끊습니다. |  | `disallow`·`allow` |
| `AsyncPlayerSendCommandsEvent` | 플레이어에게 명령 트리를 보내기 직전에 두 번 불립니다(Paper AsyncPlayerSendCommandsEvent): 먼저 비동기(hasFiredAsync()==false), 이어서 전역 스레드에서 동기(true). root() 는 그 플레이어 몫으로 걸러 만든 복사본입니다. |  |  |
| `AsyncPlayerSendSuggestionsEvent` | 클라이언트에 명령 자동완성 응답을 보내기 직전에 불립니다(Paper AsyncPlayerSendSuggestionsEvent). 후보가 비어 있으면 취소된 채로 불립니다 — 취소를 풀면 빈 응답도 보냅니다. 후보를 바꾸면 바꾼 목록이 나가고, 취소하면 아무것도 보내지 않습니다. | ○ | `setRange` |
| `PlayerAdmitEvent` | 접속 검사(밴, 화이트리스트, 인원)가 끝나고 플레이어 객체가 처음 생긴 때 전역 스레드에서 불립니다. 아직 로그인 단계입니다. 처음 값은 검사 결과이고 이 이벤트의 결과가 접속을 정합니다. 권한을 보고 만석인 서버에 들여보내는 자리입니다. |  | `disallow`·`allow` |
| `PlayerAdvancementDoneEvent` | 발전 과제를 막 달성했을 때(보상을 주기 직전) 발전 과제를 준 스레드에서 불립니다. 보통 플레이어 region 이고 /advancement 는 명령 스레드입니다. 채팅 알림 문구를 바꾸거나 null 로 해서 알리지 않을 수 있습니다. |  | `setMessage` |
| `PlayerArmSwingEvent` | 클라이언트가 팔을 휘두르는 패킷(swing)을 보냈을 때(Paper PlayerArmSwingEvent). 플레이어를 소유한 region 스레드에서, 왼쪽 클릭 알림(LEFT_CLICK_AIR) 뒤에 불립니다. 취소하면 휘두르는 동작을 보는 사람에게 보내지 않습니다(Paper 와 같습니다). | ○ |  |
| `PlayerArmorChangeEvent` | 플레이어의 방어구 칸(머리·가슴·다리·발) 아이템이 바뀐 걸 region 틱이 알아챌 때 그 플레이어의 region 스레드에서 불립니다(Paper PlayerArmorChangeEvent). 접속 직후 첫 동기에도(옛 아이템이 빈 칸) Paper 처럼 입고 있는 방어구마다 불립니다. 취소할 수 없습니다. |  |  |
| `PlayerAttackEntityCooldownResetEvent` | 플레이어가 원인인 피해(근접·쏜 화살·켠 TNT 등)가 엔티티에 들어가기 직전에, 맞은 엔티티를 가진 region 스레드에서 불립니다. 취소하면 그 플레이어의 공격 쿨다운이 초기화되지 않습니다. | ○ |  |
| `PlayerAttemptPickupItemEvent` | 플레이어가 줍기 지연이 끝난 바닥 아이템에 닿았을 때(인벤토리에 자리가 없어도) 아이템 엔티티를 가진 region 스레드에서 불립니다. 취소하면 줍지 않습니다. | ○ | `setFlyAtPlayer` |
| `PlayerBedEnterEvent` | 침대를 쓰려 할 때 침대가 있는 region 스레드에서 불립니다. | ○ | `setUseBed` |
| `PlayerBedFailEnterEvent` | 침대를 쓰려다 못 잘 때(Paper PlayerBedFailEnterEvent) 침대가 있는 region 스레드에서 불립니다. PlayerBedEnterEvent 다음, 침대를 우클릭한 길에서만 부릅니다 (이미 자는 중이거나 죽은 경우·플러그인이 DENY 한 경우도 OTHER_PROBLEM 으로 부릅니다). | ○ | `willExplode`·`message` |
| `PlayerBedLeaveEvent` | 잠든 플레이어가 침대에서 일어날 때(아침, 나가기 버튼, 침대가 부서짐 등) 플레이어를 가진 region 스레드에서 불립니다. |  |  |
| `PlayerBowWithoutArrowEvent` | 화살이 없는 서바이벌 플레이어가 활을 당기려 할 때 불립니다. setAllowed(true) 면 당기기를 시작합니다(놓아도 화살은 나가지 않습니다 — 쏘는 것은 플러그인이 PlayerStopUsingItemEvent 에서 합니다). |  | `setAllowed` |
| `PlayerBucketEmptyEvent` | 플레이어가 찬 양동이(물·용암·가루눈·몹 양동이)를 붓기 직전, 놓을 수 있는 칸을 정한 뒤 월드를 바꾸기 전에 불립니다(Paper PlayerBucketEmptyEvent). 취소하면 붓지 않습니다. | ○ | `setItem` |
| `PlayerBucketFillEvent` | 플레이어가 빈 양동이로 유체를 뜰 때, 뜰 수 있는지 확인한 뒤 월드를 바꾸기 전에 플레이어의 region 스레드에서 불립니다(Paper PlayerBucketFillEvent). 취소하면 뜨지 않습니다. | ○ | `setItem` |
| `PlayerCauldronWashEvent` | 플레이어가 물 가마솥에 아이템(가죽 갑옷·깃발·셜커 상자)을 씻기 직전에 불립니다. 취소하면 아이템과 물이 그대로입니다. | ○ |  |
| `PlayerChangeBeaconEffectEvent` | 신호기 창에서 효과를 정할 때(Paper PlayerChangeBeaconEffectEvent). 지불 아이템이 있을 때만, 신호기 칸의 region 스레드에서 불립니다. 효과는 효과 id 문자열(없으면 null). 취소하면 효과도 지불 소모도 없습니다. | ○ | `primary`·`secondary`·`consumeItem` |
| `PlayerChangedWorldEvent` | 플레이어가 다른 차원(월드)으로 옮겨 간 뒤 도착한 region 스레드에서 불립니다. 포털, 명령, 다른 차원 리스폰 모두 해당합니다. |  |  |
| `PlayerChannelEvent` | 클라이언트가 minecraft:register 나 minecraft:unregister 로 플러그인 채널을 새로 알리거나 거둔 뒤에 불립니다(Bukkit PlayerRegisterChannelEvent, PlayerUnregisterChannelEvent). 채널 하나에 이벤트 하나가 옵니다. |  |  |
| `PlayerCommandPreprocessEvent` | 플레이어 명령 실행 직전에 불립니다. "/명령 인자" 전체를 담고 있고, 취소하거나 바꿀 수 있습니다(바꾸면 서명 없는 명령으로 실행합니다). 채팅 명령은 전역 스레드에서 불립니다(Paper 의 주 스레드와 같습니다). 표지판 명령(하위 이벤트)은 그 표지판의 region 스레드에서 옵니다. | ○ | `message` |
| `PlayerCommandSendEvent` | 플레이어에게 명령 트리를 보내기 직전(접속, 권한 변경, 명령 등록 변경, Player.updateCommands)에 불립니다. 바닐라 sendCommands 에 해당합니다(Paper PlayerCommandSendEvent). commands() 는 그 플레이어가 쓸 수 있는 최상위 명령 이름입니다. |  |  |
| `PlayerConnectionCloseEvent` | 인증을 마친 연결이 닫히면 불립니다(Paper PlayerConnectionCloseEvent). 로그인·구성 단계에서 끊겨 플레이어 객체가 한 번도 생기지 않은 접속도 여기로 옵니다. 월드에 들어왔던 플레이어는 PlayerQuitEvent 뒤에 불립니다. |  |  |
| `PlayerCreateEvent` | 플레이에 들어가는 시점(구성이 끝나고 저장 데이터를 읽은 직후)에 전역 스레드에서 불립니다. 클라이언트에게 플레이 패킷(login, 권한 레벨, 명령 트리)을 하나도 보내기 전이고 아직 월드에 들어가지 않았습니다. |  | `disallow`·`allow` |
| `PlayerCriticalHitEvent` | 플레이어가 생물을 근접 공격할 때 치명타인지 정하는 자리. 공격자를 가진 region 스레드에서 피해 이벤트보다 먼저 불립니다. 처리기가 없으면 바닐라 그대로입니다(떨어지는 중·땅에 닿지 않음·세게 때림 … 이면 1.5배). |  | `setCritical`·`setMultiplier` |
| `PlayerDeathEvent` | 플레이어 사망. 사망 메시지(null 이면 알리지 않음), 떨어뜨릴 아이템, 떨어뜨릴 경험치, 인벤토리와 경험치 유지 여부를 바꿀 수 있습니다. 피해를 준 쪽의 스레드(소유 region 이나 명령 스레드)에서 불립니다. 사망 소리(`deathSound`)를 바꾸거나 끌 수 있습니다. | ○ | `deathMessage`·`keepInventory`·`keepLevel`·`droppedExp`·`newExp`·`newLevel`·`newTotalExp`·`shouldDropExperience` 등 |
| `PlayerDeepSleepEvent` | 플레이어가 침대에서 100틱을 채워 깊이 잠들 때(밤을 넘기는 데 세어지게 될 때) 플레이어를 가진 region 스레드에서 불립니다(Paper PlayerDeepSleepEvent). | ○ |  |
| `PlayerDropItemEvent` | 플레이어가 아이템을 떨구기 직전에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 인벤토리로 돌려줍니다. | ○ |  |
| `PlayerEditBookEvent` | 플레이어가 깃펜 책을 저장하거나 서명하기 직전(edit_book 패킷)에 연결(네트워크) 스레드에서 불립니다. 깃펜 책이 든 칸에 대해서만 불립니다. pages 를 바꾸면 그대로 저장되고(앞의 100쪽만), title 이 null 이 아니면 서명입니다. | ○ | `setPages`·`setTitle`·`setAuthor`·`setPageTexts` |
| `PlayerElytraBoostEvent` | 겉날개로 날면서 폭죽을 써 가속할 때(Paper PlayerElytraBoostEvent): 폭죽 엔티티를 만든 직후(월드에 넣기 전) 소유 region 스레드에서 불립니다. firework 는 아직 월드에 없는 엔티티의 핸들(스폰 이벤트와 같습니다). 취소하면 폭죽을 넣지 않습니다. | ○ | `consumeItem` |
| `PlayerExpChangeEvent` | 경험치 구슬을 주워 경험치를 받기 직전(수선으로 쓰고 남은 양)에 구슬이 있는 region 스레드에서 불립니다. 받을 양을 바꿀 수 있습니다(0 이면 받지 않습니다). /xp 명령·발전 과제 보상은 해당하지 않습니다(Bukkit 과 같습니다). |  | `setAmount` |
| `PlayerExpCooldownChangeEvent` | 경험치 구슬 줍기 쿨다운(takeXpDelay)이 바뀌기 직전(구슬 줍기·플러그인 setExpCooldown)에 그 플레이어 쪽 스레드에서 불립니다. 새 값을 바꿀 수 있습니다. 틱마다 1씩 줄어드는 것에는 불리지 않습니다(Paper 와 같습니다). |  | `setNewCooldown` |
| `PlayerFailMoveEvent` | 플레이어의 이동 패킷이 서버 검사(너무 빠름·충돌로 어긋남·벽 속으로 들어감)에 걸렸을 때 불립니다(Paper PlayerFailMoveEvent). 처리기가 setAllowed(true)로 두면 그 검사를 통과한 것으로 칩니다. logWarning 은 콘솔 경고를 낼지 정합니다. |  | `setAllowed`·`setLogWarning` |
| `PlayerFishEvent` | 낚시 상태가 바뀔 때(낚시찌를 던질 때, 물고기가 다가오고 물 때, 거둘 때) 낚시찌의 region 스레드에서 불립니다. FISHING: 낚싯대를 던지기 직전입니다. 취소하면 낚시찌가 생기지 않습니다. LURED: 물고기가 다가오기 시작할 때입니다. 취소하면 이번 입질은 건너뜁니다. BITE: 물고기가 물 때입니다. | ○ | `setExpToDrop` |
| `PlayerFoodLevelChangeEvent` | 플레이어의 허기 수치가 바뀌기 직전(음식·케이크 먹기, 포화 효과, 굶주림)에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 수치가 바뀌지 않고, 새 수치는 바꿀 수 있습니다(Paper FoodLevelChangeEvent). | ○ | `setFoodLevel`·`setSaturation` |
| `PlayerGameModeChangeEvent` | 게임 모드가 바뀌기 직전에 바꾸는 쪽 스레드(명령 등)에서 불립니다. 취소할 수 있습니다. | ○ |  |
| `PlayerHandshakeEvent` | 로그인하려는 연결의 핸드셰이크를 받은 직후(버전과 포워딩 검사를 통과한 뒤, Login Start 전)에 연결의 네트워크 스레드에서 불립니다. 가상 호스트(hostname)별로 거르거나, 버전과 주소를 보고 미리 끊을 때 씁니다. 블로킹 작업은 하지 않습니다. 그 스레드의 다른 연결이 멈춥니다. | ○ | `kickMessage`·`disallow` |
| `PlayerHideEntityEvent` | 플레이어에게서 엔티티가 숨겨졌습니다(Paper·Bukkit PlayerHideEntityEvent 와 같은 자리): 플러그인이 숨겨 보이지 않게 됐을 때(EntityViews.hide· setVisibleByDefault) 그 호출 스레드에서 불립니다. |  |  |
| `PlayerInsertLecternBookEvent` | 플레이어가 책을 독서대에 올리기 직전(빈 독서대, 올릴 수 있는 책)에 불립니다(Paper PlayerInsertLecternBookEvent). 취소하면 올리지 않습니다. book 을 바꾸면 그 책이 독서대에 올라가고 손의 책은 한 권 줄어듭니다. | ○ | `setBook` |
| `PlayerInteractEntityEvent` | 플레이어가 엔티티를 오른쪽 클릭했을 때(interact 패킷의 INTERACT) 그 엔티티를 가진 region 스레드에서 바닐라 처리 전에 불립니다. 취소하면 상호작용(거래 창, 탑승, 이름표, 양동이 등)이 일어나지 않고 손 아이템을 다시 보냅니다. 한 지점을 누르는 INTERACT_AT(갑옷 거치대)은 PlayerInteractAtEntityEvent 입니다. | ○ |  |
| `PlayerInteractEvent` | 플레이어가 손에 든 것을 쓰거나 블록을 눌렀을 때 클릭한 칸(또는 플레이어)을 가진 region 스레드에서 불립니다. 취소하면 아무 일도 일어나지 않습니다. 왼쪽 클릭의 LEFT_CLICK_BLOCK 은 부수기 시작(player_action START) 때 불립니다. | ○ |  |
| `PlayerItemBreakEvent` | 플레이어의 내구도 아이템이 다 닳아 부서질 때, 칸의 마지막 한 개를 줄이기 직전에 불립니다(Paper PlayerItemBreakEvent). 취소할 수 없습니다. 이 뒤 아이템은 하나 줄고 내구도는 0 으로 돌아갑니다. |  |  |
| `PlayerItemConsumeEvent` | 음식, 물약, 우유 등을 다 먹기(마시기) 직전에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 효과도 소비도 없고 손 칸을 다시 보냅니다. | ○ |  |
| `PlayerItemDamageEvent` | 플레이어가 든·입은 내구도 있는 아이템이 깎이기 직전에 불립니다(Paper PlayerItemDamageEvent). 내구성(unbreaking) 확률로 줄인 뒤의 피해량이 damage 이고, 줄이기 전 피해량은 originalDamage 다. | ○ | `setDamage` |
| `PlayerItemFrameChangeEvent` | 플레이어가 액자에 아이템을 넣거나(PLACE) 빼거나(REMOVE) 돌릴 때(ROTATE) 그 액자를 가진 region 스레드에서 불립니다. 취소하면 아무 일도 없습니다(Paper PlayerItemFrameChangeEvent). | ○ | `setItem` |
| `PlayerItemHeldEvent` | 들고 있는 단축 칸을 바꿀 때(휠, 숫자 키) 플레이어를 가진 region 스레드에서 불립니다. 취소하면 이전 칸으로 되돌립니다. | ○ |  |
| `PlayerItemMendEvent` | 수선(mending)으로 장비가 고쳐지기 직전에 플레이어의 region 스레드에서 불립니다(경험치 구슬 줍기·Player.applyMending). repairAmount 는 고칠 내구도(바꿀 수 있습니다), consumedExperience 는 그만큼 고치느라 쓰는 경험치입니다. 취소하면 아무것도 고치지 않습니다. | ○ | `setRepairAmount` |
| `PlayerJoinEvent` | 접속 완료(월드에 들어옴). 접속 메시지를 바꾸거나 null 로 없앨 수 있습니다. 전역 스레드에서 불립니다(Paper 의 주 스레드 자리). |  | `joinMessage` |
| `PlayerJumpEvent` | 서버가 플레이어의 점프를 알아챘을 때(이동 패킷: 서버가 아는 땅 + 패킷은 공중 + 위로 움직임) 플레이어를 가진 region 스레드에서, 점프 속도를 쓰기 전에 불립니다. 취소하면 from 으로 되돌립니다(보정 텔레포트). Paper PlayerJumpEvent 와 같은 시점·뜻. | ○ | `from`·`to` |
| `PlayerKickEvent` | 서버가 플레이어를 내보내기 직전(/kick, 화이트리스트와 밴, 유휴, 비행 검출, 플러그인 kick 등)에 내보내기를 요청한 스레드에서 불립니다. 취소하면 내보내지 않습니다. 같은 계정 중복 접속은 원인 DUPLICATE_LOGIN 으로 이 이벤트를 부릅니다(Paper 와 같습니다). 서버 종료는 부르지 않습니다. | ○ | `setReason`·`leaveMessage` |
| `PlayerLaunchProjectileEvent` | 플레이어가 아이템으로 발사체를 던질 때(Paper PlayerLaunchProjectileEvent): 눈덩이·달걀·엔더 진주·경험치 병·물약·바람 충격구·폭죽(블록 위)에서 발사체를 만들고 쏜 직후(월드에 넣기 전) 소유 region 스레드에서 불립니다. | ○ | `consumeItem` |
| `PlayerLecternPageChangeEvent` | 플레이어가 독서대 화면의 "이전/다음 쪽" 버튼을 눌러 쪽이 바뀌기 직전에 불립니다(Paper PlayerLecternPageChangeEvent). 취소하면 쪽이 그대로입니다. newPage 를 바꾸면 그 쪽으로 갑니다. 쪽 번호를 직접 고르는 버튼(책 안 쪽 클릭)에는 불리지 않습니다. | ○ | `setNewPage` |
| `PlayerLevelChangeEvent` | 경험치 레벨이 바뀐 뒤 플레이어를 가진 region 스레드에서 그 틱 끝에 한 번 불립니다. 한 틱에 여러 번 바뀌면 처음과 마지막 레벨을 알려 줍니다. |  |  |
| `PlayerLinksSendEvent` | 구성 단계에서 서버 링크 목록을 접속자에게 보내기 직전(Paper/Bukkit PlayerLinksSendEvent). 전역 스레드에서 불립니다. links 는 이 접속자에게만 보낼 목록의 사본입니다 — 바꾸면 이 접속자의 목록만 바뀝니다(서버 전체 목록은 그대로). 비면 링크 패킷을 보내지 않습니다. |  | `links` |
| `PlayerLocaleChangeEvent` | 접속 중인 플레이어가 client_information 으로 언어(locale)를 바꿨을 때, 서버가 새 값을 적용하기 전에 불립니다(Paper PlayerLocaleChangeEvent). 접속 때 처음 받는 언어에는 오지 않습니다. |  |  |
| `PlayerLoginEvent` | 바닐라 접속 검사(밴, 화이트리스트, 인원) 결과를 플러그인이 보고 바꿀 수 있습니다. 연결 스레드에서 불립니다. |  | `disallow`·`allow` |
| `PlayerMoveEvent` | 플레이어가 움직인 직후(서버 검증 통과 뒤)에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 from 으로 되돌립니다(보정 텔레포트). | ○ | `to` |
| `PlayerOpenBookEvent` | 서명된 책을 들고 사용해 읽기 화면이 열리기 직전에 불립니다. 취소하면 열리지 않습니다. 책 덮기는 클라이언트가 알리지 않아 이벤트가 없습니다. | ○ |  |
| `PlayerPickupExperienceEvent` | 플레이어가 경험치 구슬을 줍기 직전(주울 수 있는 시간이 됐을 때)에 구슬이 있는 region 스레드에서 불립니다(Paper PlayerPickupExperienceEvent). 취소하면 구슬은 그대로 남고 주울 수 있는 대기 시간도 바뀌지 않습니다. | ○ |  |
| `PlayerPickupItemEvent` | 플레이어가 바닥 아이템을 줍기 직전에 그 아이템 엔티티를 가진 region 스레드에서 불립니다. 취소하면 줍지 않습니다. | ○ | `setFlyAtPlayer` |
| `PlayerPortalEvent` | 플레이어가 차원문(지옥문, 엔드 포털, 엔드 관문)에 충분히 머물러 다른 곳으로 넘어가기 직전에 플레이어의 region 스레드에서 불립니다. 지옥문·엔드로 가는 문은 도착 자리(to)와 지옥문을 찾고 만드는 반경을 바꿀 수 있습니다(Paper PlayerPortalEvent). 엔드 관문과 엔드에서 나가는 문은 to 가 null 이고 목적 차원(toWorld)만 알려 줍니다. 엔드 포털로 엔드에서 돌아올 때는 리스폰 위치가 따로 정해집니다. 취소하면 넘어가지 않습니다(차원문 대기 시간은 이미 쓴 상태입니다). | ○ | `to`, `searchRadius`, `canCreatePortal`, `creationRadius` |
| `PlayerPostRespawnEvent` | 플레이어가 죽어서(또는 엔드 크레딧 뒤) 리스폰을 마친 뒤(Paper PlayerPostRespawnEvent) 그 플레이어를 가진 region 스레드에서 불립니다. 다른 차원으로 리스폰했으면 PlayerChangedWorldEvent 다음입니다. 취소할 수 없고, 알리기만 합니다. |  |  |
| `PlayerPurchaseEvent` | 플레이어가 플러그인이 만든 상인(CustomMerchant)에서 거래 결과를 가져가기 직전에 불립니다(Paper PlayerPurchaseEvent). 취소하면 결과가 사라지고 지불 재료는 그대로입니다. | ○ | `setTrade`·`setRewardExp`·`setIncreaseUses` |
| `PlayerQuitEvent` | 접속 종료. 퇴장 메시지를 바꾸거나 null 로 없앨 수 있습니다. 전역 스레드에서 불리고, 플레이어의 region 을 빌려 둔 채라 여기서 바꾼 인벤토리·위치 등이 그대로 저장됩니다(Paper 처럼 저장·월드에서 빼기는 이 이벤트 뒤). |  | `quitMessage` |
| `PlayerResourcePackStatusEvent` | 플레이 중인 플레이어가 리소스 팩 요청에 응답했습니다(Bukkit PlayerResourcePackStatusEvent). 서버 팩·플러그인 팩·어떤 방법으로 보낸 팩이든, 중간 상태(ACCEPTED·DOWNLOADED)까지 응답마다 하나씩 옵니다. 필수 팩 거절로 내보내는 경우에도 내보낸 뒤 옵니다. |  |  |
| `PlayerRespawnEvent` | 되살아날 자리가 정해진 뒤, 옮기기 전에 떠나는 자리 region 의 틱 스레드에서 불립니다(플러그인이 전역 스레드에서 되살렸으면 그 스레드). 까닭(`reason()`)은 죽음·엔드에서 나가는 문·플러그인입니다. 다른 월드로도 바꿀 수 있습니다. |  | `respawnLocation` |
| `PlayerRiptideEvent` | 플레이어가 급류 삼지창을 놓아 돌진하는 순간, 밀기 전에 불립니다(Paper PlayerRiptideEvent). 취소할 수 없습니다. velocity 는 서버가 플레이어에게 더할 돌진 속도(방향 × 급류 세기)다. |  |  |
| `PlayerSetSpawnEvent` | 리스폰 지점이 바뀌기 직전의 두 번째 단계. PlayerSpawnChangeEvent 의 결과로 시작하고 이 이벤트가 끝난 값이 그대로 적용됩니다. 취소하면 옛 지점을 유지하고, location 이 null 이면 지점을 지웁니다. | ○ | `setLocation`·`setForced`·`setNotifyPlayer`·`setNotification` |
| `PlayerLeashEntityEvent` | 플레이어가 엔티티(동물과 배)를 끈으로 매기 직전에 그 엔티티의 region 스레드에서 불립니다. 취소하면 매지 않고 끈 아이템도 줄지 않습니다. holder() 는 끈을 붙잡을 쪽(플레이어나 울타리 매듭)입니다. | ○ |  |
| `PlayerShearEntityEvent` | 플레이어가 가위로 개체(양·버섯소·눈사람·보그드)를 깎을 때, 깎기 가능 확인 뒤 소리·깎임 처리 전에 플레이어의 region 스레드에서 불립니다(Paper PlayerShearEntityEvent). 취소하면 깎지 않고 가위도 닳지 않습니다. 깎기 전리품 목록 바꾸기는 아직 지원하지 않습니다. | ○ |  |
| `PlayerShowEntityEvent` | 플레이어에게 엔티티가 다시 보이게 됐습니다(Paper·Bukkit PlayerShowEntityEvent 와 같은 자리): 플러그인이 숨김을 거둬 보이게 됐을 때(EntityViews.show· setVisibleByDefault) 그 호출 스레드에서, 다른 플레이어가 프로필을 바꿔(Player#profile(ProfileData)) 탭·엔티티를 다시 올릴 때 관찰자 region 스레드에서 불립니다(본인도 받습니다). |  |  |
| `PlayerSignCommandPreprocessEvent` | 표지판 클릭(run_command)이 명령을 실행하기 직전에 불립니다. PlayerCommandPreprocessEvent 의 하위 이벤트라서 그 처리기도 받습니다(Paper 1.21.1 과 같습니다). 취소하면 명령을 돌리지 않고, 메시지를 바꾸면 바뀐 명령으로 돕니다. | ○ |  |
| `PlayerSpawnChangeEvent` | 리스폰 지점이 바뀌기 직전의 첫 단계. 모든 처리기가 끝난 뒤 그 결과(자리·강제·취소)를 이어받아 PlayerSetSpawnEvent 가 불립니다 — 최종 결정은 그쪽입니다. | ○ | `setNewSpawn`·`setForced` |
| `PlayerSpawnLocationEvent` | 접속할 때 첫 위치를 정하기 직전(PlayerCreateEvent 다음, 클라이언트에게 차원을 알리기 전)에 전역 스레드에서 불립니다. 기본값은 바닐라와 같습니다. 저장된 위치이고, 없으면 월드 스폰 근처입니다. 이 서버에 있는 다른 차원, 좌표, 시선으로 바꿀 수 있습니다. |  | `spawnLocation` |
| `PlayerStartSpectatingEntityEvent` | 관전자가 시점을 다른 엔티티로 옮기기 직전(관전 대상 클릭·/spectate·플러그인)에 그 플레이어의 region 스레드에서 불립니다. 취소하면 시점이 그대로입니다. 지금 시점이 자기 자신일 때 current 는 그 플레이어 자신입니다(Paper 와 같습니다). | ○ |  |
| `PlayerStatisticIncrementEvent` | 플레이어 통계가 늘어날 때(Bukkit PlayerStatisticIncrementEvent). 이동·시간 같은 잦은 통계는 호환 계층이 거릅니다. stat 은 "minecraft:커스텀" 또는 "minecraft:종류:값". 취소하면 통계는 그대로입니다. 플레이어를 소유한 region 스레드에서 불립니다. | ○ |  |
| `PlayerStopSpectatingEntityEvent` | 관전자가 엔티티 시점에서 자기 시점으로 돌아오기 직전(웅크리기·대상이 사라짐·/spectate·플러그인)에 그 플레이어의 region 스레드에서 불립니다. 취소하면 시점이 그대로입니다. | ○ |  |
| `PlayerStopUsingItemEvent` | 플레이어가 오래 쓰던 아이템(활·먹기·방패 등)의 사용을 놓는 순간, 놓기 처리(활 발사 등) 전에 불립니다(Paper PlayerStopUsingItemEvent). 취소할 수 없습니다. ticksHeldFor 는 쓰기 시작해서 놓을 때까지 지난 틱입니다. |  |  |
| `PlayerSwapHandItemsEvent` | 두 손의 아이템을 바꾸기 직전(F 키)에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 바꾸지 않습니다. 바꾼 뒤 각 손에 들어갈 아이템을 고칠 수 있습니다(null 은 빈 손). | ○ | `setMainHandItem`·`setOffHandItem` |
| `PlayerTakeLecternBookEvent` | 플레이어가 독서대 화면의 "책 꺼내기" 버튼을 눌러 책을 가져가기 직전(건축 권한을 확인한 뒤)에 불립니다(Paper PlayerTakeLecternBookEvent). 취소하면 책이 독서대에 남습니다. | ○ |  |
| `PlayerTeleportEndGatewayEvent` | 플레이어가 엔드 관문으로 건널 때(Paper PlayerTeleportEndGatewayEvent) 도착 위치가 정해진 뒤, 그 플레이어를 가진 region 스레드에서 불립니다. 취소하거나 to 를 null 로 두면 옮기지 않고, to 를 바꾸면 그 좌표·방향으로 갑니다(월드는 지금 월드 그대로입니다). | ○ | `to` |
| `PlayerTeleportEvent` | 서버가 플레이어를 옮기기 직전에 텔레포트를 요청한 스레드에서 불립니다. region 소유 스레드가 아닐 수 있습니다. 취소하면 옮기지 않습니다. 같은 차원 안 이동과 플러그인의 다른 월드 텔레포트(to 의 월드가 다릅니다)에 불립니다. 차원문으로 넘어갈 때는 도착 자리가 정해진 뒤 떠나온 region 스레드에서 불립니다. `to` 를 바꾸면 서버가 스스로 옮기는 이동(엔더 진주, 후렴과, /tp, 침대에서 일어나기)도 그 자리로 갑니다. 이미 그 자리·그 시선이면 불리지 않습니다. | ○ | `to` |
| `PlayerToggleFlightEvent` | 크리에이티브 등 비행 가능 플레이어가 날기를 켜거나 끌 때(클라이언트 패킷) 플레이어를 가진 region 스레드에서 불립니다. 취소하면 서버 쪽 날기 상태를 바꾸지 않습니다. | ○ |  |
| `PlayerToggleSneakEvent` | 웅크림(Shift)을 누르거나 뗀 직후(클라이언트 패킷)에 플레이어를 가진 region 스레드에서 불립니다. 취소하면 서버 쪽 웅크리기 상태를 바꾸지 않습니다. | ○ |  |
| `PlayerToggleSprintEvent` | 달리기를 시작하거나 멈출 때(클라이언트 패킷) 플레이어를 가진 region 스레드에서 불립니다. 취소하면 서버 쪽 달리기 상태를 바꾸지 않습니다. | ○ |  |
| `PlayerChunkLoadEvent` | 청크 패킷을 그 플레이어에게 보낸 바로 뒤 그 청크를 가진 region 스레드에서 불립니다(Paper PlayerChunkLoadEvent). 새로 받은 청크마다 한 번입니다. |  |  |
| `PlayerChunkUnloadEvent` | 플레이어가 받았던 청크를 더 보지 않게 된 바로 뒤 그 플레이어를 가진 region 스레드에서 불립니다(Paper PlayerChunkUnloadEvent). 시야에서 벗어났을 때와 퇴장, 차원 이동, 죽어서 월드에서 빠질 때 받았던 청크마다 한 번씩입니다. |  |  |
| `PlayerTrackEntityEvent` | 플레이어가 엔티티(다른 플레이어 포함)를 보기 시작하는 순간(스폰 묶음 add_entity, 메타데이터, 속성 등을 그 플레이어에게 보내기 바로 전)에 region 스레드에서 불립니다. Paper PlayerTrackEntityEvent 와 같은 자리입니다. 취소하면 스폰 묶음을 보내지 않아 그 플레이어에게 보이지 않습니다(추적은 이어지므로 시야를 벗어났다 돌아오면 다시 불립니다). 구독자가 없으면 서버는 이 이벤트를 만들지 않습니다. | ○ |  |
| `PlayerTradeEvent` | 플레이어가 주민·떠돌이 상인에게서 거래 결과를 가져가기 직전에 불립니다(Paper PlayerTradeEvent). 취소하면 결과가 사라지고 지불 재료는 그대로입니다. | ○ | `setTrade`·`setRewardExp`·`setIncreaseUses` |
| `PlayerVelocityEvent` | 서버가 플레이어에게 속도 패킷(set_entity_motion)을 보내기 직전, 플레이어를 가진 region 스레드에서 불립니다 (밀치기·폭발 등으로 hurtMarked 가 선 틱 머리, 근접 공격 뒤 즉시 보내기). 취소하면 보내지 않고 다음 틱에 다시 시도합니다. | ○ | `setVelocity` |
| `PluginMessageEvent` | 클라이언트가 플레이 단계에서 보낸 커스텀 페이로드(바닐라 minecraft:brand 는 서버가 따로 읽고 이 이벤트로는 오지 않습니다). 전역 스레드에서 클라이언트가 보낸 순서대로 불립니다. 오래 걸리는 일은 넘깁니다. |  |  |
| `PlayerArmorStandManipulateEvent` | 플레이어가 갑옷 거치대의 장비를 넣거나 빼거나 바꾸기 직전에 거치대를 가진 region 스레드에서 불립니다(Paper PlayerArmorStandManipulateEvent). 취소하면 그대로입니다. | ○ |  |
| `PlayerEggThrowEvent` | 플레이어가 던진 달걀이 부딪혀 깨지는 순간 달걀의 region 스레드에서 불립니다(Paper PlayerEggThrowEvent). 부화할지, 몇 마리인지, 무엇이 태어날지 바꿀 수 있습니다. 이어서 던진 이와 상관없이 ThrownEggHatchEvent 가 불립니다. |  | `hatching`, `hatches`, `hatchType` |
| `PlayerInteractAtEntityEvent` | 플레이어가 엔티티의 한 지점을 오른쪽 클릭했을 때(interact 패킷의 INTERACT_AT) 그 엔티티를 가진 region 스레드에서 처리 전에 불립니다(Paper PlayerInteractAtEntityEvent). 갑옷 거치대의 장비 바꾸기가 이 클릭에서 일어납니다. 이어지는 일반 클릭은 PlayerInteractEntityEvent 입니다. 취소하면 아무 일도 일어나지 않고 클라이언트의 엔티티와 손 아이템을 되돌립니다. | ○ |  |
| `PlayerInventorySlotChangeEvent` | 플레이어 인벤토리 칸의 내용이 바뀐 것을 서버가 알아챈 순간 플레이어의 region 스레드에서 불립니다(Paper PlayerInventorySlotChangeEvent). 알림이고 되돌릴 수 없습니다. 제작 결과 칸과 상자 같은 다른 보관함의 칸은 알리지 않습니다. |  | `triggerAdvancements` |
| `PlayerPickupArrowEvent` | 플레이어가 박힌 화살이나 삼지창을 줍기 직전 화살의 region 스레드에서 불립니다(Paper PlayerPickupArrowEvent). 크리에이티브 전용 화살과 줍지 못하는 화살, 인벤토리에 들어갈 자리가 없을 때는 불리지 않습니다. 취소하면 줍지 않습니다. item() 의 아이템을 바꾸면 바꾼 것이 들어옵니다. | ○ |  |
| `PlayerUntrackEntityEvent` | 플레이어가 엔티티(다른 플레이어 포함)를 그만 보게 되는 순간 region 스레드에서 불립니다(Paper PlayerUntrackEntityEvent). 알림만이고 취소할 수 없습니다. |  |  |
| `PlayerAdvancementCriterionGrantEvent` | 플레이어가 발전 과제의 조건 하나를 채운 순간 불립니다(Paper PlayerAdvancementCriterionGrantEvent). 취소하면 그 조건을 채우지 않은 것으로 되돌립니다. 조건은 게임 안의 여러 곳에서 채워지므로 그 일이 일어난 스레드에서 불립니다. | ○ |  |
| `PlayerFlowerPotManipulateEvent` | 플레이어가 화분에 꽃을 심거나 화분에서 꽃을 꺼내기 직전에 플레이어의 region 스레드에서 불립니다(Paper PlayerFlowerPotManipulateEvent). 취소하면 화분이 그대로입니다. | ○ |  |
| `PlayerOpenSignEvent` | 플레이어에게 표지판 편집 화면을 열어 주기 직전에 플레이어의 region 스레드에서 불립니다(Paper PlayerOpenSignEvent, Bukkit PlayerSignOpenEvent). 취소하면 열리지 않습니다. | ○ |  |
| `PlayerPickItemEvent` | 플레이어가 가운데 버튼으로 인벤토리의 아이템을 손에 드는 순간 플레이어의 region 스레드에서 불립니다(Paper PlayerPickItemEvent). 취소하면 아무것도 옮기지 않습니다. | ○ | `targetSlot`, `sourceSlot` |
| `PlayerReadyArrowEvent` | 플레이어가 활이나 쇠뇌에 쓸 화살을 고르는 동안 화살 후보마다 플레이어의 region 스레드에서 불립니다(Paper PlayerReadyArrowEvent). 취소하면 그 화살을 건너뛰고 다음 후보를 봅니다. | ○ |  |
| `PrePlayerAttackEntityEvent` | 플레이어가 엔티티를 때리는 처리를 시작하기 직전에 플레이어의 region 스레드에서 불립니다(Paper PrePlayerAttackEntityEvent). 피해를 계산하기 전이라 취소하면 피해, 밀려남, 소리가 모두 없습니다. | ○ |  |
| `PlayerChangedMainHandEvent` | 접속한 플레이어가 주로 쓰는 손을 바꿔 적용하기 직전. 플레이어의 region 스레드에서 불립니다. |  |  |
| `PlayerClientOptionsChangeEvent` | 접속한 플레이어의 클라이언트가 설정(언어·시야 거리·채팅·스킨·주로 쓰는 손)을 보내 와 적용하기 직전. 값이 그대로여도 올 때마다 불립니다. 지금 값은 player() 에서 읽습니다. 플레이어의 region 스레드에서 불립니다. |  |  |
| `PlayerNameEntityEvent` | 플레이어가 이름표로 엔티티의 이름을 짓기 직전. 이름과 대상을 바꾸거나 취소할 수 있습니다. 대상의 region 스레드에서 불립니다. | ○ | `entity`, `name`, `persistent` |
| `PlayerNaturallySpawnCreaturesEvent` | 틱마다 플레이어 둘레의 자연 스폰을 하기 전에 플레이어마다 불립니다. 스폰 반경을 줄이거나 취소할 수 있습니다. 취소하면 그 플레이어 둘레에서는 이번 틱에 몹이 저절로 생기지 않습니다(다른 플레이어 둘레면 생깁니다). 플레이어의 region 스레드에서 불립니다. | ○ | `spawnRadius` |
| `PlayerShieldDisableEvent` | 도끼에 맞아 플레이어의 방패를 잠시 못 쓰게 되기 직전. 시간을 바꾸거나 취소할 수 있습니다. 플레이어의 region 스레드에서 불립니다. | ○ | `cooldown` |
| `PlayerPreLoginEvent` | AsyncPlayerPreLoginEvent 다음에 전역 스레드에서 한 번 더 묻습니다. 처음 값은 앞 이벤트의 결과이고, 구독자가 있으면 이 이벤트의 결과가 접속을 정합니다. 구독자가 있는 동안 모든 접속이 전역 스레드를 거칩니다. 새 코드는 AsyncPlayerPreLoginEvent 를 씁니다(Bukkit 의 옛 PlayerPreLoginEvent 자리). |  | `allow`, `disallow` |
| `PlayerBucketEntityEvent` | 플레이어가 물 양동이로 물고기, 올챙이, 아홀로틀을 담기 직전에 그 엔티티를 가진 region 스레드에서 불립니다. 받을 양동이를 바꿀 수 있고, 취소하면 담지 않습니다. | ○ | `entityBucket` |
| `PlayerExhaustionEvent` | 움직임, 전투, 회복 같은 까닭으로 플레이어의 허기 소모가 쌓이기 직전에 플레이어를 가진 region 스레드에서 불립니다. 양을 바꿀 수 있고, 취소하면 쌓이지 않습니다. 걷기와 웅크리기는 양이 0 이어도 불립니다. 창조와 관전 모드에서는 불리지 않습니다. | ○ | `exhaustion` |
| `PlayerHarvestBlockEvent` | 플레이어가 달콤한 열매 덤불이나 동굴 덩굴의 열매를 손으로 따기 직전에 그 칸의 region 스레드에서 불립니다. 떨어질 물건 목록을 바꿀 수 있고, 취소하면 따지 않습니다. | ○ |  |
| `PlayerRecipeBookClickEvent` | 플레이어가 조합법 책에서 조합법을 눌러 재료를 채우기 직전에 플레이어를 가진 region 스레드에서 불립니다. 조합법과 모두 채우기를 바꿀 수 있고, 취소하면 채우지 않습니다. | ○ | `recipe`, `makeAll` |
| `PlayerRecipeBookSettingsChangeEvent` | 플레이어가 조합법 책을 여닫거나 만들 수 있는 것만 보기를 바꿀 때, 값이 바뀌기 직전에 플레이어를 가진 region 스레드에서 불립니다. 취소할 수 없습니다. |  |  |
| `PlayerRecipeDiscoverEvent` | 플레이어가 모르던 조합법을 배우기 직전에 조합법마다 플레이어를 가진 region 스레드에서 불립니다. 취소하면 그 조합법은 배우지 않습니다. | ○ |  |
| `PlayerUseUnknownEntityEvent` | 플레이어가 서버에 없는 엔티티 번호를 누르거나 때렸을 때 플레이어를 가진 region 스레드에서 불립니다. 플러그인이 패킷으로만 보여 준 가짜 엔티티의 클릭을 받을 때 씁니다. |  |  |

## 엔티티 이벤트

상위 타입 `EntityEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `CreatureSpawnEvent` | 살아 있는 것(플레이어 제외)이 월드에 들어가기 직전에 넣는 레벨의 region 스레드에서 불립니다. EntitySpawnEvent 의 하위 이벤트라 그 이벤트로 받아도 옵니다. reason() 은 스폰 이유입니다. 서버가 모르는 경로(위 목록에 없는 곳에서 넣은 것)는 DEFAULT 다. 취소하면 넣지 않습니다. | ○ |  |
| `CreeperIgniteEvent` | 크리퍼 점화 상태가 바뀌기 직전(Paper CreeperIgniteEvent)에 그 크리퍼의 region 스레드에서 불립니다. 부싯돌·화염구, 플러그인 ignite·setIgnited. 취소하면 그대로, ignited 를 바꾸면 그 값이 됩니다. 같은 값으로 바꾸는 호출과 저장 파일 읽기는 내지 않습니다. | ○ | `ignited` |
| `CreeperPowerEvent` | 크리퍼가 충전되거나 풀리기 직전(Paper CreeperPowerEvent)에 그 크리퍼의 region 스레드에서 불립니다. 번개를 맞았거나 플러그인이 바꿀 때. 취소하면 충전 상태가 그대로입니다. 구조물 생성 중 크리퍼는 내지 않습니다. | ○ |  |
| `DeathDropsSpawnedEvent` | 죽으면서 떨어진 아이템이 월드에 나온 뒤 불립니다(몹·플레이어). 죽은 자리를 가진 region 스레드. 무덤·보호 플러그인이 주변을 뒤지지 않고 아이템 개체를 바로 받습니다. 떨어진 것이 하나도 없으면 불리지 않습니다. 경험치 구슬은 담지 않습니다. |  |  |
| `EnderDragonChangePhaseEvent` | 엔더 드래곤이 단계를 바꾸기 직전(Paper EnderDragonChangePhaseEvent)에 그 드래곤의 region 스레드에서 불립니다. 이미 그 단계면 내지 않습니다. 이전 단계는 이미 끝났습니다(바닐라: end() 뒤에 이벤트). 취소하면 단계는 그대로(새 단계는 시작하지 않습니다). | ○ | `newPhase` |
| `EntityBreakDoorEvent` | 좀비류가 문을 부수기 직전에 불립니다. EntityChangeBlockEvent 의 하위 이벤트라 그 이벤트 구독자도 받습니다. 취소하면 문은 그대로이고 부수기를 처음부터 다시 셉니다. | ○ |  |
| `EntityBreedEvent` | 두 동물이나 주민이 번식해 새끼를 낳기 직전에 부모의 region 스레드에서 불립니다. entity() 는 아직 월드에 없는 새끼입니다. 취소하면 새끼를 낳지 않고 부모의 사랑 상태도 그대로 둡니다(다음 틱에 다시 시도할 수 있습니다). | ○ | `setExperience` |
| `EntityChangeBlockEvent` | 엔티티(플레이어 포함)가 블록 하나를 바꾸기 직전에 그 블록을 가진 region 스레드에서 불립니다. 엔더맨, 떨어지는 블록, 풀을 먹는 양, 좀벌레, 여우, 벌, 주민, 파괴수, 위더, 블록을 깨는 투사체, 구리를 벗기는 번개가 해당합니다. 게임 규칙(mobGriefing)이 이미 막는 경우에는 취소된 채로 불리고, 취소를 풀면 바뀝니다. | ○ |  |
| `EntityCollideEvent` | 살아 있는 개체가 겹친 상대를 밀기 직전에 그 개체의 region 스레드에서 불립니다. 취소하면 그 둘 사이의 밀기만 없습니다. 겹쳐 있는 동안 틱마다 불리므로 처리기는 가볍게 둡니다. entity() 가 미는 쪽, other() 가 상대입니다(플레이어가 미는 쪽인 밀림은 클라이언트가 정해 부르지 않습니다). | ○ |  |
| `EntityCombustEvent` | 엔티티가 불붙기 직전에, 그 엔티티(또는 불붙인 쪽)를 가진 region 스레드에서 불립니다(Paper EntityCombustEvent·ByBlockEvent·ByEntityEvent). 불붙이는 시간(초)을 바꾸거나 취소할 수 있습니다. | ○ | `setDuration` |
| `EntityDamageCalculateEvent` | 엔티티가 받을 피해를 단계별로 줄여 가는 계산. 맞는 엔티티를 가진 region 스레드에서, 피해 이벤트(EntityDamageEvent) 뒤·체력을 깎기 직전에 불립니다. |  | `setBase`·`setReduction`·`setApplied` |
| `EntityDamageEvent` | 엔티티가 피해를 받기 직전에 맞는 엔티티를 가진 region 스레드에서 불립니다. 취소하면 피해를 받지 않습니다. damage 는 방어력과 인챈트를 적용하기 전의 원본 피해입니다. | ○ | `setModifier`·`setModifiers`·`setDamage` |
| `EntityDamageItemEvent` | 플레이어가 아닌 살아 있는 개체가 든·입은 내구도 있는 아이템이 깎이기 직전에 불립니다(Paper EntityDamageItemEvent). damage 는 내구성(unbreaking) 확률로 줄인 뒤의 피해량입니다. 바꿀 수 있고(0 이하면 안 깎입니다) 취소하면 안 깎입니다. | ○ | `setDamage` |
| `EntityDeathEvent` | 몹(플레이어가 아닌 생물)이 죽을 때 그 엔티티를 가진 region 스레드에서 불립니다. 플레이어는 PlayerDeathEvent 가 맡습니다. `drops()` 는 전리품 표, 장비 드롭, 안장 등 죽을 때 나올 아이템 목록입니다. 사망 소리(`deathSound`)를 바꾸거나 끌 수 있습니다. | ○ | `droppedExp`·`reviveHealth` |
| `EntityUnleashEvent` | 끈에 묶인 엔티티(동물과 배)의 끈이 풀리기 직전에 그 엔티티의 region 스레드에서 불립니다. 플레이어가 풀면 player() 와 hand() 가 있습니다. 취소하면 끈이 그대로입니다. 다만 묶인 쪽이나 붙잡은 쪽이 없어진 때와 다른 차원으로 옮긴 때는 취소해도 풀립니다. | ○ | `setDropLead(boolean)` |
| `EntityDismountEvent` | 엔티티(플레이어 포함)가 탈것에서 내리기 직전에 탈것의 region 스레드에서 불립니다. entity() 가 내리는 쪽입니다. 스스로 내리는 경우(웅크림, AI, 명령)만 취소할 수 있습니다. | ○ |  |
| `EntityExplodeEvent` | 엔티티(크리퍼, TNT, 화염구, 위더 등)가 일으킨 폭발이 블록을 부수기 직전에 폭발 region 스레드에서 불립니다. 엔티티 피해와 밀림은 이미 끝났습니다(Bukkit 과 같습니다). blocks() 는 고칠 수 있는 목록입니다. 취소하면 블록을 하나도 부수지 않고 폭발 패킷도 보내지 않습니다. | ○ | `setYield` |
| `EntityFireTicksChangeEvent` | 개체(플레이어 포함)의 남은 불 시간이 바뀌기 직전에 그 개체의 region 스레드에서 불립니다. 틱마다 저절로 줄어드는 것은 부르지 않습니다. newTicks 가 0 이하면 꺼지는 것입니다. 취소하면 옛 값이 남고, newTicks 는 바꿀 수 있습니다. | ○ | `setNewTicks` |
| `EntityInteractEvent` | 플레이어가 아닌 엔티티가 몸으로 블록을 건드려 작동시킬 때(압력판·철사 덫, 밭 밟기, 레드스톤 광석, 스컬크 감지체, 큰 흘림잎, 거북 알, 화살이 누르는 나무 버튼, 주민이 여는 문) 그 블록을 가진 region 스레드에서 불립니다(Paper EntityInteractEvent). 취소하면 그 일이 일어나지 않습니다. 플레이어가 밟을 때는 PlayerInteractEvent(PHYSICAL). | ○ |  |
| `EntityKnockbackEvent` | 생물(플레이어 포함)이 밀리기 직전에 그 생물의 region 스레드에서 불립니다. 원인은 피해, 엔티티 공격, 휩쓸기, 방패 막기, 폭발, 플러그인이 부른 것입니다. 화살의 밀어내기처럼 그냥 미는 것은 `EntityPushedByAttackEvent` 입니다. knockback() 은 지금 속도에 더할 벡터입니다. | ○ | `setKnockback` |
| `EntityMountEvent` | 엔티티(플레이어 포함)가 다른 엔티티에 타기 직전에 탈것의 region 스레드에서 불립니다. entity() 가 타는 쪽입니다. 취소하면 타지 못합니다. 보트나 광산 수레에 살아 있는 것이 탈 때는 먼저 VehicleEnterEvent 가 불립니다. 그것이 취소되면 이 이벤트는 불리지 않습니다. | ○ |  |
| `EntityPickupItemEvent` | 생물(플레이어와 몹)이 바닥 아이템을 줍기 직전에 아이템 엔티티를 가진 region 스레드에서 불립니다. 취소하면 줍지 않습니다. 몹이 들 수 없거나 지금 든 것보다 나쁜 물건은 이미 취소된 채로 불리고, 취소를 풀면 줍습니다. | ○ |  |
| `EntityPlaceEvent` | 플레이어가 아이템으로 개체(갑옷 거치대·보트·광산 수레·엔드 수정)를 놓기 직전에 불립니다. 취소하면 놓이지 않고 아이템도 그대로입니다. entity() 가 놓일 개체입니다. | ○ |  |
| `EntityPortalEvent` | 플레이어가 아닌 엔티티가 차원문(지옥문, 엔드 포털, 엔드 관문)에 충분히 머물러 다른 곳으로 넘어가기 직전에 엔티티의 region 스레드에서 불립니다. 지옥문·엔드 포털은 도착 자리(to)와 지옥문을 찾고 만드는 반경을 바꿀 수 있습니다(Paper EntityPortalEvent). 엔드 관문은 to 가 null 이고 목적 차원만 알려 줍니다. 취소하면 넘어가지 않습니다. | ○ | `to`, `searchRadius`, `canCreatePortal`, `creationRadius` |
| `EntityPortalExitEvent` | 플레이어가 아닌 엔티티가 차원문(지옥문, 엔드 포털, 엔드 관문)을 지나 도착 위치로 옮겨지기 직전에 엔티티의 region 스레드에서 불립니다 (Paper Entity#changeDimension 의 EntityPortalExitEvent — 같은 자리의 EntityTeleportEvent 뒤). | ○ | `to`·`after` |
| `EntityPoseChangeEvent` | 엔티티 자세가 바뀌기 직전에(Paper Entity#setPose 의 EntityPoseChangeEvent) 그 엔티티의 region 스레드에서 불립니다. 취소할 수 없습니다. 자세가 고정된 엔티티(fixedPose)나 같은 자세로 바꾸는 호출은 내지 않습니다. |  |  |
| `EntityPotionEffectEvent` | 살아 있는 엔티티(플레이어 포함)의 상태 효과가 걸리거나 바뀌거나 지워지기 직전에(Paper EntityPotionEffectEvent) 그 엔티티의 소유 스레드에서 불립니다. 취소하면 그 변경이 없던 일이 됩니다. 이미 같은 종류가 있을 때 override 를 바꾸면 새 값으로 덮을지를 플러그인이 정합니다. | ○ | `override` |
| `EntityRegainHealthEvent` | 생물(플레이어 포함)이 체력을 되찾기 직전(Paper LivingEntity.heal 의 EntityRegainHealthEvent)에 그 생물의 region 스레드에서 불립니다. 취소하면 회복하지 않고, 양을 바꾸면 그만큼 회복합니다(지금 체력 + 양, 최대 체력으로 자름). | ○ | `amount` |
| `EntityRemoveEvent` | 엔티티가 월드에서 빠질 때(Paper EntityRemoveEvent) 그 엔티티의 소유 스레드에서, 빠지기 직전에 불립니다. 취소할 수 없습니다. 플레이어는 내지 않고, 원인이 없는 지우기(바닐라 discard·차원 이동 등)도 내지 않습니다(Paper 와 같습니다). |  |  |
| `EntityResurrectEvent` | 살아 있는 것이 치명상을 입어 죽기 직전(bypasses_invulnerability 피해는 제외) 그 개체의 region 스레드에서 불립니다. 불사의 토템이 없으면 취소된 채로 불리고, 취소를 풀면 토템 없이 되살아납니다. 토템이 있을 때 취소하면 토템을 쓰지 않고 죽습니다. | ○ |  |
| `EntityShootBowEvent` | 살아 있는 것이 활이나 쇠뇌로 쏠 때, 발사체를 만든 뒤 월드에 넣기 전에 쏜 쪽의 region 스레드에서 불립니다(Paper EntityShootBowEvent). force 는 Paper 처럼 발사 속도(활은 힘 × 3)다. 취소하면 발사체를 없애고 쏜 화살은 이미 소비된 채 남습니다(Paper 와 같습니다). | ○ |  |
| `EntitySpawnEvent` | 엔티티가 월드에 들어가기 직전에 넣는 레벨의 region 스레드에서 불립니다. 취소하면 넣지 않습니다. 청크 로드로 복원되는 엔티티는 해당하지 않습니다. 투사체는 ProjectileLaunchEvent 로, 떨어진 아이템은 ItemSpawnEvent 로 옵니다. | ○ |  |
| `EntityTameEvent` | 늑대, 고양이, 앵무새, 말 등을 길들이거나 오실롯이 플레이어를 믿게 되기 직전에(길들이기 확률에 성공한 뒤) 그 엔티티의 region 스레드에서 불립니다. 취소하면 실패로 처리합니다(연기 입자). | ○ |  |
| `EntityTargetEvent` | 몹의 공격 대상이 바뀌기 직전(새 대상이 생기거나 대상을 잃을 때)에 몹의 region 스레드에서 불립니다. 취소하면 대상을 바꾸지 않습니다. 같은 대상을 다시 정할 때는 부르지 않습니다. 브레인으로 움직이는 몹(피글린, 호글린, 워든 등)의 공격 기억은 아직 해당하지 않습니다. | ○ | `target` |
| `EntityTeleportBlockedEvent` | 승객이 타고 있어 개체·플레이어의 플러그인 텔레포트가 거절되기 직전에 불립니다. |  | `setRetainPassengers` |
| `EntityTeleportEvent` | 플레이어가 아닌 엔티티를 플러그인이 teleport 로 옮기기 직전에 엔티티의 region 스레드에서 불립니다. 다른 월드로 가는 이동은 Paper 처럼 두 번 불립니다: 처음엔 요청한 위치로, 두 번째는 차원을 건너기 직전(Entity#changeDimension) 도착 위치로. 엔티티가 스스로 순간이동할 때(엔더맨, 셜커, 주인을 따라가는 길들인 동물, 후렴과를 먹은 몹)와 /tp 로 옮길 때도 불립니다. | ○ | `to` |
| `EntityToggleGlideEvent` | 겉날개 활공이 시작되거나 끝나기 직전에 불립니다(Paper·Bukkit EntityToggleGlideEvent). 취소하면 상태를 바꾸지 않습니다. | ○ |  |
| `EntityToggleSitEvent` | 길들인 동물(늑대·고양이·앵무새)이나 여우가 앉거나 일어서기 직전에(Paper EntityToggleSitEvent) 그 엔티티의 region 스레드에서 불립니다. 취소하면 앉은 자세가 그대로입니다. 저장된 엔티티를 불러올 때는 내지 않습니다. | ○ |  |
| `EntityToggleSwimEvent` | 헤엄(수영 자세 깃발)이 시작되거나 끝나기 직전에 불립니다(Paper·Bukkit EntityToggleSwimEvent). 취소하면 상태를 바꾸지 않습니다. | ○ |  |
| `EntityTransformEvent` | 몹이 다른 몹으로 바뀌기 직전(좀비 → 드라운드, 주민 → 좀비 주민, 돼지 → 좀비 피글린, 해골 → 스트레이, 올챙이 → 개구리, 털 깎은 무시룸 → 소 등)에 그 몹의 region 스레드에서 불립니다. transformedEntity() 는 아직 월드에 없는 새 몹입니다. 취소하면 옛 몹이 그대로 남습니다. | ○ |  |
| `ExplosionPrimeEvent` | 엔티티가 터지기 직전(Paper ExplosionPrimeEvent)에 그 엔티티의 region 스레드에서 불립니다. 크리퍼·점화된 TNT·TNT 수레·큰 불덩이· 위더 해골·위더 탄생·엔드 수정이 냅니다. | ○ | `radius`·`fire` |
| `FireworkExplodeEvent` | 불꽃 로켓이 터지기 직전(수명이 다했거나 맞았을 때)에 그 개체의 region 스레드에서 불립니다(Bukkit FireworkExplodeEvent). 취소하면 터지지 않고 계속 날아갑니다. | ○ |  |
| `ItemDespawnEvent` | 바닥 아이템이 나이가 차서(기본 6000틱) 사라지기 직전에 그 아이템의 region 스레드에서 불립니다(Paper ItemDespawnEvent). 취소하면 사라지지 않고 나이를 0 으로 되돌려 처음부터 다시 셉니다. | ○ |  |
| `ItemMergeEvent` | 바닥 아이템 둘이 합쳐지기 직전에 합치는 쪽(target)의 region 스레드에서 불립니다(Paper ItemMergeEvent). entity() 는 합쳐져 없어질 쪽, target() 은 개수가 늘어나는 쪽입니다. 취소하면 합치지 않습니다. | ○ |  |
| `ItemSpawnEvent` | 떨어진 아이템 엔티티가 월드에 들어가기 직전(블록 부수기, 버리기, 몹 전리품 등)에 넣는 region 스레드에서 불립니다. 취소하면 넣지 않습니다. | ○ |  |
| `LightningStrikeEvent` | 번개가 월드에 들어가기 직전에 불립니다(Paper LightningStrikeEvent). 취소하면 번개가 생기지 않습니다. | ○ |  |
| `PigZombieAngerEvent` | 좀비 피글린이 화낼 시간을 정한 직후(Paper PigZombieAngerEvent)에 그 몹의 region 스레드에서 불립니다. 맞았을 때·대상이 바뀔 때·모두에게 화낼 때. 취소하면 화난 대상을 지우고(시간은 그대로) 맞은 대상 목표를 멈춥니다. newAnger 를 바꾸면 그 틱 수만큼 화냅니다. | ○ | `newAnger` |
| `ProjectileHitEvent` | 투사체가 블록이나 엔티티에 맞기 직전에 투사체를 가진 region 스레드에서 불립니다. 취소하면 이번 적중을 무시하고 계속 날아갑니다(Paper 와 같습니다). 엔티티에 맞았으면 hitEntity 가, 블록에 맞았으면 hitBlock 과 hitFace 가 채워집니다. | ○ |  |
| `ProjectileLaunchEvent` | 투사체(화살, 눈덩이, 화염구, 삼지창 등)가 월드에 들어가기 직전에 넣는 region 스레드에서 불립니다. 취소하면 넣지 않습니다. | ○ |  |
| `SheepDyeWoolEvent` | 플레이어가 염료로 양털 색을 바꾸기 직전(양이 살아 있고 깎이지 않았고 색이 다를 때) 양의 소유 스레드에서 불립니다. 취소하면 양도 염료도 그대로고, color 를 바꾸면 바뀐 색으로 물듭니다(염료 하나는 그대로 줄어듭니다). color 는 양털 색 번호(0 흰색 … 15 검정). | ○ | `setColor` |
| `SnifferStateChangeEvent` | 스니퍼의 행동 상태가 바뀐 직후 그 개체의 region 스레드에서 불립니다. 알림용이라 취소할 수 없습니다. entity() 가 스니퍼입니다. |  |  |
| `TurtleLayEggEvent` | 거북이 알을 낳기 직전(Paper TurtleLayEggEvent) 그 거북의 region 스레드에서 불립니다. 알 개수는 거북 난수로 이미 정해져 있고(1~4), 취소하면 알을 놓지 않습니다(알 품기는 끝납니다). eggCount 를 1 미만으로 두면 취소로 취급하고, 4 를 넘으면 4 로 줄입니다. | ○ | `eggCount` |
| `TurtleStartDiggingEvent` | 거북이 알을 낳으려 땅을 파기 시작할 때(Paper TurtleStartDiggingEvent) 그 거북의 region 스레드에서 불립니다. 취소하면 파기 상태가 켜지지 않고(카운터가 0 에 머물러), 도착해 있는 동안 매 틱 다시 불립니다. | ○ |  |
| `WitchConsumePotionEvent` | 마녀가 손에 든 물약을 다 마시고 효과를 받기 직전(Paper WitchConsumePotionEvent) 그 마녀의 region 스레드에서 불립니다. 마시는 물약이 아닌 아이템이면 부르지 않습니다. | ○ | `potion` |
| `EntityAirChangeEvent` | 엔티티(플레이어 포함)의 남은 공기가 바뀌기 직전 엔티티의 region 스레드에서 불립니다(Paper EntityAirChangeEvent). 물속에서 줄 때, 물 밖에서 찰 때, 플러그인이 바꿀 때 모두입니다. 취소하면 공기는 그대로고 클라이언트에 지금 값을 다시 보냅니다. | ○ | `amount` |
| `EntityMoveEvent` | 플레이어가 아닌 살아 있는 엔티티가 한 틱 동안 움직이거나 방향을 바꾼 뒤 엔티티의 region 스레드에서 불립니다(Paper EntityMoveEvent). 플레이어는 PlayerMoveEvent 입니다. 취소하면 틱 시작의 자리로 돌아가고, to 를 바꾸면 그 자리로 갑니다(같은 월드). 엔티티마다 매 틱 불리므로 처리기는 가벼워야 합니다. 구독자가 없으면 서버는 이 이벤트를 만들지 않습니다. | ○ | `to` |
| `EntityPortalEnterEvent` | 엔티티(플레이어 포함)가 차원문 칸(지옥문, 엔드 포털, 엔드 관문)에 닿아 있는 틱마다 엔티티의 region 스레드에서 불립니다(Paper EntityPortalEnterEvent). 취소하면 닿지 않은 것으로 쳐서 차원문 대기가 시작되거나 이어지지 않습니다. | ○ |  |
| `EntityPortalReadyEvent` | 엔티티(플레이어 포함)가 지옥문에서 기다릴 만큼 기다려 넘어갈 준비가 된 순간 엔티티의 region 스레드에서 불립니다(Paper EntityPortalReadyEvent). 갈 월드를 바꿀 수 있습니다. 취소하면 차원문 대기를 처음부터 다시 합니다. 이어서 PlayerPortalEvent·EntityPortalEvent 가 불립니다. | ○ | `targetWorld` |
| `PhantomPreSpawnEvent` | 잠을 오래 안 잔 플레이어 위에 팬텀을 만들기 직전, 한 마리마다 그 플레이어의 region 스레드에서 불립니다(Paper PhantomPreSpawnEvent). | ○ | `abortSpawn` |
| `PreCreatureSpawnEvent` | 몹을 만들기도 전에, 스폰하려고 자리를 고른 순간 그 자리의 region 스레드에서 불립니다(Paper PreCreatureSpawnEvent). 자연 스폰(자리 검사보다 앞), 스폰 알, 발사기, 양동이, 떠돌이 상인, 지옥문의 좀비화 피글린, 마을 철 골렘, 워든이 부릅니다. 몹을 만들지 않으므로 CreatureSpawnEvent 를 취소하는 것보다 쌉니다. 이 이벤트 뒤에도 자리 검사에서 떨어져 스폰하지 않을 수 있습니다. | ○ | `abortSpawn` |
| `PreSpawnerSpawnEvent` | 스포너가 몹을 만들기 직전, 자리를 고른 순간 스포너의 region 스레드에서 불립니다(Paper PreSpawnerSpawnEvent). 취소하면 이 한 마리를 건너뛰고, 스포너는 스폰한 것처럼 다음 주기를 기다립니다. | ○ | `abortSpawn` |
| `ThrownEggHatchEvent` | 달걀이 부딪혀 깨지는 순간(누가 던졌든, 발사기든) 달걀의 region 스레드에서 불립니다(Paper ThrownEggHatchEvent). 플레이어가 던졌으면 PlayerEggThrowEvent 가 먼저입니다. |  | `hatching`, `hatches`, `hatchType` |
| `VillagerAcquireTradeEvent` | 주민이나 떠돌이 상인에게 새 거래가 생기는 순간 그 엔티티의 region 스레드에서 거래마다 한 번 불립니다(Paper VillagerAcquireTradeEvent). 거래를 다른 것으로 바꿀 수 있고, 취소하면 그 거래는 생기지 않습니다. | ○ | `recipe` |
| `VillagerReplenishTradeEvent` | 주민이 직업 블록에서 물건을 다시 채울 때 거래마다 한 번 엔티티의 region 스레드에서 불립니다(Paper VillagerReplenishTradeEvent). 취소하면 그 거래의 사용 횟수가 그대로 남습니다. | ○ |  |
| `EndermanAttackPlayerEvent` | 엔더맨이 자기를 쳐다본 플레이어를 공격할지 정할 때마다 엔더맨의 region 스레드에서 불립니다(Paper EndermanAttackPlayerEvent). 쳐다보지 않았거나 조각된 호박을 썼으면 처음부터 취소된 채로 불립니다. 취소를 풀면 쳐다본 것으로, 취소하면 쳐다보지 않은 것으로 봅니다. | ○ |  |
| `EndermanEscapeEvent` | 엔더맨이 달아나려고 순간 이동하기 직전에 엔더맨의 region 스레드에서 불립니다(Paper EndermanEscapeEvent). 취소하면 순간 이동하지 않습니다. | ○ |  |
| `EntityAddToWorldEvent` | 엔티티가 월드에 들어온 직후 엔티티의 region 스레드에서 불립니다(Paper EntityAddToWorldEvent). 새로 생긴 것, 청크를 불러와 돌아온 것, 다른 월드에서 온 것과 플레이어의 접속·리스폰·월드 이동이 모두 들어갑니다. 한 월드 안에서 다른 region 으로 넘어갈 때는 불리지 않습니다. 취소할 수 없습니다. |  |  |
| `EntityDropItemEvent` | 엔티티가 아이템을 떨어뜨리기 직전에 엔티티의 region 스레드에서 불립니다(Paper EntityDropItemEvent). 알을 낳는 닭, 뿔을 떨구는 염소, 부서진 보트와 수레 등입니다. 취소하면 아이템이 나오지 않습니다. 죽을 때의 전리품은 EntityDeathEvent, 플레이어가 버리는 것은 PlayerDropItemEvent 입니다. | ○ |  |
| `EntityInsideBlockEvent` | 엔티티나 플레이어의 몸이 닿으면 일이 생기는 블록(불, 압력판, 선인장, 거미줄, 문, 깔때기 등) 안에 있을 때 칸마다 엔티티의 region 스레드에서 불립니다(Paper EntityInsideBlockEvent). 취소하면 그 블록이 이번에 하려던 일(피해, 눌림, 느려짐 등)이 일어나지 않습니다. 플레이어의 느려짐은 클라이언트가 스스로 계산하므로 막지 못합니다. 듣는 플러그인이 없으면 서버는 이 이벤트를 만들지 않습니다. | ○ |  |
| `EntityJumpEvent` | 플레이어가 아닌 살아 있는 엔티티가 뛰기 직전에 엔티티의 region 스레드에서 불립니다(Paper EntityJumpEvent). 취소하면 뛰지 않습니다. 플레이어는 PlayerJumpEvent 입니다. | ○ |  |
| `EntityPathfindEvent` | 몹이 새 길을 찾기 직전에 목적지마다 한 번 몹의 region 스레드에서 불립니다(Paper EntityPathfindEvent). 취소하면 그 목적지를 빼고, 남은 목적지가 없으면 길을 찾지 않습니다. | ○ |  |
| `EntityRemoveFromWorldEvent` | 엔티티가 월드에서 빠진 직후 엔티티의 region 스레드에서 불립니다(Paper EntityRemoveFromWorldEvent). 죽거나 지워진 것, 청크와 함께 내려간 것, 다른 월드로 간 것과 플레이어의 퇴장·죽음·월드 이동이 모두 들어갑니다. 한 월드 안에서 다른 region 으로 넘어갈 때는 불리지 않습니다. 취소할 수 없습니다. |  |  |
| `ExperienceOrbMergeEvent` | 가까운 경험치 구슬 둘이 하나로 합쳐지기 직전에 구슬의 region 스레드에서 불립니다(Paper ExperienceOrbMergeEvent). entity() 가 남는 구슬입니다. 취소하면 합치지 않습니다. | ○ |  |
| `SheepRegrowWoolEvent` | 양이 풀을 먹고 털이 다시 자라기 직전에 양의 region 스레드에서 불립니다(Paper SheepRegrowWoolEvent). 취소하면 털이 자라지 않고 새끼 양도 더 빨리 크지 않습니다. | ○ |  |
| `SkeletonHorseTrapEvent` | 해골 말 함정이 발동하기 직전에 말의 region 스레드에서 불립니다(Paper SkeletonHorseTrapEvent). 취소하면 번개도 해골도 나오지 않고 함정으로 남습니다. | ○ |  |
| `SlimeChangeDirectionEvent` | 떠도는 슬라임이 새 방향을 고른 순간 슬라임의 region 스레드에서 불립니다(Paper SlimeChangeDirectionEvent). 취소하면 이번 틱에는 방향을 바꾸지 않습니다. | ○ | `newYaw` |
| `SlimeSplitEvent` | 죽은 슬라임이나 마그마 큐브가 작은 것들로 갈라지기 직전에 슬라임의 region 스레드에서 불립니다(Paper SlimeSplitEvent). 취소하거나 수를 0 이하로 하면 갈라지지 않습니다. | ○ | `count` |
| `SlimeSwimEvent` | 물이나 용암에 든 슬라임이 헤엄치기로 정하는 순간 슬라임의 region 스레드에서 불립니다(Paper SlimeSwimEvent). 취소하면 이번에는 떠오르지 않습니다. | ○ |  |
| `SlimeTargetLivingEntityEvent` | 슬라임이 표적을 향해 가기로 정할 때와 계속 쫓을지 정할 때 슬라임의 region 스레드에서 불립니다(Paper SlimeTargetLivingEntityEvent). 취소하면 쫓지 않습니다. | ○ |  |
| `SlimeWanderEvent` | 슬라임이나 마그마 큐브가 떠돌며 뛰기로 정하는 순간 슬라임의 region 스레드에서 불립니다(Paper SlimeWanderEvent). 취소하면 이번에는 뛰지 않습니다. | ○ |  |
| `ElderGuardianAppearanceEvent` | 엘더 가디언이 플레이어 화면에 유령처럼 나타나기 직전. 취소하면 화면에 나타나지 않습니다(채굴 피로는 그대로 걸립니다). 엘더 가디언의 region 스레드에서 불립니다. | ○ |  |
| `EnderDragonFireballHitEvent` | 드래곤 화염구가 부딪혀 숨결 구름을 만들기 직전. entity() 는 화염구입니다. 취소하면 구름이 생기지 않습니다(화염구는 사라집니다). 화염구의 region 스레드에서 불립니다. | ○ |  |
| `EnderDragonFlameEvent` | 앉은 엔더 드래곤이 숨결 구름을 뿜기 직전. 취소하면 구름이 생기지 않습니다. 드래곤의 region 스레드에서 불립니다. | ○ |  |
| `EnderDragonShootFireballEvent` | 엔더 드래곤이 화염구를 쏘기 직전. 취소하면 쏘지 않습니다. 드래곤의 region 스레드에서 불립니다. | ○ |  |
| `EntityDyeEvent` | 플레이어가 길들인 늑대·고양이의 목줄을 염료로 물들이기 직전. 색을 바꾸거나 취소할 수 있습니다. 그 동물의 region 스레드에서 불립니다. 양은 SheepDyeWoolEvent 입니다. | ○ | `color` |
| `EntityEnterBlockEvent` | 벌이 벌집·벌통에 들어가기 직전. 취소하면 들어가지 않고 400틱 동안 다시 들어가려 하지 않습니다. 그 엔티티의 region 스레드에서 불립니다. | ○ |  |
| `EntityLoadCrossbowEvent` | 엔티티(플레이어 포함)가 쇠뇌를 다 당겨 장전하기 직전. 취소하면 장전하지 않습니다. 그 엔티티의 region 스레드에서 불립니다. | ○ | `consumeItem` |
| `EntityPushedByAttackEvent` | 화살(밀어내기)·워든의 음파·호글린·파괴수·드래곤 날개·생물이 아닌 것을 때린 플레이어가 엔티티를 밀기 직전(Paper EntityPushedByEntityAttackEvent). 더할 속도를 바꾸거나 취소할 수 있습니다. 맞은 엔티티의 region 스레드에서 불립니다. | ○ | `setKnockback` |
| `PufferFishStateChangeEvent` | 복어가 부풀거나 가라앉아 모양이 한 단계 바뀌기 직전. 취소하면 그 틱에는 바뀌지 않고 다음 틱에 다시 묻습니다. 복어의 region 스레드에서 불립니다. | ○ |  |
| `ShulkerDuplicateEvent` | 셜커가 셜커 탄환에 맞아 둘로 늘기 직전. entity() 는 아직 월드에 없는 새 셜커입니다. 원래 셜커의 region 스레드에서 불립니다. | ○ |  |
| `TameableDeathMessageEvent` | 길들인 동물이 죽어 주인에게 사망 메시지를 보내기 직전. 문구를 바꾸거나 취소할 수 있습니다. 그 동물의 region 스레드에서 불립니다. | ○ | `deathMessage` |
| `TurtleGoHomeEvent` | 거북이 태어난 곳으로 돌아가기 시작하기 직전(알을 밴 거북에는 부르지 않습니다). 거북의 region 스레드에서 불립니다. | ○ |  |
| `WardenAngerChangeEvent` | 워든이 어떤 엔티티에게 더 화나기 직전. 새 화남 값(0~150)을 바꾸거나 취소할 수 있습니다. 워든의 region 스레드에서 불립니다. | ○ | `newAnger` |
| `WitchThrowPotionEvent` | 마녀가 던질 물약을 고른 뒤, 던지기 직전. 물약을 바꾸거나 취소할 수 있습니다. 마녀의 region 스레드에서 불립니다. | ○ | `potion` |
| `AreaEffectCloudApplyEvent` | 효과 구름이 안에 든 생물들에게 효과를 걸기 직전에 구름을 가진 region 스레드에서 불립니다. 목록에서 빼면 그 생물에게는 걸지 않습니다. 취소하면 아무에게도 걸지 않습니다. | ○ |  |
| `ArrowBodyCountChangeEvent` | 몸에 박힌 화살 수가 바뀌기 직전에 그 region 스레드에서 불립니다. 수를 바꿀 수 있고, 취소하면 그대로 남습니다. | ○ | `newAmount` |
| `BatToggleSleepEvent` | 박쥐가 매달려 자거나 깨어나기 직전에 박쥐를 가진 region 스레드에서 불립니다. 취소하면 지금 상태로 남습니다. | ○ |  |
| `EntityEnterLoveModeEvent` | 동물이 사랑 모드에 들어가기 직전에 동물을 가진 region 스레드에서 불립니다. 취소하면 들어가지 않습니다. 먹이는 그래도 줄어듭니다. | ○ | `ticksInLove` |
| `EntityFertilizeEggEvent` | 거북, 개구리, 스니퍼가 짝짓기로 알을 갖기 직전에 어미를 가진 region 스레드에서 불립니다. 취소하면 알을 갖지 않고 둘 다 사랑 모드가 풀립니다. | ○ | `experience` |
| `EntitySpellCastEvent` | 소환사 같은 주문 쓰는 우민이 준비를 끝내고 주문을 쓰기 직전에 그 region 스레드에서 불립니다. 취소하면 이번 주문을 쓰지 않습니다. | ○ |  |
| `EntityZapEvent` | 번개를 맞은 돼지나 주민이 다른 몹으로 바뀌기 직전에 그 region 스레드에서 불립니다. 취소하면 바뀌지 않습니다. 바뀐 몹은 아직 월드에 없습니다. | ○ |  |
| `ExpBottleEvent` | 경험치 병이 깨져 경험치를 떨어뜨리기 직전에 병을 가진 region 스레드에서 불립니다. 취소할 수 없고, 경험치를 0 으로 두면 떨어뜨리지 않습니다. |  | `experience`, `showEffect` |
| `HorseJumpEvent` | 탄 사람이 말 종류를 뛰게 하려 할 때 말을 가진 region 스레드에서 불립니다. 취소하면 앞발을 들지 않고 뛰는 소리도 나지 않습니다. 실제 높이는 탄 사람의 클라이언트가 정합니다. 낙타는 불리지 않습니다. | ○ | `power` |
| `LingeringPotionSplashEvent` | 지속 물약이 깨져 효과 구름을 월드에 넣기 직전에 물약을 가진 region 스레드에서 불립니다. 취소하면 구름이 생기지 않고 깨지는 입자도 나오지 않습니다. 물약은 그래도 사라집니다. 효과가 없는 물약은 allowsEmptyCreation 을 켜야 구름이 생깁니다. | ○ | `allowsEmptyCreation` |
| `PiglinBarterEvent` | 피글린이 물물교환으로 받은 금괴의 답례를 던지기 직전에 피글린을 가진 region 스레드에서 불립니다. 답례 목록을 바꿀 수 있고, 취소하면 아무것도 던지지 않습니다. | ○ |  |
| `PotionSplashEvent` | 투척 물약이 깨져 둘레 생물에게 효과를 걸기 직전에 물약을 가진 region 스레드에서 불립니다. 생물마다 세기(0~1)를 바꿀 수 있고, 0 으로 두면 그 생물에게는 걸지 않습니다. 취소하면 아무에게도 걸지 않고 깨지는 입자도 나오지 않습니다. 물약은 그래도 사라집니다. 물이 든 물약은 WaterBottleSplashEvent 로 불립니다. | ○ | `intensity` |
| `ProjectileCollideEvent` | 투사체가 엔티티에 부딪쳤을 때 ProjectileHitEvent 바로 앞에 투사체를 가진 region 스레드에서 불립니다. 취소하면 뒤이은 ProjectileHitEvent 가 취소된 채로 시작합니다. | ○ |  |
| `SpawnerSpawnEvent` | 스포너가 만든 엔티티를 월드에 넣기 직전에 그 region 스레드에서 불립니다. 취소하면 넣지 않고 스포너는 다음 차례를 기다립니다. 뒤이어 CreatureSpawnEvent 같은 스폰 이벤트가 따로 불립니다. | ○ |  |
| `StriderTemperatureChangeEvent` | 스트라이더가 추워서 떨기 시작하거나 멈추기 직전에 그 region 스레드에서 불립니다. 취소하면 지금 상태로 남습니다. | ○ |  |
| `TrialSpawnerSpawnEvent` | 시련 스포너가 만든 엔티티를 월드에 넣기 직전에 그 region 스레드에서 불립니다. 취소하면 이번에는 넣지 않습니다. 뒤이어 CreatureSpawnEvent 같은 스폰 이벤트가 따로 불립니다. | ○ |  |
| `VillagerCareerChangeEvent` | 주민이 직업을 얻거나 잃기 직전에 주민을 가진 region 스레드에서 불립니다. 취소하면 직업이 그대로 남습니다. | ○ | `profession` |
| `WaterBottleSplashEvent` | 물이 든 투척 물약이 깨져 둘레 생물을 적시기 직전에 물약을 가진 region 스레드에서 불립니다. 다칠 생물(물에 약한 몹), 불이 꺼질 생물, 물기를 채울 아홀로틀을 바꿀 수 있습니다. 취소하면 아무도 적시지 않고 깨지는 입자도 나오지 않습니다. 물약은 그래도 사라지고 둘레 블록의 불은 이미 꺼진 뒤입니다. | ○ |  |
| `WitchReadyPotionEvent` | 마녀가 물약을 손에 쥐고 마시기 시작하기 직전에 마녀를 가진 region 스레드에서 불립니다. 물약을 바꿀 수 있고, 취소하면 빈손이 됩니다. | ○ | `potion` |

## 블록 이벤트

상위 타입 `BlockEvent`·`BlockPistonEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `BeaconActivatedEvent` | 비콘이 켜질 때(80틱 점검에서 단 수가 0 에서 1 이상이 될 때) 블록의 region 스레드에서 불립니다. 취소할 수 없습니다(Paper 와 같습니다). |  |  |
| `BeaconDeactivatedEvent` | 비콘이 꺼질 때(80틱 점검에서 단 수가 1 이상에서 0 이 될 때) 블록의 region 스레드에서 불립니다. 취소할 수 없습니다(Paper 와 같습니다). |  |  |
| `BeaconEffectEvent` | 비콘이 범위 안 플레이어에게 효과를 주기 직전(플레이어마다) 블록의 region 스레드에서 불립니다. 취소하면 그 플레이어에게는 주지 않고, effect 를 바꾸면 바뀐 효과를 줍니다. primary 는 1차 효과인지(false 면 2차). | ○ | `setEffect` |
| `BellResonateEvent` | 종이 울린 뒤 40틱 만에 근처 습격자(48칸 안)를 빛나게 하기 직전 그 블록의 region 스레드에서 불립니다(Bukkit BellResonateEvent). 취소는 없습니다. resonated 에서 빼면 그 습격자는 빛나지 않습니다(고칠 수 있는 목록). |  |  |
| `BellRevealRaiderEvent` | 종이 울려 습격자 하나를 빛나게 하기 직전(습격자마다) 그 블록의 region 스레드에서 불립니다(Paper BellRevealRaiderEvent). 취소하면 그 습격자만 빛나지 않습니다. | ○ |  |
| `BellRingEvent` | 종이 울리기 직전(플레이어가 치거나 투사체가 맞거나 레드스톤 신호를 받을 때) 그 블록의 region 스레드에서 불립니다(Bukkit/Paper BellRingEvent). 취소하면 울리지 않습니다(소리·흔들림·통계 없음). entity 는 울린 쪽(없으면 null). | ○ |  |
| `BlockBreakBlockEvent` | 유체(물)가 흘러들거나 피스톤이 밀어 블록이 부서질 때, 드롭이 정해진 뒤 월드에 놓기 전에 그 칸 region 스레드에서 불립니다 (Paper BlockBreakBlockEvent). 취소는 없습니다. 드롭 목록과 경험치를 처리기가 바꿀 수 있고, 바뀐 값대로 떨어집니다. |  | `setExperience` |
| `BlockBreakEvent` | 플레이어가 블록을 부수기 직전에 그 블록을 소유한 region 스레드에서 불립니다. 그 자리에서 월드를 안전하게 볼 수 있습니다. 취소하면 블록이 돌아옵니다. | ○ | `setDropItems`·`setExperience` |
| `BlockBurnEvent` | 불이 옆 블록을 태워 없애거나 불로 바꾸기 직전에 불의 region 스레드에서 불립니다. 취소하면 그 블록은 타지 않습니다(TNT 도 점화되지 않습니다). | ○ |  |
| `BlockCauldronLevelChangeEvent` | 가마솥의 내용물(물·가루눈·용암 양이나 종류)이 바뀌기 직전에 그 블록의 region 스레드에서 불립니다(Bukkit CauldronLevelChangeEvent). | ○ | `setNewData` |
| `BlockDamageAbortEvent` | 플레이어가 블록 부수기를 도중에 그만뒀을 때 그 칸 region 스레드에서 불립니다(Bukkit BlockDamageAbortEvent). 취소할 수 없습니다. |  |  |
| `BlockDamageEvent` | 플레이어가 블록을 부수기 시작할 때(생존 모드), 부수는 속도를 정한 뒤 그 칸 region 스레드에서 불립니다(Bukkit BlockDamageEvent). 취소하면 부수기가 시작되지 않습니다. instaBreak 는 한 번에 부술 수 있는가이고, 처리기가 켜면 바로 부숩니다. | ○ | `setInstaBreak` |
| `BlockDestroyEvent` | 블록이 "부서져" 사라지기 직전(바닐라 Level#destroyBlock 을 타는 모든 길 — 선인장·사탕수수가 받침을 잃을 때, 물이 덮칠 때, 엔티티가 부술 때, /setblock … destroy, 플러그인 destroyBlock 등). 플레이어가 손으로 부수는 것은 BlockBreakEvent 다. | ○ | `setEffectData`·`setPlayEffect`·`setWillDrop`·`setExperience` |
| `BlockDispenseArmorEvent` | 발사기가 앞 칸 생물에게 갑옷(장착 아이템)을 입히기 직전, 입을 생물을 고른 뒤 그 칸 region 스레드에서 불립니다(Bukkit BlockDispenseArmorEvent). 취소하면 입히지 않고 아이템을 앞으로 던집니다. | ○ | `setItem` |
| `BlockDispenseEvent` | 발사기가 아이템을 앞으로 던질 때, 아이템 개체를 만든 뒤 놓기 전에 그 칸 region 스레드에서 불립니다(Bukkit BlockDispenseEvent, 기본 던지기 동작). 취소하면 던지지 않고 아이템도 그대로입니다. 아이템 종류를 바꾸면 바뀐 아이템의 발사 동작이 대신 돕니다. | ○ | `setItem`·`setVelocity` |
| `BlockDropItemEvent` | 플레이어가 블록을 부수고 떨어질 아이템이 정해진 뒤(월드에 들어가기 전) 그 블록의 region 스레드에서 불립니다. 취소하면 아무것도 떨구지 않습니다. items 에서 빼면 그 아이템은 안 떨어집니다. BlockBreakEvent#setDropItems(false) 면 부르지 않습니다. | ○ |  |
| `BlockExplodeEvent` | 엔티티가 아닌 블록이 일으킨 폭발(다른 차원의 침대, 오버월드 리스폰 정박기 등)이 블록을 부수기 직전에 폭발 region 스레드에서 불립니다. pos 는 폭발 중심 칸이고 blockType 은 터지기 전 블록입니다. 나머지 규칙은 EntityExplodeEvent 와 같습니다. | ○ | `setYield` |
| `BlockExtinguishEvent` | 불 켜진 양초·양초 케이크가 꺼지기 직전(손·물·폭발) 블록의 region 스레드에서 불립니다. 취소하면 켜진 채입니다. | ○ |  |
| `BlockFadeEvent` | 블록이 저절로 사라지거나 바뀌기 직전에 그 블록의 region 스레드에서 불립니다. 얼음과 눈이 녹는 경우, 불이 꺼지는 경우, 산호가 죽는 경우, 풀이 흙으로 바뀌는 경우, 마른 경작지가 흙으로 바뀌는 경우가 해당합니다. 취소하면 그 칸은 그대로입니다. | ○ |  |
| `BlockFailedDispenseEvent` | 발사기·공급기가 비어 있어 내보내지 못할 때 실패 소리를 내기 직전 그 칸 region 스레드에서 불립니다(Paper BlockFailedDispenseEvent). playEffect 를 끄면 소리(와 발사기의 block_activate 게임 이벤트)가 없습니다. 취소는 없습니다. |  | `setPlayEffect` |
| `BlockFertilizeEvent` | 뼛가루(플레이어·발사기)가 블록을 자라게 해 바뀔 블록이 정해진 뒤, 적용 전에 클릭한 칸의 region 스레드에서 불립니다(Paper BlockFertilizeEvent). 취소하면 아무것도 안 바뀝니다(뼛가루는 이미 줄어 있습니다). | ○ | `setBlocks` |
| `BlockFormEvent` | 블록이 저절로 만들어지기 직전에 그 블록의 region 스레드에서 불립니다. 눈이 쌓이는 경우, 물이 어는 경우, 용암과 물이 만나 흑요석·조약돌·현무암이 되는 경우, 콘크리트 가루가 굳는 경우가 해당합니다. 취소하면 그 칸은 그대로입니다. | ○ |  |
| `BlockFromToEvent` | 물이나 용암이 옆(또는 아래) 칸으로 흘러 들어가기 직전에 흐르는 칸의 region 스레드에서 불립니다. pos 는 흐르는 칸이고 toPos 는 들어갈 칸입니다. 취소하면 그 칸으로 흐르지 않습니다. 아래로 흐르기가 취소되면 그 틱에는 옆으로도 흐르지 않습니다. | ○ |  |
| `BlockGrowEvent` | 작물, 줄기, 사탕수수, 선인장, 네더 사마귀, 코코아, 달콤한 열매 덤불이 자라기 직전(무작위 틱, 뼛가루)에 그 블록의 region 스레드에서 불립니다. pos 는 바뀔 칸입니다(사탕수수, 선인장, 박 열매는 새로 생길 칸). 취소하면 자라지 않습니다. | ○ |  |
| `BlockIgniteEvent` | 칸에 불이 붙기 직전에(불붙은 화살이 초·모닥불을 켜기 직전도) 그 칸의 region 스레드에서 불립니다. 취소하면 불이 생기지 않습니다. 부싯돌은 그래도 닳고, 화염구도 그래도 씁니다. 이미 불인 칸으로 번질 때는 부르지 않습니다. | ○ |  |
| `BlockLockCheckEvent` | 플레이어가 용기나 신호기를 열려 할 때 잠금 검사 직전에(Paper BlockLockCheckEvent) 그 블록을 소유한 region 스레드에서 불립니다. 잠기지 않은 블록이나 관전자에게도 불립니다. 큰 상자는 반쪽마다 한 번씩 불립니다. 첫째는 type=right 상자이고, 막히면 둘째는 불리지 않습니다. |  | `setKeyItem`·`setResult`·`setLockedMessage`·`setLockedSound` |
| `BlockMoistureChangeEvent` | 경작지의 습도(moisture)가 바뀌기 직전(물이 가까워 7 이 되거나 마르며 1 줄 때)에 그 블록의 region 스레드에서 불립니다(Bukkit MoistureChangeEvent). 취소하면 습도가 그대로입니다. 마른 경작지가 흙으로 바뀌는 것은 BlockFadeEvent 다. | ○ |  |
| `BlockPhysicsEvent` | 이웃 블록이 바뀌어 이 블록이 갱신(neighborChanged, 모양 갱신)을 받기 직전에 그 블록의 region 스레드에서 불립니다. 아주 자주 불립니다. 취소하면 이 블록은 이번 갱신을 무시합니다. 붙어 있을 수 없는 블록도 떨어지지 않고, 레드스톤 부품도 신호를 다시 보지 않습니다. | ○ |  |
| `BlockPistonExtendEvent` | 피스톤이 늘어나기 직전. 취소하면 늘어나지 않습니다(블록도 밀리지 않습니다). | ○ |  |
| `BlockPistonRetractEvent` | 피스톤이 줄어들기 직전. 일반 피스톤은 줄어들기 시작 전에 불리며 blocks 는 빈 목록입니다. 취소하면 줄어들지 않습니다. 끈끈이 피스톤은 블록을 끌어오기 직전에 불립니다. 취소하면 머리는 들어가지만 블록은 끌려오지 않습니다. | ○ |  |
| `BlockPlaceEvent` | 플레이어가 블록을 놓기 직전에 놓을 자리를 소유한 region 스레드에서 불립니다. 취소하면 놓지 않습니다. | ○ |  |
| `BlockPreDispenseEvent` | 발사기·공급기가 고른 칸의 아이템을 내보내기 직전(발사 동작이 있는 아이템일 때, 공급기는 앞에 용기가 없을 때만) 그 칸 region 스레드에서 불립니다(Paper BlockPreDispenseEvent). 취소하면 아무것도 내보내지 않습니다(실패 소리도 없습니다). | ○ |  |
| `BlockRedstoneEvent` | 레드스톤 세기가 바뀌기 직전에 그 블록의 region 스레드에서 불립니다. 대상은 레드스톤 가루, 레버, 버튼, 압력판, 레드스톤 램프입니다. 취소 대신 새 세기를 바꿀 수 있습니다. 레버, 버튼, 램프는 켜짐(> 0)과 꺼짐(0)만 봅니다. 원래와 같은 쪽으로 돌리면 바뀌지 않습니다. |  | `setNewCurrent` |
| `BlockSpreadEvent` | 블록이 옆 칸으로 번지기 직전에 그 블록의 region 스레드에서 불립니다. 풀과 균사체가 흙으로 번지는 경우, 버섯, 덩굴, 불이 해당합니다. pos() 는 새로 생길 칸이고 source() 는 번지는 쪽 칸입니다. 취소하면 번지지 않습니다. | ○ |  |
| `CompostItemEvent` | 퇴비통에 퇴비 아이템이 들어갈 때(호퍼 등 엔티티가 아닌 쪽) 블록의 region 스레드에서 불립니다(Paper CompostItemEvent). 취소할 수 없습니다. willRaiseLevel 은 이번에 단계가 오르는가(처음 값은 확률 판정 결과). 바꾸면 그대로 따릅니다. 아이템은 어느 쪽이든 하나 줄어듭니다. |  | `setWillRaiseLevel` |
| `CrafterCraftEvent` | 자동 제작기(crafter)가 조합법을 찾아 만들기 직전에 블록의 region 스레드에서 불립니다. 취소하면 아무것도 만들지 않고 재료도 그대로입니다. result 를 바꾸면 그것을 내놓습니다(빈 아이템이면 재료만 줄고 결과는 없습니다). | ○ | `setResult` |
| `DragonEggFormEvent` | 끝 드래곤이 죽어 받침대 위에 알을 놓기 직전 그 칸 region 스레드에서 불립니다(Paper DragonEggFormEvent, BlockFormEvent 의 하위). 이미 드래곤을 잡은 적이 있으면 Paper 처럼 취소된 채로 와서(처리기가 풀면 놓습니다) 취소가 그대로면 놓지 않습니다. | ○ |  |
| `EntityCompostItemEvent` | 엔티티(플레이어·주민 포함)가 퇴비통에 퇴비 아이템을 넣을 때 블록의 region 스레드에서 불립니다(Paper EntityCompostItemEvent). 취소하면 아이템도 퇴비통도 그대로입니다. 그 밖에는 CompostItemEvent 와 같습니다. | ○ |  |
| `LeavesDecayEvent` | 나무에서 떨어진 잎이 무작위 틱으로 사라지기 직전에 그 블록의 region 스레드에서 불립니다. 취소하면 사라지지 않습니다(드롭도 없습니다). | ○ |  |
| `SignChangeEvent` | 플레이어가 표지판 글을 바꿨을 때, 새 글을 만든 뒤 적용 전에 그 칸 region 스레드에서 불립니다(Paper SignChangeEvent). 취소하면 글이 그대로입니다. 줄은 4개이고 바꾼 줄만 반영됩니다. | ○ |  |
| `TargetHitEvent` | 투사체가 과녁 블록에 맞아 신호를 정한 뒤 켜기 앞에 그 블록의 region 스레드에서 불립니다(Paper TargetHitEvent). 취소하면 신호도 발전 과제·통계도 없습니다. 신호 세기(1~15)를 바꾸면 그 세기로 켜집니다. | ○ | `setSignalStrength` |
| `TrialSpawnerStateChangeEvent` | 시련 생성기 블록의 상태가 바뀐 직후 블록의 region 스레드에서 불립니다. 알림용이라 취소할 수 없습니다. |  |  |
| `VaultStateChangeEvent` | 금고(Vault·불길한 Vault) 블록의 상태가 바뀐 직후 블록의 region 스레드에서 불립니다. 알림용이라 취소할 수 없습니다. |  |  |
| `BlockBreakProgressUpdateEvent` | 블록을 부수는 금이 바뀔 때 region 스레드에서 불립니다. |  |  |
| `BlockCanBuildEvent` | 블록을 놓을 수 있는지 서버가 판정한 뒤에 불립니다. |  | `setBuildable` |
| `BlockDispenseLootEvent` | 금고·시련 생성기가 보상을 내기 직전에 불립니다. 취소해도 금고에 넣은 열쇠는 이미 쓰였습니다. | ○ | `setLoot` |
| `BlockReceiveGameEvent` | 스컬크 감지체 등이 진동을 받기 직전에 불립니다. | ○ |  |
| `BlockShearEntityEvent` | 발사기의 가위가 동물을 깎기 직전에 불립니다. | ○ | `setDrops` |
| `FluidLevelChangeEvent` | 흐르는 액체의 양이 바뀌기 직전에 불립니다. | ○ | `setNewData` |
| `PlayerShearBlockEvent` | 플레이어가 벌집·호박을 가위로 깎기 직전에 불립니다. | ○ | `setDrops` |
| `SculkBloomEvent` | 스컬크가 퍼질 덩어리를 새로 만들기 직전에 불립니다. | ○ | `setCharge` |
| `SpongeAbsorbEvent` | 스펀지가 물을 빨아들이기 직전에 불립니다. | ○ | `setBlocks` |
| `TntPrimeEvent` | TNT 에 불이 붙기 직전에 불립니다. | ○ |  |
| `VaultDisplayItemEvent` | 금고의 전시 아이템을 바꾸기 직전에 불립니다. | ○ | `setItem` |

## 인벤토리 이벤트

상위 타입 `InventoryEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `AnvilDamagedEvent` | 모루를 쓰다가 모루 블록이 손상되기 직전(결과를 꺼낼 때 12% 확률, 만들기 모드 제외)에 메뉴를 처리하는 스레드에서 불립니다. damageState 는 손상된 뒤 모루의 모양입니다(멀쩡하면 금 간 모루, 금 간 모루면 많이 손상된 모루, 많이 손상된 모루면 BROKEN). 바꾸면 그 모양이 됩니다. | ○ | `setDamageState` |
| `BrewEvent` | 양조대가 재료 하나로 병을 바꾸기 직전(양조 시간이 끝났을 때)에 양조대의 region 스레드에서 불립니다. 취소하면 병도 재료도 그대로이고 양조는 멈춥니다(연료는 이미 썼습니다). contents() 는 양조대 다섯 칸의 스냅샷입니다(0~2 병, 3 재료, 4 연료). | ○ |  |
| `BrewingStandFuelEvent` | 양조대가 연료 칸의 블레이즈 가루를 연료로 쓰기 직전(연료가 0 이고 연료 칸에 블레이즈 가루가 있을 때)에 양조대의 region 스레드에서 불립니다. 취소하면 연료로 쓰지 않습니다. fuelPower 는 채울 연료 횟수(기본 20)이고, consuming 이 false 면 블레이즈 가루를 줄이지 않습니다. | ○ | `setFuelPower`·`setConsuming` |
| `BrewingStartEvent` | 양조대가 양조를 시작할 때(연료 1 소모 직후) 양조대의 region 스레드에서 불립니다. 취소할 수 없습니다(Paper 와 같습니다). brewingTime 은 남은 양조 틱(기본 400), recipeBrewTime 은 레시피 전체 시간(기본 400, 저장 안 됨). |  | `setBrewingTime`·`setRecipeBrewTime` |
| `CampfireStartEvent` | 모닥불에 음식을 올려 굽기 시작할 때(칸을 채우기 직전) 블록의 region 스레드에서 불립니다. 취소할 수 없습니다(Paper 와 같습니다). totalCookTime 은 그 칸의 굽는 목표 틱입니다. |  | `setTotalCookTime` |
| `CraftItemEvent` | 플레이어가 제작 결과 칸(작업대, 인벤토리 2×2)을 클릭해 꺼내기 직전에 불립니다. InventoryClickEvent 의 하위 이벤트라 그 구독자도 받습니다. 취소하면 꺼내지 않고 창을 다시 보냅니다(재료도 줄지 않습니다). | ○ |  |
| `EnchantItemEvent` | 플레이어가 마법 부여대의 제안을 눌러 마법을 부여하기 직전에 메뉴를 처리하는 스레드에서 불립니다. enchants() 는 부여될 마법(id 와 레벨)이며, 이 맵을 고치면 그대로 부여됩니다. 취소하거나, 맵을 비우거나, 바꾼 레벨 비용이 플레이어 레벨보다 크면 아무 일도 없고 레벨과 청금석도 그대로입니다. | ○ | `setExpLevelCost` |
| `FurnaceBurnEvent` | 화로(화로, 용광로, 훈연기)가 연료 하나를 태우기 시작하기 직전에 화로의 region 스레드에서 불립니다. 취소하면 연료를 쓰지 않고 불도 켜지지 않습니다. burnTime 을 바꿀 수 있고, setBurning(false) 면 불은 켜지되 연료는 줄지 않습니다. | ○ | `setBurnTime`·`setBurning` |
| `FurnaceSmeltEvent` | 화로가 재료 하나를 구워 결과 칸에 넣기 직전에 화로의 region 스레드에서 불립니다. 취소하면 재료도 그대로이고 결과도 생기지 않습니다(진행도는 처음부터 다시 셉니다). setResult 로 나올 아이템을 바꿀 수 있습니다. 결과 칸의 아이템과 합칠 수 없으면 굽지 않습니다. | ○ | `setResult` |
| `FurnaceStartSmeltEvent` | 화로·훈연기·용광로가 한 재료를 굽기 시작할 때(진행 0 에서 처음 한 틱 전) 블록의 region 스레드에서 불립니다. 취소할 수 없습니다(Paper 와 같습니다). totalCookTime 을 바꾸면 그 틱부터 쓰입니다. |  | `setTotalCookTime` |
| `InventoryClickEvent` | 플레이어가 창 안을 클릭했을 때(서버가 클릭을 재현하기 전에) 메뉴를 처리하는 스레드에서 불립니다. 취소하면 서버가 클릭을 적용하지 않고 창을 다시 보냅니다. 제작 결과 칸을 꺼내는 클릭은 하위 이벤트인 CraftItemEvent 로 옵니다. | ○ |  |
| `InventoryCloseEvent` | 창이 닫히기 직전(커서와 제작 격자를 돌려주기 전)에 닫기를 처리하는 스레드(접속이 끊겨 닫히면 전역 스레드)에서 불립니다. reason() 은 닫힌 까닭입니다(Paper InventoryCloseEvent.Reason 과 같은 값). |  |  |
| `InventoryItemMovedEvent` | 깔때기가 아이템을 실제로 옮긴 뒤 블록의 region 스레드에서 불립니다(옮기기 전은 InventoryMoveItemEvent). 알림용이라 취소할 수 없습니다. |  |  |
| `InventoryMoveItemEvent` | 깔때기(블록, 광산 수레)가 용기에서 용기로 아이템을 옮기기 직전에 깔때기의 region 스레드에서 불립니다. 취소하면 옮기지 않고, 블록 깔때기는 8 틱 쉽니다. setItem 으로 옮길 아이템을 바꿀 수 있습니다. 꺼낸 원래 아이템은 다른 것으로 바뀌어도 빠집니다(Bukkit 과 같습니다). | ○ | `setItem` |
| `InventoryOpenEvent` | 창이 열리기 직전에 그 플레이어가 선 region 의 틱 스레드에서 불립니다. 취소하면 열지 않습니다. 블록 메뉴, 제작대, 플러그인 메뉴(Player#openMenu)에서 발화합니다. | ○ | `titleOverride` |
| `InventoryPickupItemEvent` | 깔때기(블록, 광산 수레)가 땅의 아이템 엔티티를 빨아들이기 직전에 깔때기의 region 스레드에서 불립니다(Paper InventoryPickupItemEvent). 취소하면 빨아들이지 않습니다(그 틱에는 다음 아이템을 봅니다). inventory 는 이벤트 시점 스냅샷입니다. | ○ |  |
| `PrepareAnvilEvent` | 모루의 결과를 정한 직후(재료나 이름이 바뀔 때마다)에 메뉴를 처리하는 스레드에서 불립니다. 결과가 없어도(EMPTY) 불립니다. setResult 로 결과 칸에 둘 아이템을, setRepairCost 로 필요한 레벨을 바꿀 수 있습니다. 40 이상이어도 그대로 가져갈 수 있는지는 서버 규칙을 따릅니다. |  | `setResult`·`setRepairCost`·`setMaximumRepairCost` |
| `PrepareItemCraftEvent` | 제작 격자가 바뀌어 결과 칸을 새로 정하기 직전(작업대, 인벤토리 2×2)에 메뉴를 처리하는 스레드에서 불립니다. 맞는 레시피가 없어도 불립니다(결과 EMPTY). inventory() 는 바뀐 격자를 포함한 창 스냅샷입니다(결과 칸은 아직 이전 값). |  | `setResult` |
| `PrepareItemEnchantEvent` | 마법 부여대의 제안 세 가지를 정한 뒤 클라이언트에 보내기 직전에 메뉴를 처리하는 스레드에서 불립니다. offers() 는 칸 0~2 의 제안입니다(제안이 없으면 null). 목록 안에서 바꾸면 그대로 보입니다. 취소하면 세 칸 모두 제안이 없습니다. | ○ |  |
| `TradeSelectEvent` | 거래 창에서 플레이어가 왼쪽 목록의 다른 거래를 눌렀을 때(Bukkit TradeSelectEvent). 서버가 재료를 지불 칸으로 옮기기 전에 불립니다. index 가 새로 고른 거래 번호이고, 창(inventory)의 selectedIndex 는 아직 이전 번호입니다. | ○ |  |
| `FurnaceExtractEvent` | 화로에서 결과를 꺼내 경험치를 줄 때 불립니다. |  | `setExperience` |
| `HopperInventorySearchEvent` | 깔때기가 옮길 상대 용기를 찾은 뒤에 불립니다. |  | `useMenu`·`useNone` |
| `InventoryCreativeEvent` | 크리에이티브 플레이어가 칸을 바꾸기 직전에 불립니다. | ○ | `setItem` |
| `PrepareResultEvent` | 작업대류 창의 결과 칸이 정해질 때 불립니다. |  | `setResult` |
| `SmithItemEvent` | 대장장이 작업대에서 결과를 꺼내기 직전에 불립니다. | ○ |  |

## 월드와 청크 이벤트

상위 타입 `WorldEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `ChunkLoadEvent` | 청크가 로드돼 설치된 직후 그 청크를 가진 region 스레드에서 불립니다. chunk() 로 청크 핸들을 얻습니다. |  |  |
| `ChunkPopulateEvent` | 이번에 새로 만들어진 청크가 불러와진 뒤, 그 청크의 엔티티까지 불러와진 직후에 한 번 그 청크를 가진 region 스레드에서 불립니다(Bukkit ChunkPopulateEvent). |  |  |
| `ChunkUnloadEvent` | 청크가 메모리에서 내려간 직후(청크 데이터 저장은 이 이벤트 뒤에 보냅니다) 그 청크를 가진 region 스레드에서 불립니다. chunk() 로 청크 핸들을 얻습니다. |  | `saveChunk` |
| `EntitiesLoadEvent` | 청크의 엔티티가 모두 불러와진 직후 그 청크를 가진 region 스레드에서 불립니다(Bukkit EntitiesLoadEvent). 저장된 엔티티(디스크)와 생성 때 놓인 엔티티가 들어 있고, 비어 있어도 불립니다. 취소할 수 없습니다. |  |  |
| `EntitiesUnloadEvent` | 청크가 내려가기 전(엔티티를 저장하고 내리기 앞, ChunkUnloadEvent 앞) 그 청크를 가진 region 스레드에서 불립니다(Bukkit EntitiesUnloadEvent). 그 청크에 있던 엔티티가 들어 있고, 비어 있어도 불립니다. 취소할 수 없습니다. |  |  |
| `GameRuleChangeEvent` | /gamerule 로 규칙 값을 바꾸기 직전에 명령을 실행하는 스레드에서 불립니다. 값(문자열 true/false/숫자)을 바꾸거나 취소할 수 있습니다. 취소하면 값은 그대로지만 명령은 성공으로 끝나고 지금 값을 알립니다(Paper WorldGameRuleChangeEvent 와 같습니다). | ○ | `value` |
| `GenericGameEvent` | 게임 이벤트(발소리·블록 열림·폭발 등 진동이 되는 일)가 퍼지기 직전(Paper GenericGameEvent) 그 이벤트가 난 칸을 가진 region 스레드에서 불립니다. 매우 자주 불리므로 구독자가 있을 때만 만듭니다. | ○ | `radius` |
| `LootGenerateEvent` | 전리품 표가 컨테이너를 채우기 직전(표를 굴린 뒤, 칸에 나누기 전)에 그 컨테이너를 가진 스레드에서 불립니다(Paper LootGenerateEvent 와 같은 자리). 취소하면 컨테이너는 채워지지 않습니다. loot 를 고치면 고친 목록이 칸에 나뉩니다(null 은 빈 스택으로 봅니다). | ○ | `setLoot` |
| `LootableReplenishEvent` | 전리품 용기를 다시 채우기 직전(Paper LootableInventoryReplenishEvent 와 같은 자리). lootables.auto-replenish 가 켜져 있고 다음 채우기 때가 지난 용기를 플레이어가 열 때만 불립니다. 그 플레이어가 털 수 없으면(이미 털어 감) 취소된 채로 시작합니다. | ○ |  |
| `PortalCreateEvent` | 차원문 블록이 만들어지기 직전에 그 칸의 region 스레드에서 불립니다. FIRE: 불로 틀 안을 점화해 지옥문이 만들어질 때. NETHER_PAIR: 도착 쪽에 지옥문을 새로 만들 때. END_PLATFORM: 엔드로 들어간 엔티티를 위해 흑요석 발판을 만들 때. blocks 는 놓일 블록입니다. | ○ |  |
| `SpawnChangeEvent` | 월드 스폰 위치가 바뀐 직후(/setworldspawn, World#setSpawnLocation) 접속자에게 알리기 전에 불립니다(Bukkit SpawnChangeEvent). 위치가 그대로면 부르지 않습니다. 취소할 수 없습니다. |  |  |
| `StructuresLocateEvent` | 가장 가까운 구조물을 찾기 직전에 찾기를 부른 스레드에서 불립니다(Paper StructuresLocateEvent). /locate structure, 엔더의 눈, 탐험 지도, 돌고래, 플러그인의 찾기가 모두 거칩니다. 취소하면 못 찾은 것이 되고, setResult 로 답을 정하면 찾지 않고 그 답을 씁니다. | ○ | `setStructures`·`setRadius`·`setFindUnexplored`·`setResult` |
| `StructureGenerateEvent` | 구조물이 청크 하나에 놓이기 직전에 불립니다(Bukkit AsyncStructureGenerateEvent). 월드 생성이면 청크 생성 스레드에서(비동기), 명령·플러그인 배치면 region 스레드에서 불립니다. 변형기를 더하면 이 청크에 놓는 블록·엔티티를 하나씩 바꾸거나 뺄 수 있습니다. 여러 청크에 걸친 구조물은 청크마다 한 번씩 불립니다. 취소할 수 없습니다. |  | `addTransform` |
| `StructureStartEvent` | 월드 생성이 구조물의 시작점을 만든 뒤 받아들이기 직전에 청크 생성 스레드에서 불립니다(비동기, Paper AsyncStructureSpawnEvent). 취소하면 그 구조물은 생기지 않습니다. 시작점마다 한 번만 묻고 답은 월드에 남습니다. | ○ |  |
| `StructureGrowEvent` | 묘목이 자연스럽게 나무로 자랄 때, 놓일 블록을 다 정한 뒤 적용 전에 그 칸 region 스레드에서 불립니다(Paper/Bukkit StructureGrowEvent). 취소하면 아무것도 놓이지 않고 묘목이 그대로입니다. blocks 에서 항목을 빼거나 바꾸면 남은 것만 놓입니다. | ○ | `setBlocks` |
| `ThunderChangeEvent` | 천둥이 켜지거나 꺼지기 직전에 불립니다(Paper ThunderChangeEvent). 값이 이미 같으면 부르지 않습니다. 취소하면 값이 바뀌지 않습니다. | ○ |  |
| `TimeSkipEvent` | 하루 시각이 건너뛰기 직전에 불립니다(Paper TimeSkipEvent). 취소하면 시각이 바뀌지 않습니다(밤 건너뛰기는 깨우기도 하지 않습니다). skipAmount 를 바꾸면 그만큼만 건너뜁니다. | ○ | `setSkipAmount` |
| `WeatherChangeEvent` | 비가 켜지거나 꺼지기 직전에 불립니다(Paper WeatherChangeEvent). 값이 이미 같으면 부르지 않습니다. 취소하면 값이 바뀌지 않습니다. 자연 순환(NATURAL, 시간 상수가 0 이 될 때), /weather(COMMAND), 밤 건너뛰기(SLEEP), 플러그인 API(PLUGIN)에서 옵니다. | ○ |  |
| `WorldBorderBoundsChangeEvent` | 월드 경계의 크기를 바꾸기 직전(Paper WorldBorderBoundsChangeEvent 와 같은 자리). 새 크기·시간을 고치거나 취소할 수 있습니다. started=true 는 보간(서서히) 시작, false 는 즉시 바꾸기(setSize, 또는 크기가 같은 lerp). | ○ | `newSize`·`duration` |
| `WorldBorderBoundsChangeFinishEvent` | 월드 경계 보간이 끝난 틱에, 정적 크기로 바뀌기 직전 불립니다(Paper WorldBorderBoundsChangeFinishEvent). 취소할 수 없습니다. |  |  |
| `WorldBorderCenterChangeEvent` | 월드 경계의 중심을 바꾸기 직전(Paper WorldBorderCenterChangeEvent 와 같은 자리). 새 중심을 고치거나 취소할 수 있습니다(취소하면 중심 그대로). 중심 y 는 늘 0 입니다. 보더를 바꾸는 스레드(명령·플러그인·서버 틱)에서 불립니다. | ○ |  |
| `WorldInitEvent` | 추가 월드가 목록에 올라온 직후, WorldLoadEvent 바로 앞(Bukkit WorldInitEvent). 서버 시작 때의 기본 세 차원에는 오지 않습니다. Paper 는 스폰 준비 전에 보내므로 플러그인이 여기서 그 월드의 설정을 바꾸곤 합니다(예: setKeepSpawnInMemory). |  |  |
| `WorldLoadEvent` | 추가 월드가 올라와 틱을 돌기 시작한 직후(Bukkit WorldLoadEvent). 서버 시작 때의 기본 세 차원에는 오지 않습니다. 그때는 ServerLoadEvent 가 불립니다. |  |  |
| `WorldSaveEvent` | 월드를 저장하기 시작할 때(저장 명령·플러그인의 World#save·자동 저장 주기·월드 내리기 저장) 불립니다(Bukkit WorldSaveEvent). Paper 는 ServerLevel.save 맨 앞에서 부릅니다. 취소할 수 없습니다. |  |  |
| `WorldUnloadEvent` | 추가 월드를 내리기 직전(Bukkit WorldUnloadEvent). 취소하면 내리지 않습니다. 이때 월드 안에 플레이어는 없습니다. | ○ |  |
| `RaidFinishEvent` | 습격이 승리나 패배로 끝난 직후 습격을 가진 region 스레드에서 불립니다. 취소할 수 없습니다. raid().status() 가 결과입니다. |  |  |
| `RaidSpawnWaveEvent` | 습격의 파도 하나가 다 나온 직후 습격을 가진 region 스레드에서 불립니다. 취소할 수 없습니다. |  |  |
| `RaidStopEvent` | 습격이 사라지기 직전에 습격을 가진 region 스레드에서 불립니다. 취소할 수 없습니다. 게임 규칙 disableRaids 로 멈출 때는 불리지 않습니다. |  |  |
| `RaidTriggerEvent` | 습격 징조가 있는 플레이어가 마을에서 습격을 일으키거나 진행 중인 습격의 단계를 올리기 직전에 그 region 스레드에서 불립니다. 취소하면 습격이 생기거나 커지지 않고, 플레이어의 습격 징조 효과가 사라집니다. | ○ |  |

## 서버 이벤트

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `AsyncTabCompleteEvent` | 명령 자동완성 요청. 비동기 이벤트입니다(Paper AsyncTabCompleteEvent). 플레이어가 Tab 을 눌러 서버에 후보를 물으면, 서버가 명령 트리를 보기 전에 불립니다. 처리기가 후보를 채우거나 handled 로 표시하면 서버는 그 후보만 보냅니다. | ○ | `setHandled` |
| `CommandExecutedEvent` | 명령 실행이 끝난 뒤 전역 스레드에서 불립니다. 문법 오류로 실행되지 않은 명령은 부르지 않습니다(UnknownCommandEvent). 알림용입니다. |  |  |
| `DataPacksReloadedEvent` | 데이터 팩을 다시 읽어 새 데이터(태그·레시피·함수·명령 트리)를 다 적용한 뒤 전역 스레드에서 불립니다(Paper ServerResourcesReloadedEvent 자리). |  |  |
| `FunctionCommandEvent` | 데이터 팩 함수 안의 명령 한 줄 실행 직전에 전역 스레드(명령 큐)에서 불립니다. 취소하면 그 줄만 건너뜁니다(뒷줄은 그대로 실행합니다). 함수 줄은 틱마다 수천 번 돌 수 있으니 핸들러는 가볍게 씁니다. | ○ |  |
| `FunctionExecuteEvent` | 데이터 팩 함수 실행 직전에 전역 스레드(명령 큐)에서 불립니다. 취소하면 그 함수 본문을 통째로 건너뜁니다. | ○ |  |
| `MapInitializeEvent` | 지도 데이터가 처음 올라올 때(디스크에서 처음 읽었거나 새 지도·잠근 복사본이 만들어졌을 때) 불립니다(Bukkit MapInitializeEvent, 바닐라 getMapData·setMapData 가 있던 자리). 지도 번호만 들고 있습니다 — 그리기 도구를 붙이려면 그 번호로 지도 보기를 얻습니다. |  |  |
| `PluginDisableEvent` | 플러그인이 꺼지기 직전. |  |  |
| `PluginEnableEvent` | 플러그인이 켜진 직후. |  |  |
| `PrivateMessageEvent` | 귓속말 명령(/msg·/tell·/w)이 보내지기 직전에 불립니다. 취소하면 보낸 쪽과 받는 쪽 모두에게 아무것도 가지 않습니다. | ○ |  |
| `RegionTickEndEvent` | region 틱 본문이 끝날 때 그 region 스레드에서 불립니다(Furnace 전용). 플레이어 처리·자동 저장 걸음까지 끝난 뒤입니다. 처리기에서 바꾼 것은 다음 틱에 방송됩니다. |  |  |
| `RegionTickStartEvent` | region 틱이 시작될 때 그 region 스레드에서 불립니다(Furnace 전용). 차례: region 작업 큐·지연 작업(region 스케줄러) → 이 이벤트 → 월드 진행(예약 틱·청크·엔티티) → 플레이어 처리 → RegionTickEndEvent. region 마다 따로 불립니다. |  |  |
| `RemoteServerCommandEvent` | RCON 명령 실행 직전에 RCON 연결 스레드에서 불립니다(Paper RemoteServerCommandEvent 와 같은 자리). 취소하거나 바꿀 수 있습니다. 취소하면 명령을 실행하지 않고 빈 응답을 돌려줍니다. 콘솔 입력의 ServerCommandEvent 는 이때 불리지 않습니다. | ○ | `command` |
| `ServerCommandEvent` | 콘솔 명령 실행 직전에 콘솔 입력 스레드에서 불립니다. 취소하거나 바꿀 수 있습니다. | ○ | `command` |
| `ServerListPingEvent` | 서버 목록(멀티플레이 화면)이 상태를 물을 때 네트워크 스레드에서 불립니다. 월드 상태를 직접 보지 않습니다. 응답의 MOTD 와 인원을 바꿀 수 있습니다. | ○ | `setMotd`·`setNumPlayers`·`setMaxPlayers`·`setHidePlayers`·`setVersionName`·`setProtocol` |
| `ServerLoadEvent` | 서버 시작 완료("Done") 직후, 모든 플러그인이 켜진 뒤에 한 번 시작 스레드에서 불립니다. 전체 다시 읽기(/reload confirm·Server.reload) 끝에도 전역 스레드에서 불립니다. |  |  |
| `ServerShutdownEvent` | 서버 종료가 시작될 때 플러그인을 끄기 전에 한 번 불립니다. 종료를 시작한 스레드(종료 스레드)에서 불립니다. 이 시점에는 모든 것이 아직 살아 있습니다. 접속자는 접속해 있고, region 스레드는 틱을 돌며, 스케줄러가 작업을 받습니다. 이어서 플러그인을 끄고, 접속자를 내보내고, 청크와 플레이어를 저장합니다. |  |  |
| `ServerTickEndEvent` | 서버(전역) 틱이 끝날 때 전역 스레드에서 불립니다(Paper ServerTickEndEvent). |  |  |
| `ServerTickStartEvent` | 서버(전역) 틱이 시작될 때 전역 스레드에서 불립니다(Paper ServerTickStartEvent). |  |  |
| `ServiceRegisterEvent` | 서비스 제공자가 등록된 직후에 불립니다. 등록을 부른 스레드에서 불리므로 전역 스레드가 아닐 수 있습니다. |  |  |
| `ServiceUnregisterEvent` | 서비스 제공자가 풀린 직후(플러그인이 꺼져 풀린 경우 포함). 해제를 부른 스레드에서 불립니다. |  |  |
| `UnknownCommandEvent` | 명령을 읽다가 문법 오류(없는 명령·인자 오류)가 나면, 오류 문구를 보내기 직전에 전역 스레드에서 불립니다(Paper UnknownCommandEvent). message 가 null 이면 아무 문구도 보내지 않습니다. |  | `message` |
| `FillProfileEvent` | 세션 서버가 머리(skull)의 스킨이 든 프로필을 준 뒤, 그 값을 쓰기 전에 불립니다. 못 받았으면 불리지 않습니다. 비동기 이벤트입니다. 블로킹 작업을 해도 됩니다. |  | `properties` |
| `LookupProfileEvent` | 이름으로 Mojang 에 물어 프로필을 찾은 뒤, 그 결과를 쓰기 전에 불립니다. 플러그인이 PreLookupProfileEvent 에서 UUID 를 정했거나 못 찾았으면 불리지 않습니다. 비동기 이벤트입니다. 블로킹 작업을 해도 됩니다. |  | `properties` |
| `PreFillProfileEvent` | 머리(skull)의 프로필에 스킨을 채우려고 세션 서버에 묻기 직전에 불립니다. 프로필에 "textures" 속성이 있으면 묻지 않고 그대로 씁니다. 비동기 이벤트입니다. 블로킹 작업을 해도 됩니다. |  | `profile`, `properties` |
| `PreLookupProfileEvent` | 이름으로 Mojang 에 UUID 를 묻기 직전에 불립니다(사용자 캐시에 없을 때만). UUID 를 정해 주면 묻지 않고 그 값을 씁니다. 비동기 이벤트입니다. 블로킹 작업을 해도 됩니다. |  | `uniqueId`, `properties` |
| `ProfileWhitelistVerifyEvent` | 접속하려는 사람이 화이트리스트에 걸리는지 서버가 정한 뒤, 그 답을 쓰기 전에 불립니다. 화이트리스트가 꺼져 있어도 불립니다. 처리기는 답과 쫓아낼 때의 문구를 바꿀 수 있습니다. 접속 연결의 네트워크 스레드에서 불립니다(PlayerLoginEvent 와 같습니다). |  | `setWhitelisted`, `kickMessage` |
| `ServerQueryEvent` | GameSpy4 질의(enable-query)에 답하기 직전에 불립니다. 처리기는 답에 실을 값을 바꿀 수 있습니다. 전체 정보(FULL) 답은 5초 동안 다시 쓰이므로 그 사이의 질의에는 불리지 않습니다. 비동기 이벤트입니다(질의 전용 스레드). 오래 걸리면 그동안 다른 질의가 답을 못 받습니다. |  | `motd`, `map`, `currentPlayers`, `maxPlayers`, `port`, `hostname`, `gameVersion`, `serverVersion`, `plugins`, `players` |
| `WhitelistStateUpdateEvent` | 화이트리스트에 누군가를 넣거나 빼기 직전에 불립니다(명령·API 모두). 취소하면 목록이 그대로다 — 명령의 답은 바닐라 성공 문구 그대로 나갑니다(Paper 와 같습니다). 바꾸는 스레드(명령이면 전역 스레드)에서 불립니다. | ○ |  |
| `WhitelistToggleEvent` | 화이트리스트를 켜거나 끄기 직전에 불립니다(명령·API 모두). 막을 수는 없습니다. 바꾸는 스레드(명령이면 전역 스레드)에서 불립니다. |  |  |
| `ServerInternalErrorEvent` | 서버가 스스로 넘기고 계속 도는 안쪽 오류(엔티티·블록 엔티티 틱 실패, 저장 실패)를 로그에 남긴 직후에 불립니다. 취소할 수 없습니다. 틱 오류는 그 region 스레드에서(isAsync()==false), 저장 오류는 파일 스레드에서(isAsync()==true) 불립니다. |  |  |

## 탈것 이벤트

상위 타입 `VehicleEvent` 로 등록하면 그 아래 이벤트를 모두 받습니다.

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `VehicleDamageEvent` | 보트·광산 수레가 피해를 받을 때(피해량이 쌓이기 전) 그 엔티티를 가진 region 스레드에서 불립니다. 취소하면 피해가 없습니다. 피해량을 바꿀 수 있습니다(Paper VehicleDamageEvent). | ○ | `setDamage` |
| `VehicleDestroyEvent` | 보트·광산 수레가 부서지기 직전(피해가 쌓여 40 을 넘거나 창조 모드가 때릴 때) 그 엔티티를 가진 region 스레드에서 불립니다. 취소하면 부서지지 않고 피해량이 40 으로 고정됩니다(Paper VehicleDestroyEvent). | ○ |  |
| `VehicleEnterEvent` | 살아 있는 것(플레이어 포함)이 보트나 광산 수레(상자 보트와 상자 수레 포함)에 타기 직전에 탈것의 region 스레드에서 불립니다. 취소하면 타지 못합니다. 이 이벤트가 통과하면 이어서 EntityMountEvent 가 불립니다. | ○ |  |
| `VehicleExitEvent` | 살아 있는 것(플레이어 포함)이 보트나 광산 수레에서 내리기 직전에 탈것의 region 스레드에서 불립니다. 스스로 내리는 경우만 취소할 수 있습니다(isCancellable). 이 이벤트가 통과하면 이어서 EntityDismountEvent 가 불립니다. | ○ |  |
| `VehicleMoveEvent` | 보트·광산 수레의 위치나 방향이 틱 동안 바뀌었을 때, 움직임 뒤(VehicleUpdateEvent 다음)에 그 엔티티를 가진 region 스레드에서 불립니다(Paper VehicleMoveEvent). 광산 수레는 그 틱 시작 때와, 보트는 지난 틱 움직임 뒤와 견줍니다(보트는 첫 틱엔 안 불립니다). |  |  |
| `VehicleUpdateEvent` | 보트·광산 수레가 틱을 끝낼 때마다(움직임 뒤) 그 엔티티를 가진 region 스레드에서 불립니다(Paper VehicleUpdateEvent). |  |  |
| `VehicleBlockCollisionEvent` | 탈것(보트, 광산 수레, 말, 돼지, 스트라이더)이 옆으로 움직이다 블록에 부딪힌 순간 탈것의 region 스레드에서 불립니다(Paper VehicleBlockCollisionEvent). 취소할 수 없습니다. 듣는 플러그인이 없으면 서버는 이 이벤트를 만들지 않습니다. |  |  |
| `VehicleEntityCollisionEvent` | 보트나 광산 수레가 다른 엔티티나 플레이어와 부딪힌 순간 탈것의 region 스레드에서 불립니다(Paper VehicleEntityCollisionEvent). 취소하면 서로 밀지 않고 수레에 태우지도 않습니다. | ○ |  |

## 매다는 것(액자·그림) 이벤트

| 이벤트 | 언제 불리는가 | 취소 | 바꿀 수 있는 것 |
|---|---|:-:|---|
| `HangingBreakEvent` | 그림·액자·끈 매듭 같은 걸이 엔티티가 부서지기 직전에 그 엔티티를 가진 region 스레드에서 불립니다. 취소하면 부서지지 않습니다(Paper HangingBreakEvent). | ○ |  |
| `HangingPlaceEvent` | 그림·액자(발광 액자 포함)를 아이템으로 걸 때, 붙을 수 있는지 확인한 뒤 월드에 넣기 전에 그 칸을 가진 region 스레드에서 불립니다(Paper HangingPlaceEvent). entity() 는 아직 월드에 없는 걸이 엔티티입니다. 취소하면 놓지 않고 아이템도 줄지 않습니다. 끌던 동물을 울타리에 묶어 매듭이 생길 때도 불리며, 이때 면은 self 이고 아이템은 비었고 매듭은 이미 월드에 있습니다. | ○ |  |

## 관련 레퍼런스

- [이벤트](ref:event)
