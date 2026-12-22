+++
title = "패킷 목록"
description = "플레이 중에 오가는 모든 패킷이 언제, 무엇을 하는지 정리한 표."
+++

[패킷과 연결](api:packets)에서 쓰는 `PacketTypes` 의 모든 패킷을 하나씩 설명합니다. 이름은 바닐라의 패킷 이름을 대문자로 쓴 것입니다(예: `PacketTypes.Clientbound.SYSTEM_CHAT`). 패킷 번호와 바이트 배치는 몰라도 됩니다.

방향은 서버가 보내는 쪽(**Clientbound**, 서버→클라이언트)과 클라이언트가 보내는 쪽(**Serverbound**, 클라이언트→서버) 둘로 나뉩니다. 이름 옆의 ◆ 는 전용 타입(`ClientboundSystemChatPacket` 처럼)이 있다는 표시입니다. 표시가 없는 패킷은 `GenericPacket` 으로 바닐라 필드 이름을 써서 읽고 바꿉니다.

같은 이름이 양쪽에 모두 있는 패킷(`KEEP_ALIVE`, `MOVE_VEHICLE`, `SET_CARRIED_ITEM` 등)은 방향에 따라 의미가 다르니 `Clientbound`·`Serverbound` 중 어느 쪽인지 꼭 확인하세요. 서버가 그 버전에서 풀지 못하는 패킷은 관찰과 취소만 됩니다.

## 서버 → 클라이언트 (124종)

### 접속과 연결

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `BUNDLE_DELIMITER` | 번들의 시작과 끝을 표시합니다. 이 사이에 든 패킷은 클라이언트가 한 프레임에 모아서 처리합니다. |
| `LOGIN` | 접속을 마친 직후 한 번 보냅니다. 플레이어의 엔티티 번호, 하드코어 여부, 월드 목록, 시야·시뮬레이션 거리, 게임 모드 같은 시작 정보가 들어 있습니다. |
| `DISCONNECT` ◆ | 플레이어를 내보내며 이유를 화면에 띄웁니다. 킥할 때 쓰입니다. |
| `KEEP_ALIVE` | 연결이 살아 있는지 확인합니다. 클라이언트가 같은 번호로 답하지 않으면 시간 초과로 끊깁니다. |
| `PING` | 클라이언트에 번호를 보내 왕복 시간을 잽니다. 클라이언트는 `pong` 으로 답합니다. |
| `PONG_RESPONSE` | 접속 전 서버 목록에서 보낸 핑 요청에 답합니다. |
| `START_CONFIGURATION` | 플레이어를 구성 단계로 되돌립니다. 리소스 팩을 바꾸거나 레지스트리를 다시 보낼 때 쓰입니다. |
| `TRANSFER` | 플레이어를 다른 서버로 옮깁니다. 클라이언트가 새 주소로 다시 접속합니다. |
| `COOKIE_REQUEST` | 클라이언트에 저장된 쿠키 값을 읽어 오라고 요청합니다. |
| `STORE_COOKIE` | 클라이언트에 쿠키 값을 저장하게 합니다. 서버를 옮겨도 남아 있습니다. |
| `CUSTOM_PAYLOAD` ◆ | 플러그인이 정한 채널 이름으로 임의의 데이터를 보냅니다. 모드·클라이언트와 주고받는 통로입니다. |
| `CUSTOM_REPORT_DETAILS` | 클라이언트가 충돌 보고서를 만들 때 덧붙일 서버 쪽 정보를 보냅니다. |
| `SERVER_LINKS` | 화면의 일시 정지 메뉴에 나오는 서버 링크(웹사이트, 문의 등)를 보냅니다. |
| `SERVER_DATA` | 서버 목록에 보이는 MOTD 와 아이콘 정보입니다. 접속 중인 클라이언트에도 보냅니다. |
| `RESOURCE_PACK_PUSH` | 클라이언트에 리소스 팩을 내려받아 적용하라고 합니다. 여러 팩을 겹쳐 쓸 수 있습니다. |
| `RESOURCE_PACK_POP` | 적용했던 리소스 팩을 하나 또는 전부 제거합니다. |
| `DEBUG_SAMPLE` | F3 화면의 틱 시간 그래프용 표본을 보냅니다. 클라이언트가 구독했을 때만 갑니다. |

