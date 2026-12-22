# 접속·퇴장을 전역 스레드에 맡기기 (2026-12-22)

## Paper 순서 (1.21.1 `PlayerList.remove`, 바이트코드로 확인)
leave_game 통계 → 열린 창 닫기(DISCONNECT) → `PlayerQuitEvent` → 저장 → 월드에서 빼기 → 접속자 목록 → 보스바 → 탭 → 점수판 → (부른 쪽) 퇴장 메시지.

## 구조 (`ConnectionHandler`)
- 듣는 플러그인이 있을 때만 `onEnterPlay`·`leave` 를 통째로 전역 스레드에 맡긴다(`handToMain`). 이벤트 루프는 기다리지 않는다.
- 맡긴 동안 전역 스레드가 이 연결의 "연결 스레드"다(`onConnectionThread`). 이벤트 루프에 온 패킷·`onLoop` 작업·끊김은 `held` 에 모았다가 돌려받은 뒤 온 순서대로 한다.
  이 연결의 상태를 만지는 새 코드는 `eventLoop().execute` 가 아니라 `onLoop` 를 쓴다.
- `PlayerCreateEvent` 때 `Player.send` 는 LoginPlay 를 앞지르지 않게 모은다(`holdSends`/`releaseSends`).
- 퇴장은 저장까지 플레이어의 region 을 빌린다 — `runOnOwner` 쓰기(인벤토리 등)가 미뤄지지 않고 저장에 들어간다. 안 빌리면 끊긴 플레이어는 더 틱하지 않아 쓰기가 사라진다.
- 저장 자리(`PlayerData.reserveSave`)는 끊길 때 한 번 잡아 저장이 IO 에 들어간 뒤 푼다. 둘로 나눠 잡으면 `awaitIo` 가 첫 자리만 보고 돌아와 종료가 저장을 앞지른다.

## 함정
- 교착: region 이 창 클릭 처리기 안(메뉴 잠금 쥠)에서 전역의 결과(월드 만들기 등)를 기다릴 때 퇴장이 그 잠금을 기다리면 둘 다 선다. `leave` 가 `RegionBorrow.waitsOnGlobal` 이면
  아무것도 하지 않고 전역 스레드를 놓았다가 50ms 뒤 다시 한다(시험 `quitDoesNotDeadlockWithARegionWaitingOnTheGlobalThread` — 이 보호를 빼면 멈춘다).
- 조인 이벤트에서 바꾼 게임 모드의 탭 갱신은 이제 본인 탭 항목보다 먼저 나간다(Paper 도 그 자리에서 `broadcastAll`).

## 남은 차이
- 퇴장 이벤트 안의 다른 월드 텔레포트는 저장되지 않는다.
- `PlayerRespawnEvent`·`PluginMessageEvent`(Bukkit 리스너는 이미 전역)·플레이 중 `PlayerChannelEvent` 는 연결 스레드 그대로다.
- 접속 전(`region` 에 들어가기 전) 조인 처리기의 인벤토리 쓰기는 첫 플레이어 틱에 적용된다(호환 계층은 겹쳐 보여 준다).
