# 스컬크 촉매 — 듣는 객체와 퍼지는 덩어리 (2026-12-23)

대상: 분류표(`remaining-menu-block-2026-12-23.tsv`)의 K 묶음 5개. `SculkCatalystBlockEntity#getListener`·`loadAdditional`·`saveAdditional`·`serverTick`,
`SculkCatalystBlock#getTicker`. 코드는 PR 1539 가지(`8c1f02eca`)를, Paper 는 1.21.1 빌드 133 의 바이트코드를 읽었다.

그 가지로 껍데기 jar 를 만들어 막힌 까닭을 확인했다. **다섯 개를 막는 것은 필드 `SculkCatalystBlockEntity.catalystListener` 하나다.** `SculkSpreader`,
`SculkSpreader$ChargeCursor`, `SculkCatalystBlockEntity$CatalystListener` 의 Paper 몸통은 이미 복사돼 있다. 그 밖의 동작은 읽기만 했고 실행해 보지 않았다.

## 1. 순서

| 순서 | 부품 | 풀리는 메서드 | 서버를 고치나 |
|---|---|---|---|
| ① | 듣는 객체와 덩어리 목록 잇기(2·3장) | 5개 모두 | 예(값 읽고 쓰는 칸만) |
| ② | `serverTick` 을 서버 틱으로(4장) | ①과 한 PR | 아니오 |
| ③ | Bukkit `SculkCatalyst#bloom`(5장) | 0(빠진 API) | 아니오 |
| ④ | 서버와 Paper 의 차이 둘(6장) | 0(동작 고침) | 예 |

①~③은 한 PR, ④는 이벤트가 끼므로 따로 낸다. 이을 수 없는 것은 없다.

**①만 넣고 덩어리를 서버에 묶지 않으면 안 된다.** 필드에 빈 Paper 객체를 넣기만 해도 던짐은 0이 된다. 그러나 `getCursors()` 는 늘 비어 있고, 플러그인이 넣은 덩어리는
퍼지지 않고, `saveAdditional` 은 덩어리를 잃은 값을 준다. 숫자만 좋아지고 동작은 틀린다.

## 2. ① 듣는 객체

- `catalystListener` → `NmsBlockEntityParts.catalystListener` (`port`). 블록 엔티티마다 Paper `CatalystListener` 하나를 `paper("SculkCatalystBlockEntity$CatalystListener", …)` 로 만들어 둔다.
  인자는 블록 상태와 그 자리의 `BlockPositionSource` 다. 부를 때마다 같은 객체여야 한다.
- 그 안의 `sculkSpreader` 를 `NmsBoundCalls.bind` 로 블록 엔티티에 묶는다. 명세에는 `ref net.minecraft.world.level.block.SculkSpreader` 를 두고 두 필드만 돌린다.

| 필드 | 읽기 | 쓰기 |
|---|---|---|
| `cursors` | 3장의 목록 보기 | 서버 목록을 그 내용으로 바꾼다 |
| `level` | 블록 엔티티의 월드 | 같은 월드면 아무 일도 안 함, 다르면 까닭을 적어 거절 |

- 묶이지 않은 `SculkSpreader`(플러그인이 `createLevelSpreader()` 로 만든 것)는 자기 필드를 쓴다. 지금 동작 그대로다.
- 서버의 듣기 등록은 바꾸지 않는다. 이 객체는 플러그인이 읽고 부르는 용도이고, 게임 사건은 서버의 듣는 객체가 계속 받는다. 둘 다 등록하면 덩어리가 두 번 생긴다.
- 플러그인이 `getListener().handleGameEvent(…)` 를 직접 부르면 복사된 Paper 몸통이 돌고, 넣은 덩어리는 묶인 목록을 거쳐 서버로 간다.

## 3. ① 덩어리 목록

벌집의 벌 목록(`NmsBeehive`)과 같은 틀이다. 목록은 살아 있는 보기이고, 원소는 서버 덩어리 하나에 묶인 Paper `ChargeCursor` 다.

- **같은 서버 덩어리는 같은 객체.** Paper 는 덩어리를 옮기면서 같은 객체를 고친다. 플러그인이 들고 있던 덩어리의 `getPos()`·`getCharge()` 가 틱마다 바뀌어야 한다.
  서버 `SculkSpreader` 도 객체를 그대로 옮기므로 서버 객체를 열쇠로 한 약한 표면 된다. 값도 약하게 든다(`NmsBeehive.BEES` 와 같은 까닭).
- `ref ChargeCursor` 의 다섯 필드 `pos`·`charge`·`updateDelay`·`decayDelay`·`facings` 를 모두 `=> bound port write` 로 돌린다. `facings` 는 서버가 방향 번호로 들고 있으니 방향 집합으로
  바꾸고, 없으면 `null` 이다(빈 집합과 뜻이 다르다).
- **넣기**: 묶이지 않은 덩어리를 넣으면 다섯 값으로 서버 덩어리를 만들고 그 객체를 묶는다. `SculkBloomEvent` 는 Paper 몸통 `addCursor` 가 이미 부른다. 서버의 `addCursors(level, …)` 를 거치면
  이벤트가 두 번 나가므로, 서버에는 이벤트 없이 목록만 바꾸는 길을 쓴다.