### 채팅과 화면 글자

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `SYSTEM_CHAT` ◆ | 서버가 보내는 일반 채팅 줄입니다. 명령 결과, 알림, 플러그인 메시지가 이 패킷으로 갑니다. 액션바로 보낼 수도 있습니다. |
| `PLAYER_CHAT` | 서명이 붙은 플레이어 채팅입니다. 보낸 사람, 서명, 순번이 함께 갑니다. |
| `DISGUISED_CHAT` | 서명 없이 채팅 형식으로 보여 주는 메시지입니다. `/say`, `/msg` 가 이것을 씁니다. |
| `DELETE_CHAT` | 이미 보낸 플레이어 채팅 한 줄을 지웁니다. |
| `SET_ACTION_BAR_TEXT` ◆ | 핫바 위의 한 줄 글자를 바꿉니다. |
| `SET_TITLE_TEXT` ◆ | 화면 가운데의 큰 제목 글자를 정합니다. |
| `SET_SUBTITLE_TEXT` ◆ | 제목 아래의 작은 부제를 정합니다. |
| `SET_TITLES_ANIMATION` ◆ | 제목이 나타나고 머물다 사라지는 시간(틱)을 정합니다. |
| `CLEAR_TITLES` ◆ | 화면의 제목과 부제를 지우거나 시간 설정까지 초기화합니다. |
| `TAB_LIST` | 탭 목록의 머리말과 꼬리말 글자를 정합니다. |
| `COMMAND_SUGGESTIONS` | 채팅창에서 Tab 을 눌렀을 때의 자동 완성 후보를 돌려줍니다. |
| `COMMANDS` | 클라이언트에 명령 트리(어떤 명령과 인자가 있는지)를 보냅니다. 입력 중 색 표시와 자동 완성에 쓰입니다. |
| `CUSTOM_CHAT_COMPLETIONS` | 채팅 자동 완성 목록에 이름을 추가·제거하거나 바꿉니다. |
| `SOUND` ◆ | 정해진 위치에서 소리를 재생합니다. |
| `SOUND_ENTITY` | 엔티티를 따라다니는 소리를 재생합니다. |
| `STOP_SOUND` | 재생 중인 소리를 멈춥니다. |

