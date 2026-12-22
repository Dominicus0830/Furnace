# 게임 중 이벤트를 틱 스레드에서 (2026-12-22)

접속·퇴장을 전역 스레드에 맡긴 구조(`2026-12-22-join-quit-main-thread.md`)를 게임 중 이벤트로 넓혔다.

## 어디서 도나
- 전역이 아니라 **그 플레이어가 선 region 의 틱 스레드**에 맡긴다(`handToRegion`). 창 클릭·상자 열기·인벤토리 줄(`InventoryLine`)이 이미 거기서 돌아 순서와 잠금이 맞는다.
- 플러그인 채널·메시지(`PlayerChannelEvent`·`PluginMessageEvent`)는 전역(`onMain`). 플레이어가 메시지 사이에 다른 region 으로 가면 두 틱 스레드 사이에서 순서가 바뀔 수 있고,
  Bukkit 리스너는 어차피 전역에서 불러야 해서 region 을 거치면 두 번 넘긴다(처음에 그렇게 했다가 `PluginMessagingTest` 가 바쁜 컴퓨터에서 깨졌다).
- 그 밖에 전역에 맡기는 것: `PlayerLinksSendEvent`(플레이어가 아직 월드 밖), 틱 스레드 밖에서 부른 `Commands.sendCommands`.
- 듣는 플러그인이 없으면 맡기지 않는다(`onPlayerRegion` 의 구독 검사).

## 구조 (`ConnectionHandler`)
- `onPlayerRegion(ctx, p, task, 이벤트…)`: 이벤트를 부를 수 있는 작업을 감싼다. 새 이벤트를 연결 코드에 넣을 때 이것을 쓴다.
- 창 여는 작업은 `queueMenuTask` 줄로 차례대로 한다. region 틱 스레드에서 바로 여는 `openBlockMenu` 는 그 줄을 먼저 비운다. 안 그러면 뒤에 부른 창이 먼저 열린다.
- 맡긴 동안 온 패킷(프레임)도 모은다. region 이 사라져 작업이 거절되면(`Regionizer.Rejectable`) 연결을 돌려받아야 한다. 안 돌려받으면 그 연결은 영영 멈춘다.
- 퇴장 이벤트 안의 다른 월드 이동: 평소에는 다음 작업으로 미루는데 퇴장한 플레이어에게는 다음이 없다. `quitWorldChange` 가 그 자리에서 월드·위치를 바꾸고 저장이 그 뒤에 온다.

## 함정
- 고치기 전 코드에서 `PlayEventThreadTest` 6개 가운데 5개가 실패한다(이벤트가 epoll 스레드에서 돌고, 처리기가 자면 다른 접속도 멈춘다).
- 막 들어와 아직 region 이 없는(`ownerRegion == null`) 플레이어의 `runOnOwner` 쓰기는 돌려 줄 스레드가 없다. 퇴장 이벤트 뒤 `runOwnerTasks` 를 직접 부른다(PR 1418).
- 네트워크 시험의 정리가 접속마다 5초쯤 걸린다. region 을 멈춘 뒤 접속을 끊으면 퇴장 저장이 예비 길로 가기 때문이고, 이 변경 전에도 같다. 멈춘 것으로 오해하기 쉽다.
- `NmsConnectionTeleportTest` 는 이 변경과 관계없이 바쁜 컴퓨터에서 가끔 깨졌다(기준 브랜치에서 120번 중 6번). 접속 뒤 정해진 틱만 돌면 region 에 안 붙었을 수 있고(`awaitPlayersTicking`),
  텔레포트는 이벤트 루프가 적용하므로 `flushReceived` 뒤에 틱해야 한다. 둘을 넣고 160번 통과.
- `NmsInventoryMenuTest` 도 같은 까닭으로 기준 브랜치에서 가끔 깨졌다(창 여닫기는 이벤트 루프를 지난다). 틱 앞뒤에 `tp.sync()` 를 넣었다.

## 대조
- `tools/plugin-compare` 로 CrazyCrates 4.0.6 을 견줬다: 다른 사람 접속·퇴장, 빠른 상자 여는 도중·미리보기 창·돌림판 도중 퇴장, 재접속. 서버 오류 0줄.
  남은 차이는 뽑힌 상품·유리판 색(난수), 이름 색 부호의 대소문자(`§#8fcfa0` / `§#8FCFA0`), `EntityDimensions.scalable` 빈 껍데기 경고 한 줄로 이 일과 무관하다.
  시나리오는 플러그인의 예제 상자 설정을 그대로 담게 되어 저장소에 넣지 않았다(예제에서 `CrateType` 만 `QuickCrate` 로 바꾼 것과 원본 두 개를 쓴다).