- **대입**: `updateCursors` 의 Paper 몸통은 새 목록을 만들어 필드에 넣는다. 묶인 원소는 같은 서버 덩어리로, 나머지는 새로 만든다. 차례를 지킨다.
- **개수 제한**: 32개 검사는 Paper 몸통에 있다. 플러그인이 목록에 직접 넣으면 Paper 도 검사하지 않으므로 보기에도 검사를 넣지 않는다.

서버 쪽은 `BlockEntityValueOps`·`NamedBlockEntityFields` 에 세 칸을 더한다. 모두 그 블록의 주인 스레드에서 돈다.

| 열쇠 | 하는 일 |
|---|---|
| `SculkSpreader#cursors` 읽기 | 서버 덩어리 객체의 목록(복사본) |
| `SculkSpreader#cursors` 쓰기 | 서버 객체 또는 {위치, 전하, 두 지연, 방향} 이 섞인 목록으로 교체 |
| `ChargeCursor#read`, `ChargeCursor#<필드>` | 덩어리 하나의 값 읽기·쓰기 |

서버 `ChargeCursor` 의 필드는 `private` 이다. 벌집의 `beeValues`·`setBeeValue` 처럼 서버 클래스에 정적 메서드 둘을 두고 필드는 열지 않는다.

### 월드 밖 블록 엔티티
`new SculkCatalystBlockEntity(pos, state)` 는 월드에 없으므로 서버 덩어리도 없다. 모닥불(`NmsCampfires.Own`)처럼 `furnaceOwn` 에 `NmsDetachedPart` 를 하나 둔다.
- 이때 목록은 평범한 `ArrayList` 이고 원소는 자기 필드를 쓴다. `load` 는 저장 꼴의 `cursors` 를 읽고 `save` 는 쓴다. 몸통은 Paper `SculkSpreader#load`·`save` 를 부르면 된다.
- 묶음은 부를 때마다 "지금 월드에 있나"를 보고 두 길 중 하나를 고른다. 그래야 `setBlockEntity` 로 월드에 꽂은 뒤에도 플러그인이 든 같은 `getListener()` 객체가 서버를 가리킨다.
- 꽂기 전에 얻은 `ChargeCursor` 객체는 꽂은 뒤 서버와 이어지지 않는다. Paper 에서는 이어진다. 꽂을 때 차례대로 묶으면 되지만
  `furnaceAttach` 를 고쳐야 한다. 이번에는 하지 않고 차이로 적는다. 쓰는 플러그인이 있는지는 찾아보지 않았다.

### `loadAdditional`·`saveAdditional`
Paper 몸통이 그대로 산다. 껍데기에서 부모 `saveAdditional` 은 빈 몸통이고 `loadAdditional` 은 영속 데이터만 읽으므로 덩어리를 덮어쓰지 않는다.
`saveCustomOnly` 는 안에서 `saveAdditional` 을 부르므로 지금 촉매에서 같이 던진다. 필드가 생기면 함께 풀린다. 시험에 넣을 것.

## 4. ② `serverTick` 과 `getTicker`

- **월드에 있는 촉매**: `serverTick(level, pos, state, be)` 를 서버 블록 엔티티의 `tick` 으로 보낸다(주인 스레드). 서버 난수를 그대로 쓰고, 퍼짐 규칙과 이벤트도 게임이 돌 때와 같다.
  Paper 몸통을 보기 위에서 돌려도 결과는 비슷하지만 덩어리마다 서버를 여러 번 오간다.
- **월드 밖 촉매**: Paper 몸통을 돈다. 원천 위치(`CraftEventFactory.sourceBlockOverride`)를 켜고 끄는 것까지 몸통에 있다.
- **`getTicker`**: 필드가 생기면 따로 할 일이 없다. 클라이언트 월드이거나 종류가 다르면 `null`, 아니면 `serverTick` 을 부르는 람다다.
- 플러그인이 게임 틱과 따로 부르면 그 틱에 두 번 퍼진다. Paper 도 같다.

## 5. ③ `SculkCatalyst#bloom`

Bukkit `org.bukkit.block.SculkCatalyst` 의 `bloom(Block, int)` 과 `bloom(Position, int)`(Paper 것)이 호환 계층에 없다. 인터페이스가 비어 있고 `CraftSculkCatalyst` 에도 없다. 부르면 `NoSuchMethodError` 가 난다.
Paper 의 동작은 이렇다.
1. 놓이지 않은 상태이면 `requirePlaced()` 의 예외. `Block` 판은 그 전에 블록이 `null` 이거나 전하가 0 이하이면 `IllegalArgumentException`(문구 `block cannot be null`, `charge must be positive`).
   `Position` 판은 `null` 이면 `NullPointerException` 이고 **전하는 검사하지 않는다**(0 이하면 피기만 하고 덩어리는 안 생긴다).
2. 촉매를 피운다(블록 상태·8틱 예약·입자·소리).
3. 받은 자리에 전하를 넣는다. 덩어리마다 `SculkBloomEvent` 가 나간다.