### 블록과 월드

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `BLOCK_UPDATE` ◆ | 블록 한 칸이 바뀌었음을 알립니다. |
| `SECTION_BLOCKS_UPDATE` | 같은 16×16×16 구역 안에서 여러 블록이 한꺼번에 바뀌었음을 알립니다. |
| `BLOCK_CHANGED_ACK` | 플레이어가 보낸 블록 파괴·설치 요청을 서버가 처리했다고 알려, 클라이언트가 예측해 둔 변화를 확정하게 합니다. |
| `BLOCK_DESTRUCTION` | 블록이 부서지는 진행 정도(금 가는 단계)를 다른 플레이어에게도 보여 줍니다. |
| `BLOCK_ENTITY_DATA` | 상자·표지판·스포너처럼 데이터가 붙은 블록의 내용을 보냅니다. |
| `BLOCK_EVENT` | 상자 열림, 피스톤 움직임, 음표 블록처럼 블록이 일으키는 짧은 동작을 알립니다. |
| `LEVEL_CHUNK_WITH_LIGHT` | 청크 하나의 블록, 바이옴, 빛 정보를 통째로 보냅니다. 플레이어가 다가가면 가장 많이 가는 패킷입니다. |
| `FORGET_LEVEL_CHUNK` | 클라이언트가 해당 청크를 메모리에서 버리게 합니다. 플레이어가 멀어질 때 갑니다. |
| `CHUNK_BATCH_START` | 청크 묶음 전송이 시작됩니다. |
| `CHUNK_BATCH_FINISHED` | 청크 묶음 전송이 끝났고 몇 개를 보냈는지 알립니다. 클라이언트는 `chunk_batch_received` 로 답해 받는 속도를 조절합니다. |
| `CHUNKS_BIOMES` | 청크의 바이옴만 다시 보냅니다. |
| `LIGHT_UPDATE` | 청크의 빛 정보만 다시 보냅니다. |
| `SET_CHUNK_CACHE_CENTER` | 클라이언트가 청크를 기억할 중심 위치를 알립니다. 플레이어가 청크 경계를 넘을 때 갑니다. |
| `SET_CHUNK_CACHE_RADIUS` | 클라이언트가 받을 시야 거리(청크)를 알립니다. |
| `SET_SIMULATION_DISTANCE` | 서버가 월드를 움직이는 시뮬레이션 거리(청크)를 알립니다. |
| `SET_TIME` ◆ | 월드의 시각과 낮밤 흐름을 맞춥니다. |
| `SET_DEFAULT_SPAWN_POSITION` | 월드 스폰 지점을 알립니다. 나침반이 이곳을 가리킵니다. |
| `LEVEL_EVENT` | 문 열기, 음반 재생, 엔더 아이 깨짐 같은 월드 전체 효과(소리·입자)를 일으킵니다. |
| `LEVEL_PARTICLES` | 정해진 위치에 입자를 흩뿌립니다. |
| `EXPLODE` | 폭발 효과와 부서진 블록, 플레이어가 받는 밀림을 알립니다. |
| `GAME_EVENT` | 비 시작·종료, 게임 모드 변경, 크레딧 보기처럼 여러 가지 게임 상태 변화를 알립니다. 번호로 종류를 구분합니다. |
| `CHANGE_DIFFICULTY` | 난이도와 잠금 여부를 알립니다. |
| `INITIALIZE_BORDER` | 월드 경계의 중심, 크기, 경고 거리를 처음 한꺼번에 보냅니다. |
| `SET_BORDER_CENTER` | 월드 경계의 중심을 바꿉니다. |
| `SET_BORDER_SIZE` | 월드 경계의 크기를 바로 바꿉니다. |
| `SET_BORDER_LERP_SIZE` | 월드 경계의 크기를 정해진 시간 동안 서서히 바꿉니다. |
| `SET_BORDER_WARNING_DELAY` | 경계가 닫힐 때 화면이 붉어지기 시작하는 시간을 정합니다. |
| `SET_BORDER_WARNING_DISTANCE` | 경계에 가까워졌을 때 붉어지는 거리를 정합니다. |
| `TICKING_STATE` | 서버 틱 속도와 정지 여부를 알립니다(`/tick` 명령). |
| `TICKING_STEP` | 틱이 멈춘 동안 몇 틱을 건너 진행하는지 알립니다. |
| `MAP_ITEM_DATA` | 지도 아이템에 그려지는 그림과 표시 점을 보냅니다. |

### 엔티티

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `ADD_ENTITY` ◆ | 엔티티 하나가 시야에 나타나게 합니다. 종류, 위치, 방향, 속도가 들어 있습니다. |
| `ADD_EXPERIENCE_ORB` | 경험치 구슬이 나타나게 합니다. |
| `REMOVE_ENTITIES` ◆ | 엔티티를 목록으로 받아 화면에서 지웁니다. |
| `SET_ENTITY_DATA` ◆ | 불붙음, 웅크림, 이름표, 체력 같은 엔티티의 모습·상태 값을 보냅니다. |
| `SET_ENTITY_MOTION` ◆ | 엔티티의 속도를 정합니다. 넉백이나 발사체의 움직임에 쓰입니다. |
| `MOVE_ENTITY_POS` | 엔티티가 조금 움직였음을 알립니다(위치만 바뀜). |
| `MOVE_ENTITY_POS_ROT` | 엔티티가 조금 움직이며 방향도 바뀌었음을 알립니다. |
| `MOVE_ENTITY_ROT` | 엔티티의 방향만 바뀌었음을 알립니다. |
| `TELEPORT_ENTITY` ◆ | 엔티티를 새 위치로 곧바로 옮깁니다. 한 번에 멀리 움직였을 때 씁니다. |
| `ROTATE_HEAD` ◆ | 엔티티의 머리 방향을 바꿉니다. 몸 방향과 따로 움직입니다. |
| `ENTITY_EVENT` | 피해 입음, 사망, 길들임 성공처럼 엔티티에 일어난 짧은 사건을 알립니다. |
| `ANIMATE` ◆ | 팔 휘두르기, 깨어남처럼 엔티티의 동작을 재생합니다. |
| `HURT_ANIMATION` | 엔티티가 맞아 기울어지는 동작을 재생합니다. |
| `DAMAGE_EVENT` | 엔티티가 피해를 받은 원인과 방향을 알립니다. 피해 방향 표시와 효과음에 쓰입니다. |
| `SET_EQUIPMENT` | 엔티티가 들고 입은 장비를 보냅니다. |
| `SET_PASSENGERS` | 탈것에 어떤 엔티티가 타고 있는지 정합니다. |
| `SET_ENTITY_LINK` | 끈으로 엔티티를 잇거나 끊습니다(끈에 묶인 동물). |
| `TAKE_ITEM_ENTITY` | 바닥의 아이템이나 구슬이 플레이어에게 빨려 들어가는 모습을 보여 줍니다. |
| `UPDATE_ATTRIBUTES` | 최대 체력, 이동 속도, 공격력 같은 능력치 값을 보냅니다. |
| `UPDATE_MOB_EFFECT` | 엔티티에 포션 효과를 걸거나 갱신합니다. |
| `REMOVE_MOB_EFFECT` | 엔티티의 포션 효과를 제거합니다. |
| `MOVE_VEHICLE` | 탈것의 위치를 서버가 바로잡아 줍니다. |
| `PROJECTILE_POWER` | 가속하는 발사체(화염구 등)의 힘 값을 알립니다. |
| `PLAYER_INFO_UPDATE` ◆ | 탭 목록에 플레이어를 더하거나, 이름·스킨·게임 모드·핑·표시 이름을 갱신합니다. 가짜 플레이어(NPC)를 만들 때 먼저 보냅니다. |
| `PLAYER_INFO_REMOVE` ◆ | 탭 목록에서 플레이어를 뺍니다. |

