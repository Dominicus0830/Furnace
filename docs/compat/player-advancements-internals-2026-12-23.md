# 접속자별 발전 과제의 안쪽 상태 설계 (2026-12-23)

대상: 분류표 묶음 A(9개). 앞 설계 `player-advancements-shim-2026-12-18.md` 는 바깥 메서드를 서버로 이었다. 이 문서는 남은 비공개 메서드와 생성자다.

`PlayerAdvancements` 의 `applyFrom` `asData` `load` `markForVisibilityUpdate` `startProgress` `updateTreeVisibility` 생성자,
`AdvancementCommands$Action` 의 `perform` `performCriterion`.

## 1. 핵심 결정: 두 가지 모드

진행의 주인은 서버(`world/advancements/<uuid>.json`)다. 그런데 Paper 의 생성자는 **새 진행 저장소**를 만드는 것이고, 가짜 플레이어 플러그인은 이것을 자기 플레이어에 붙인다.
그래서 객체를 둘로 나눈다.

| | 서버를 비추는 객체(지금 것) | 스스로 든 객체(생성자로 만든 것) |
|---|---|---|
| 진행 `progress` | 서버 진행의 보기 | 자기 `LinkedHashMap` |
| 파일 | 서버가 읽고 쓴다 | 생성자가 받은 경로를 직접 읽고 쓴다 |
| 달성·취소 | 서버로 보낸다 | Paper 몸통 순서대로 직접 |
| 보내기 `flushDirty` | 서버 | 플레이어의 연결로 직접. 연결이 없으면 아무 일도 없다 |

필드 `tree`·`progress`·`visible`·`progressChanged`·`rootsToUpdate`·`isFirstPacket`·`lastSelectedTab`·`playerSavePath`·`codec`·`playerList` 는 Paper 와 이름·형을 똑같이 둔다.
이름이 어긋나면 하위의 Paper 몸통이 풀리지 않는다.

갈림은 `private final boolean furnaceOwn` 하나로 한다. 바깥 메서드는 `if (!furnaceOwn)` 으로 지금 길을 먼저 탄다.

## 2. 서버를 비추는 객체에서 비공개 메서드가 하는 일

- `asData()`: 서버 진행 가운데 하나라도 이룬 것(`hasProgress`)만 골라 만든 `Data`. 서버 스냅샷 한 번으로 만든다. 줄마다 서버에 묻지 않는다.
- `applyFrom(manager, data)`: `data` 의 과제마다 모르는 이름이면 경고(Paper 문구)하고 건너뛴다. 아는 것은 `startProgress` + `progressChanged` + `markForVisibilityUpdate`.
  서버 쪽에는 **"진행 통째로 바꾸기"** 다리 하나를 더한다(`advancementsApply(player, Map<id, 기준별 시각>)`). 보상과 알림 없이 값만 바꾸고 바뀐 것으로 표시한다.
  `award` 를 되풀이하면 보상과 이벤트가 나므로 쓰지 않는다.
- `startProgress(holder, progress)`: 위와 같은 다리에 과제 하나로 보낸다.
- `load(manager)`: 이미 있는 서버 `advancementsReload` 로 보낸다.
- `markForVisibilityUpdate(holder)`: 그 과제의 뿌리를 "보임 다시 셀 것"에 넣는다. 서버에 같은 집합이 있으므로 `advancementsMarkVisibility(player, id)` 다리 하나.
- `updateTreeVisibility(root, 더함, 뺌)`: `AdvancementVisibilityEvaluator` 의 Paper 몸통을 그대로 쓴다. 인자로 주는 판정(`이뤘나`)만 서버 진행에서 읽는다.
  결과는 부른 쪽의 두 집합에 담길 뿐이라 서버를 바꾸지 않는다. 단 `visible` 집합은 바꾼다. 비추는 객체에서는 이 집합을 **서버의 보임 집합 사본**으로 시작하고, 바꾼 차이를 서버로 보내지 않는다.
  서버는 스스로 계산하며, 두 곳이 같은 식을 쓰므로 결과가 같다.

## 3. 스레드

서버 발전 과제는 그 플레이어의 지역 스레드가 가진다. 다리 셋은 지금 있는 다리(`advancementsFlush` 등)와 같은 규칙을 따른다: 그 스레드면 바로, 아니면 넘겨서 기다린다.
스스로 든 객체는 Paper 처럼 잠금이 없다. 만든 쪽이 한 스레드에서 써야 한다.

## 4. 생성자와 파일

- 생성자 순서는 Paper 와 같다. 마지막에 `load(manager)` 를 부른다. 파일이 없으면 빈 진행으로 시작한다.
- `codec` 은 `DataFixTypes.ADVANCEMENTS.wrapCodec(Data.CODEC, fixer, 1343)` 이다. `DataFixer` 인자가 null 이거나 호환 계층의 빈 것이면 `Data.CODEC` 을 그대로 쓴다(1.21.1 파일만 읽힌다).
  Furnace 는 옛 판 자료를 서버 쪽에서만 올린다. 여기서 옛 파일을 만나면 **Paper 의 읽기 실패 문구로 경고하고 빈 진행**으로 시작한다. 조용히 덮어쓰면 안 되므로 그런 객체의 `save()` 는
  파일을 쓰지 않는다.
- `save()` 는 `SpigotConfig.disableAdvancementSaving` 을 본다. 서버 설정에 같은 값이 있으면 비추고, 없으면 거짓.
- **실제 접속자의 파일 경로를 준 경우**: 서버와 파일을 같이 쓰게 된다. Paper 도 막지 않지만 Paper 에는 주인이 하나뿐이라 문제가 안 된다.
  접속해 있는 플레이어의 객체로 생성자를 부르면 스스로 든 객체를 만들지 말고 비추는 객체로 시작한다(같은 플레이어면 결과가 같다).

## 5. `AdvancementCommands$Action`

`perform`·`performCriterion` 은 Paper 에서도 추상이다. 몸통은 상수마다의 안쪽 클래스(`$1`·`$2`)에 있다. 지금 던지는 까닭은 껍데기가 추상 enum 메서드를 몸통 있는 것으로 만들었기 때문이다.
고칠 곳은 shim 이 아니라 **생성기**다: enum 의 상수마다 하위 클래스가 있으면 메서드를 추상으로 남긴다. 안쪽 클래스 둘의 몸통은 `award`·`revoke` 만 부르므로 저절로 풀린다.
생성기를 고치기 어려우면 두 상수의 하위 클래스를 `EntityFills` 식 손 이름으로 두지 말 것(껍데기 이름이 Paper 와 달라져 서명 관문에 걸린다).

## 6. 시험

1. 비추는 객체: 기준 하나를 이룬 플레이어의 `asData` → 다른 플레이어에 `applyFrom` → 진행이 같고 `PlayerAdvancementDoneEvent`·보상·채팅 알림이 없다.
2. 스스로 든 객체: 임시 폴더 경로로 만들고, 달성하고, 저장하고, 다시 만들어 읽으면 같다. 서버의 `world/advancements` 는 안 바뀐다.
3. 깨진 파일: 경고가 나고 `save()` 뒤에도 파일 바이트가 그대로다.
4. `updateTreeVisibility`: 숨은 과제가 있는 나무에서 서버가 보낸 보임 집합과 같다.
5. 비공개 메서드는 리플렉션으로 부른다. 서명표의 모양과 같은지도 그때 드러난다.