2·3은 서버의 `SculkCatalystBlockEntity.bloom` 과 `SculkSpreader#addCursors(level, pos, charge)` 를 그대로 부르면 된다.
받은 자리가 다른 지역에 있어도 전하는 촉매의 목록에 들어가므로 촉매의 주인 스레드에서 돈다. 이벤트가 새로 불리는 길은 아니므로 취소 규약 표는 그대로다.

## 6. ④ 읽다가 찾은 차이

고치기 전에 시험으로 먼저 재현할 것.

**가. 스컬크가 퍼질 때 `BlockSpreadEvent` 가 안 나간다.** Paper 는 세 곳에서 부른다. 서버는 세 곳 모두 `setBlock` 을 바로 한다. `B.spread` 가 이미 같은 일을 하므로 바꿔 부르면 된다.

| 곳 | 원천 | 취소되면(Paper) |
|---|---|---|
| `SculkVeinBlock` 이 블록을 스컬크로 바꿀 때 | 덩어리 자리 | 남은 방향을 보지 않고 바로 `false` |
| `SculkBlock` 이 감지체·비명체를 키울 때 | 스컬크 자리 | 소리만 안 난다. 전하는 그대로 준다 |
| `MultifaceSpreader` 가 면을 놓을 때(발광 이끼 뼛가루도) | 번짐을 시작한 자리 | 그 면은 실패로 센다 |

- 촉매 틱 안에서는 원천이 **촉매 자리로 바뀐다.** Paper 는 정적 필드로 하지만 서버는 여러 지역이 함께 도니 정적 필드를 쓰면 안 된다. `SculkSpreader` 에 원천 위치를 들려 주거나 인자로 넘긴다.
  `MultifaceSpreader` 는 스컬크 퍼짐에서 불릴 때만 그 값을 받는다.
- `MultifaceSpreader.SpreadPos` 에는 원천 칸이 없다. Paper 는 `source` 를 더했다. 레코드에 칸을 하나 더한다.
- 면을 놓을 때 Paper 는 취소되지 않았으면 `setBlock` 결과와 상관없이 성공으로 센다. 지금 서버는 `setBlock` 결과를 돌려준다.
- 월드 생성에서는 이벤트가 없다. 월드 생성용 `BlockLevel` 의 `gameEvents()` 가 `NONE` 인지 확인할 것(기본값은 `NONE` 이다).

**나. 발전 과제 "스컬크 촉매 근처에서 몹 처치"의 주인.** Paper 는 죽은 생물을 **마지막으로 때린 생물**이 플레이어일 때만 준다. 서버는 `getKillCredit()` 을 써서 마지막으로 때린 플레이어를 먼저 본다
(`SculkCatalystBlockEntity` 101·121행). 플레이어가 때린 뒤 길들인 늑대나 다른 몹이 죽이면 서버만 과제를 준다. `getLastHurtByMob()` 으로 바꾼다.

## 7. 속도

- 촉매의 틱과 듣기는 바뀌지 않는다. 보기는 플러그인이 물을 때만 만든다.
- 6장 가의 이벤트는 불·잔디가 쓰는 `PluginGameEvents#blockSpread` 로 간다. 듣는 플러그인이 없으면 `boolean` 하나만 보고 바로 허락한다.
- 플러그인이 `getCursors()` 를 돌며 값을 읽으면 원소마다 서버를 부른다. 최대 32개이고 주인 스레드에서는 바로 읽으므로 따로 모으지 않는다.

## 8. 시험

| 무엇 | 어떻게 |
|---|---|
| 필드·같은 객체 | `BlockEntityStateShellTest` 의 부품 시험에 촉매 추가. `getListener()` 두 번이 같은 객체, 같은 덩어리가 틱 뒤에도 같은 객체이고 위치만 바뀜 |
| 서버로 가나 | 플러그인이 `addCursors(pos, 100)` → 서버 목록 1개, 서버 틱 → 플러그인 쪽 값 바뀜 |
| 이벤트 횟수 | 위에서 `SculkBloomEvent` 정확히 1번. 취소하면 목록이 빔. 전하 바꾸면 서버 값이 그 값 |
| 저장 | `saveCustomOnly` 의 `cursors` 가 서버 저장과 같음. 월드 밖 객체는 `loadWithComponents` → `saveCustomOnly` 왕복 |
| 월드에 꽂기 | 덩어리를 실은 월드 밖 객체를 `setBlockEntity` → 서버 목록에 그대로, 먼저 얻은 `getListener()` 도 서버를 가리킴 |
| 틱 | 같은 씨앗·같은 지형에서 `getTicker(…).tick(…)` 한 번이 서버 틱 한 번과 같은 블록을 남김 |
| Paper 와 같은가 | 비교 플러그인: 촉매 옆 몹 처치, `getCursors()` 값, `bloom` 두 가지(전하 50·0), `BlockSpreadEvent` 의 원천·횟수·취소 |
| 서명 | `:vanilla-extract:signatureGate`, 새 Bukkit 메서드는 API 기준선 |