### 내 플레이어

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `PLAYER_POSITION` | 플레이어를 서버가 정한 위치로 옮깁니다. 텔레포트나 서버가 잘못된 이동을 되돌릴 때 갑니다. 클라이언트는 `accept_teleportation` 으로 답합니다. |
| `PLAYER_LOOK_AT` | 플레이어의 시선이 어떤 위치나 엔티티를 바라보게 합니다. |
| `PLAYER_ABILITIES` | 날기 가능 여부, 무적, 날기 속도 같은 플레이어 능력을 알립니다. |
| `SET_HEALTH` | 체력, 허기, 포화도를 알립니다. |
| `SET_EXPERIENCE` | 경험치 막대와 레벨을 알립니다. |
| `SET_CARRIED_ITEM` | 핫바에서 선택된 칸을 바꿉니다. |
| `RESPAWN` | 플레이어를 다른 월드로 보내거나 죽은 뒤 되살립니다. 월드 상태를 새로 받는 것과 같습니다. |
| `SET_CAMERA` | 플레이어의 시점을 다른 엔티티로 옮깁니다. 관전 모드의 시점 바꾸기가 이것입니다. |
| `PLAYER_COMBAT_ENTER` | 전투가 시작되었음을 알립니다. |
| `PLAYER_COMBAT_END` | 전투가 끝났음을 알립니다. |
| `PLAYER_COMBAT_KILL` | 플레이어가 죽었음을 알리며 사망 메시지를 보냅니다. |
| `AWARD_STATS` | 통계 수치를 보냅니다. |
| `UPDATE_ADVANCEMENTS` | 발전 과제의 목록과 진행 상황을 보냅니다. |
| `SELECT_ADVANCEMENTS_TAB` | 발전 과제 화면에서 열 탭을 정합니다. |
| `RECIPE` | 레시피 책에서 풀린 레시피를 알립니다. |
| `UPDATE_RECIPES` | 서버의 조리법 목록 전체를 보냅니다. |
| `PLACE_GHOST_RECIPE` | 제작대에 레시피 재료를 흐리게 미리 보여 줍니다. |
| `COOLDOWN` | 아이템의 재사용 대기(진주, 방패 등)를 보여 줍니다. |
| `UPDATE_TAGS` | 블록·아이템·엔티티 종류의 태그 묶음을 보냅니다. |
| `TAG_QUERY` | `/data get` 같은 조회의 결과를 돌려줍니다. |

### 인벤토리와 화면

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `OPEN_SCREEN` | 상자, 작업대, 모루 같은 컨테이너 화면을 엽니다. |
| `HORSE_SCREEN_OPEN` | 말의 인벤토리 화면을 엽니다. |
| `OPEN_BOOK` | 손에 든 책을 펼쳐 읽게 합니다. |
| `OPEN_SIGN_EDITOR` | 표지판 글 수정 화면을 엽니다. |
| `CONTAINER_CLOSE` | 열려 있는 컨테이너 화면을 닫습니다. |
| `CONTAINER_SET_CONTENT` | 컨테이너의 모든 칸 내용을 한꺼번에 보냅니다. |
| `CONTAINER_SET_SLOT` | 칸 하나의 아이템을 바꿉니다. |
| `CONTAINER_SET_DATA` | 화로의 진행 막대, 마법 부여대의 비용처럼 칸이 아닌 수치를 보냅니다. |
| `MERCHANT_OFFERS` | 주민 거래 목록을 보냅니다. |

