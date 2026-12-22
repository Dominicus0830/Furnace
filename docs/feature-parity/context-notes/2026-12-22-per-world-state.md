# 월드별 게임 규칙·시간·날씨·시작점 (2026-12-22)

## Paper 1.21.1(빌드 133) 에서 확인한 것
- 오버월드·네더·엔드·추가 월드가 저마다 `PrimaryLevelData` 를 갖는다(규칙·시간·날씨·시작점 모두 따로). `createWorld` 의 새 월드는 기본 규칙·시간 0·EASY.
- `/gamerule`·`/time`·`/weather`·`/setworldspawn` 은 부른 곳의 월드만(`time-command-affects-all-worlds` 기본 false).
- 시간·날씨 패킷과 규칙 변경 알림(reducedDebugInfo·doLimitedCrafting·doImmediateRespawn)은 그 월드 사람에게. `setDefaultSpawnPos` 패킷만 모두에게.
- 서버 단위로 읽는 규칙(sendCommandFeedback 의 관리자 알림·logAdminCommands·명령 개수 한도)은 오버월드 값, keepInventory·announceAdvancements·showDeathMessages 는 플레이어가 있는 월드 값.

## Furnace 구조
- `GameRules`: 기본 네더·엔드는 오버월드 규칙을 **따라가는** 묶음(`derive`). 명령(`set`)은 읽히는 값을 바꾸고, 플러그인(`setOnly`)은 그 월드에만 못 박는다. 못 박은 값이 원본과 같아지면 다시 따라간다.
  원본 쪽을 플러그인이 `setOnly` 로 바꿀 때 따라가던 월드는 옛 값으로 못 박힌다(Paper 처럼 "그 월드만").
- `WorldClock` 은 월드마다 하나까지. `ServerCore#clockOf(차원)`·`rulesOf(차원)` 이 유일한 입구 — 새 코드가 `core.clock()` 을 바로 읽으면 추가 월드에서 틀린다.
- 저장: 추가 월드는 자기 level.dat(`furnace:own_state` 표식), 기본 차원의 갈라진 조각은 주 level.dat `furnace:dimension_state`.
- 옮기기: 표식이 없는 옛 추가 월드는 그동안 실제로 듣던 주 월드 규칙·날씨를 받는다(파일에 기본값 아닌 규칙이 있으면 파일 값). 시간은 파일 값.

## 실물 확인 (Multiverse-Core 5.8.3, Paper 133 과 나란히)
`tools/plugin-compare` 로 만들기 → 규칙 두 개 → 이동 → 시간·날씨·규칙 명령 → 내리기 → 다시 올리기를 견줬다. 채팅 답이 하나만 다르다:
네더에서 친 `gamerule doFireTick false` 가 Furnace 에서는 오버월드에도 듣는다(위 "따라간다" — 바닐라와 같음). 추가 월드 level.dat 의 규칙·시간·날씨는 같다.

## Paper 와 다른 것·남은 일
- `/schedule` 은 주 월드 게임 시각으로 예약 시각을 잡는다. Paper 는 부른 월드의 게임 시각을 더해, 추가 월드에서 부르면 두 시계의 차이만큼 어긋난다(의미가 없어 따르지 않음).
- `keepSpawnLoaded(FALSE)` 는 `WorldInitEvent` 뒤에 적용된다(Paper 는 앞). 값은 같다.
- 추가 월드의 스폰 청크 티켓과 순찰·팬텀·상인·포위·고양이 스포너는 전부터 주 오버월드에만 있다. Paper 는 NORMAL 추가 월드에도 있다 — 후속 후보.

## 월드 보더
- Paper: 월드마다 `WorldBorder` 하나(자기 level.dat), `/worldborder` 는 부른 월드, 패킷은 그 월드 사람에게만. CraftBukkit 은 네더 보더의 중심을 8 로 나누지 않고,
  대신 패킷의 중심에 좌표 비를 곱한다(클라이언트 레벨이 스스로 나누므로).
- Furnace: 추가 월드는 `World#ownBorder`(`WorldBorder.standalone`), 기본 세 차원은 바닐라처럼 오버월드 보더를 따라간다. 명령과 접속·이동 때 보내는 보더는 `ServerCore#commandBorder(월드)`.
- 옮기기: `furnace:own_state` 가 2 보다 작은 파일은 보더가 주 월드를 따라가던 때의 것이라, 파일 보더가 기본값이면 주 월드 보더를 이어받는다(추가 네더는 중심 1/8).
- 같이 고친 것: 네더에서 블록 상호작용을 오버월드 보더로 판정하던 것(`mayInteract`)을 그 차원 보더로. 개인 보더(PlayerViews)를 네더에 보낼 때 이미 나눈 중심을 실어
  클라이언트가 한 번 더 나누던 것.
