# 1.20.1 늘 던지는 메서드 다시 가르기 (2026-12-27)

부르면 늘 `UnsupportedNmsCall` 이 나는 메서드 555개를 앞선 기록의 까닭을 믿지 않고 코드와 Paper 1.20.1 로 다시 갈랐다. 60개는 채웠고, 같은 날 다른 묶음(인형 플러그인)이
5개를 더 풀어 **490개가 남았다**(`tools/compat/throwing/run.sh`). 남은 것에 "할 수 있는데 품이 커서 남긴 것"은 없다.

## 남은 490개
### 하면 안 되는 것 416
| 수 | 묶음 | 채우면 생기는 일 |
|---|---|---|
| 235 | Paper 청크 엔진(청크 관리 객체, 불러오기 작업, 빛 줄, 엔티티 명단, 파일 스레드) | 같은 청크를 두 엔진이 맡아 저장이 겹치거나 없는 상태를 있다고 답한다 |
| 70 | 서버 켜기·끄기·틱·접속 단계, 월드·서버 생성자 | 서버가 하나 더 켜지거나 같은 틱이 두 번 돈다 |
| 41 | Paper 플러그인 읽기 내부, `/paper dumpplugins` | 플러그인이 두 번 올라간다. 명령은 Paper 공급자 표가 비어 "플러그인 없음"이라고 거짓으로 답한다(`BodyCopies#READS_EMPTY_STATE` 로 막음) |
| 34 | Paper 설정 파일 읽기·쓰기·`/paper reload` | Furnace 는 이 파일을 안 쓰므로 설정이 먹은 척만 한다 |
| 23 | 서버 창, 통계 보내기, 콘솔 가로채기, Paper 청크 엔진 덤프 | 빈 창·빈 덤프, 표준 출력 이중 가로채기 |
| 13 | `CraftScheduler`·`CraftAsyncScheduler` 의 박동과 대기열 | 예약 작업이 두 번 돈다 |

### 안 해도 되는 것 74
| 수 | 묶음 |
|---|---|
| 30 | 비공개·패키지 전용 멤버. 그 기능에 닿는 공개 메서드는 된다 |
| 25 | 몸통 없는 메서드와 이름 없는 클래스. 하위 클래스가 답하거나 Furnace 가 자기 객체를 준다 |
| 9 | 열거형 생성자. 자바가 막는다 |
| 9 | Paper 1.20.1 도 안 쓰는 티켓 추적기(`TickingTracker`, `DistanceManager$…Tracker`), 빛 엔진의 비공개 줄 넣기 |
| 1 | `BlockBehaviour(Properties)`. 플러그인은 `Block` 생성자를 쓰고 그쪽은 된다 |

## 채운 60개
- NMS 물건으로 Craft 객체를 만드는 생성자와 `getHandle`: 보스바, 밴 목록·항목, 데이터 팩, 점수판 관리자, 표지판 면, 구조물·팔레트, 발전 과제 표시·진행, 속성, 모루·주민 거래·큰 상자 보관함.
- `CraftContainer` 전부(창 종류마다 바닐라 창의 칸과 시프트 클릭), `openCustomInventory`.
- `SimpleHelpMap` 의 도움말 채우기(help.yml 포함), `/paper` 명령 등록·자동완성, `/paper dumplisteners`, 콘솔 자동완성, 스택 이름 되돌리기.
- `PaperDatapackManager`, `FoliaGlobalRegionScheduler`, `CraftRegistry` 의 등록부 설정, 플러그인 의존 그래프, 기간·대체 값 설정 변환, ANSI·NBT 글 변환.
- `CraftPlayer#setRealHealth`·`onEntityRemove`, 점수판 `removePlayer`, 나무 벌집의 벌.

## 함께 고친 틀린 답
- `getNotchInventoryType`: 1.21 규칙이 섞여 있었다. 1.20.1 처럼 창으로 못 여는 종류는 예외를 던진다.
- `CraftInventory(Container).getType`: 화로·발사기·호퍼 등이 모두 상자로 나왔다.
- `PaperAdvancementDisplay#handle`: 서버 과제에서 던지던 것을 NMS 과제 목록의 같은 과제로 답한다.
- `Bukkit.createInventory(null, SMITHING_NEW)` 가 거절되던 것.

## 알아 둘 것
- `LaunchEntryPointHandler.getStorage()` 는 던지지 않지만 Furnace 에서는 늘 빈 표다. 플러그인 관리 플러그인이 빈 표를 견디므로 그대로 뒀다.
- 서버의 전역 스케줄러는 `tick()` 만 막는다. 플러그인이 따로 만든 것은 만든 쪽이 돌린다.
- 도움말 표는 Paper 와 달리 켤 때 채우지 않는다(`/help` 는 명령 트리 도움말). 플러그인이 `initializeCommands` 를 부르면 채워진다.
- 전체 껍데기에만 있는 멤버는 얇은 shim 으로 컴파일되는 손 코드에서 `NmsShellCalls` 로 부른다. 시험은 `FilledMembersShellTest`.