### 점수판과 보스바

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `BOSS_EVENT` | 보스바를 만들고, 제목·진행도·색을 바꾸거나 지웁니다. |
| `SET_OBJECTIVE` | 점수판 목표를 만들거나 바꾸거나 지웁니다. |
| `SET_DISPLAY_OBJECTIVE` | 목표를 사이드바·탭 목록·이름 아래 중 어디에 보일지 정합니다. |
| `SET_SCORE` | 목표에 대한 항목의 점수를 정합니다. |
| `RESET_SCORE` | 항목의 점수를 지웁니다. |
| `SET_PLAYER_TEAM` | 팀을 만들고, 이름·색·접두어를 바꾸고, 구성원을 넣거나 뺍니다. |

## 클라이언트 → 서버 (55종)

### 접속과 연결

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `KEEP_ALIVE` | 서버가 보낸 `keep_alive` 에 같은 번호로 답합니다. |
| `PONG` | 서버가 보낸 `ping` 에 같은 번호로 답합니다. |
| `PING_REQUEST` | 서버 목록 화면에서 핑을 재려고 보냅니다. |
| `CLIENT_INFORMATION` ◆ | 접속할 때와 설정을 바꿀 때 보냅니다. 언어, 시야 거리, 채팅 표시, 스킨 부위, 주 손이 들어 있습니다. |
| `CLIENT_COMMAND` ◆ | 리스폰 누르기나 통계 열기처럼 클라이언트가 서버에 요청하는 일을 알립니다. |
| `CUSTOM_PAYLOAD` ◆ | 플러그인이 정한 채널로 클라이언트(모드)가 보내는 데이터입니다. |
| `CONFIGURATION_ACKNOWLEDGED` | 구성 단계로 들어간다는 서버의 알림을 받았다고 답합니다. |
| `COOKIE_RESPONSE` | 서버가 읽어 오라고 한 쿠키 값을 돌려줍니다. |
| `RESOURCE_PACK` | 리소스 팩을 받는 중 어떤 단계인지(성공, 거절, 실패) 서버에 알립니다. |
| `DEBUG_SAMPLE_SUBSCRIPTION` | F3 틱 그래프용 표본을 받겠다고 요청합니다. |
| `CHUNK_BATCH_RECEIVED` | 청크 묶음을 받았고 초당 몇 개를 처리할 수 있는지 알립니다. 서버가 보내는 속도를 여기에 맞춥니다. |

### 채팅과 명령

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `CHAT` ◆ | 플레이어가 채팅창에 보낸 글입니다. 서명과 시간이 붙어 있습니다. |
| `CHAT_COMMAND` ◆ | 서명이 필요 없는 명령(`/gamemode` 등)을 보냅니다. |
| `CHAT_COMMAND_SIGNED` | 서명이 필요한 명령(`/msg` 등)을 보냅니다. |
| `CHAT_ACK` | 채팅을 어디까지 봤는지 서버에 알립니다. |
| `CHAT_SESSION_UPDATE` | 채팅 서명에 쓸 공개 키를 알립니다. |
| `COMMAND_SUGGESTION` | 채팅창에서 Tab 을 눌러 자동 완성 후보를 요청합니다. |

### 이동과 행동

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `MOVE_PLAYER` ◆ | 플레이어의 위치와 방향이 바뀌었음을 알립니다. 바닐라의 위치·방향·둘 다·지면 여부 네 가지 이동 패킷을 하나로 묶었습니다. |
| `ACCEPT_TELEPORTATION` | 서버가 보낸 `player_position` 을 받았다고 답합니다. |
| `MOVE_VEHICLE` | 타고 있는 탈것의 위치를 알립니다. |
| `PADDLE_BOAT` | 보트의 노를 젓는 방향을 알립니다. |
| `PLAYER_INPUT` | 앞·뒤·점프·웅크림 같은 입력 키 상태를 알립니다. |
| `PLAYER_COMMAND` ◆ | 웅크리기, 달리기, 침대에서 일어나기, 말 점프 같은 상태 변화를 알립니다. |
| `PLAYER_ACTION` ◆ | 블록 캐기 시작·중단·완료, 아이템 버리기, 손 바꾸기 같은 동작을 알립니다. |
| `PLAYER_ABILITIES` | 날기 상태가 바뀌었음을 알립니다. |
| `SWING` ◆ | 팔을 휘둘렀음을 알립니다. |
| `INTERACT` ◆ | 엔티티를 때리거나 우클릭했음을 알립니다. |
| `USE_ITEM_ON` ◆ | 블록에 아이템을 쓰거나 블록을 우클릭했음을 알립니다. 블록 설치도 이 패킷입니다. |
| `USE_ITEM` ◆ | 블록을 향하지 않고 손의 아이템을 사용했음을 알립니다(먹기, 활 쏘기, 진주 던지기). |
| `TELEPORT_TO_ENTITY` | 관전 모드에서 다른 엔티티에게 순간이동합니다. |
| `PICK_ITEM` | 시선 끝의 블록을 가운데 클릭으로 핫바에 가져옵니다. |
| `SET_CARRIED_ITEM` ◆ | 핫바에서 선택한 칸이 바뀌었음을 알립니다. |
| `SET_CREATIVE_MODE_SLOT` | 창작 모드에서 칸에 아이템을 직접 넣습니다. |

### 인벤토리와 화면

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `CONTAINER_CLICK` | 컨테이너 칸을 클릭, 드래그, 시프트 클릭했음을 알립니다. |
| `CONTAINER_CLOSE` | 컨테이너 화면을 닫았음을 알립니다. |
| `CONTAINER_BUTTON_CLICK` | 마법 부여대나 베틀의 버튼을 눌렀음을 알립니다. |
| `CONTAINER_SLOT_STATE_CHANGED` | 제작기의 칸 잠금을 바꿨음을 알립니다. |
| `SELECT_TRADE` | 주민 거래 목록에서 거래를 골랐음을 알립니다. |
| `RENAME_ITEM` | 모루에서 아이템 이름을 입력했음을 알립니다. |
| `SET_BEACON` | 신호기에서 고른 효과를 알립니다. |
| `EDIT_BOOK` | 책과 깃펜을 수정하거나 서명했음을 알립니다. |
| `SIGN_UPDATE` ◆ | 표지판의 글을 수정했음을 알립니다. |
| `PLACE_RECIPE` | 레시피 책에서 레시피를 골라 재료를 자동으로 채웁니다. |
| `RECIPE_BOOK_CHANGE_SETTINGS` | 레시피 책의 필터 설정을 바꿨음을 알립니다. |
| `RECIPE_BOOK_SEEN_RECIPE` | 레시피 책에서 새로 풀린 표시를 본 레시피를 알립니다. |
| `SEEN_ADVANCEMENTS` | 발전 과제 화면을 열거나 닫았음을 알립니다. |

### 관리자·창작 도구

| 패킷 | 언제 오가고 무엇을 하나 |
|---|---|
| `SET_COMMAND_BLOCK` | 명령 블록의 명령과 모드를 저장합니다. |
| `SET_COMMAND_MINECART` | 명령 블록 수레의 명령을 저장합니다. |
| `SET_STRUCTURE_BLOCK` | 구조 블록의 설정을 저장합니다. |
| `SET_JIGSAW_BLOCK` | 직소 블록의 설정을 저장합니다. |
| `JIGSAW_GENERATE` | 직소 블록에서 구조물을 만들라고 요청합니다. |
| `CHANGE_DIFFICULTY` | 난이도를 바꾸라고 요청합니다(권한 필요). |
| `LOCK_DIFFICULTY` | 난이도를 잠급니다(권한 필요). |
| `BLOCK_ENTITY_TAG_QUERY` | 블록의 데이터를 읽어 달라고 요청합니다(`/data get block` 이나 F3+I). |
| `ENTITY_TAG_QUERY` | 엔티티의 데이터를 읽어 달라고 요청합니다. |

## 함께 보기

- [패킷과 연결](api:packets) — 패킷을 보내고, 가로채고, 값을 바꾸는 방법
- [패킷 레퍼런스](ref:packet) — `PacketService`·`PacketTypes`·타입 래퍼의 전체 목록
