# 사용자 블록 종류 (2026-12-22, API 빈칸 점검 묶음 바)

플러그인이 새 블록 종류를 코드로 정의하는 길(`Furnace#customBlocks()`, 패키지 `org.domi.furnace.api.world.custom`). ItemsAdder·Oraxen·Nexo 가
"음표 블록 상태 훔치기"로 하는 일을 서버가 정식으로 한다. Bukkit·Paper 에는 없다.

## 1. 모양

- **바탕 상태**(`CustomBlockSpec#carrier`): 청크에 저장되는 바닐라 상태. 예: `minecraft:note_block[instrument=banjo,note=3,powered=false]`.
- **보이는 상태**(`CustomBlockSpec#appearance`, 기본은 바탕 상태): 클라이언트에 보내는 바닐라 상태. 겉모양은 자원 팩이 그 상태에 붙인다(6절).
- **칸 표시**: 그 칸이 사용자 블록이라는 표시(종류 키 + 칸 데이터)를 청크 컬럼이 따로 든다. 저장은 청크 영속 데이터
  `ChunkBukkitValues."furnace:custom_blocks"` = `[{pos: [x,y,z], id: "ns:name", data?: {...}, block_entity?: {Items: [...]}}]`. Paper 도 `ChunkBukkitValues` 를 그대로 남기므로
  Paper 로 옮겼다 돌아와도 표시가 산다. 바닐라 서버로 열면 바탕 상태 블록으로 멀쩡히 보이고 표시는 사라진다.
- 칸의 상태가 어떤 길로든 바뀌면(setBlock·NMS 원시 쓰기·섹션 들여오기) 컬럼이 그 칸의 표시를 지운다. 그래서 표시가 바탕 상태와 어긋나는 일이 없다.

## 2. 칸 단위로 갈아 끼우는 동작

서버 블록 동작은 상태 → `BlockBehavior` 표다. 칸에 따라 반응이 갈리는 자리는 `BlockBehaviors.at(level, pos, state)` 를 쓴다:
등록된 사용자 블록이면 그 칸에 묶인 동작(`CustomBlocksImpl.Bound`), 아니면 `of(state)`. 등록이 하나도 없으면 volatile 읽기 하나로 `of` 와 같다.

| 자리 | 사용자 블록 |
|---|---|
| 오른쪽 클릭(useItemOn·useWithoutItem) | `use` — PASS 면 손 아이템 사용으로, FAIL 이면 아이템 사용도 없음 |
| 왼쪽 클릭·캐기 진행 | `attack`, 진행은 `breakAs` 상태(+`hardness`)로 계산 |
| 맞는 도구(드롭 여부) | `breakAs` 상태 기준(`BlockBehavior#correctToolForDrops`) |
| 드롭(플레이어·폭발·destroyBlock·물/피스톤에 부서짐) | `drops` — 기본은 전리품 표 또는 명세 아이템 하나(폭발은 1/반경) |
| 이웃 갱신 | `neighborChanged`, 모양 갱신은 `canSurvive` 거짓이면 부서짐 |
| 예약 틱 | `tick`(`CustomBlock#scheduleTick`) |
| 무작위 틱 | `randomTick`(명세 `randomlyTicking`) — 바닐라 확률, 레벨 난수는 안 씀 |
| 디딤(엔티티·플레이어) | `stepOn` |
| 칸에서 빠짐 | `removed`(바탕 상태의 바닐라 onRemove 대신), 그다음 아이템 칸 쏟기·비교기 갱신 |
| 매 틱 | `blockTick`(명세 `ticking`) — 바닐라 블록 엔티티 틱 자리·조건(8절) |
| 비교기 | 아이템 칸이 있으면 찬 정도, 없으면 바탕 상태 그대로 |
| 블록 이벤트(음표·피스톤) | 없음 |
| 피스톤·엔더맨 | 옮기지 못함 |
| 충돌·모양·빛·유체·레드스톤 신호·전도·폭발 저항 | 바탕 상태 그대로 |

플레이어가 캐면 통계 `mined` 는 올리지 않는다(바탕 블록 통계라 거짓이 된다). 허기 0.005 는 바닐라대로.

## 3. 아이템으로 놓기

명세에 `item` 을 주면 `CustomBlockType#item()` 이 사용자 아이템 키(`furnace:custom_item` = 종류 키)를 단 스택을 준다. 이 아이템으로 블록 면을
오른쪽 클릭하면 바닐라 `BlockItem.place` 와 같은 차례로 놓는다: 놓을 자리 → `canSurvive`·엔티티 막힘 → BlockPlaceEvent → 쓰기(표시가 놓기 반응·이웃 갱신보다 먼저)
→ `placed` → 발전 과제 `placed_block` → 바탕 블록 설치 소리 → 게임 이벤트 → 하나 줄이기. 아이템 동작(`ItemBehaviors`)이 먼저 불린다.
기본 드롭(전리품 표가 없을 때)은 이 아이템 하나다.
이 아이템은 종류 키로 `/give` 할 수 있고, 이름·동작까지 꾸미려면 같은 이름의 사용자 아이템을 먼저 등록해 `item(type.stack())` 으로 준다(`docs/api/custom-items.md` 3절).

## 4. 등록이 빠질 때

플러그인이 꺼지거나 등록을 지우면 놓인 칸은 바탕 상태의 바닐라 블록으로 동작하고 표시는 남는다(다시 등록하면 되살아난다). 그 사이 바닐라 동작으로
칸 상태가 바뀌면(음표 블록을 눌러 음이 바뀌는 등) 표시는 지워지고, 아이템 칸에 담겨 있던 것은 쏟는다. `CustomBlocks#keyAtNow` 로 등록과 무관하게 표시를 읽을 수 있다.

## 5. 쓸 수 없는 바탕 상태

공기, 블록 엔티티를 가진 블록, 유체를 품은 상태(물·용암·잠긴 상태), 덮어 놓을 수 있는 블록(풀 등)은 등록 때 거절한다.

## 6. 클라이언트에 다른 상태로 보이기 (2부)

`appearance` 가 바탕 상태와 다르면 서버가 클라이언트로 나가는 길마다 그 칸을 보이는 상태로 바꿔 보낸다. 서버 안(동작·저장·플러그인이 읽는 상태)은 바탕 상태 그대로다.

| 나가는 길 | 자리 |
|---|---|
| 청크 본문 | `ChunkSnapshot.forClient`(본문 직렬화만 — 저장·서버 스냅샷은 `of`) |
| 틱 끝 블록 갱신(칸 하나·구역) | `ChunkLevel.broadcastChanges` |
| 되돌려 보내기(설치·부수기 거절 등) | `BlockLevel#clientBlockState` → `ClientResync.block` |
| 플러그인 가짜 블록 걷기 | `Region#clientBlock` |
| 부수기 입자·소리(level event 2001) | `ChunkLevel.levelEvent` |

**등록 때 검사.** 클라이언트는 보이는 상태로 움직임·빛을 스스로 예측하므로 다음이 바탕 상태와 같아야 한다. 어긋나면 `IllegalArgumentException`(까닭이 메시지에):
공기·블록 엔티티·유체 아님, 충돌 모양(칸·문맥에 따라 바뀌는 모양 — 비계·가루눈 등 — 은 거절), 움직임 막기(높이 지도), 빛 막기·빛 내기·면 모양,
미끄러짐·속도·점프 배율, 오르기(`minecraft:climbable`), 못 캐는 것(-1)·즉시 캐지는 것(0)이 한쪽만인 경우.

**캐기 속도 맞추기.** 클라이언트는 보이는 상태로 캐기 진행을 예측한다. 플레이어가 그런 칸을 캐기 시작하면 서버가 그 플레이어에게만
`player.block_break_speed` 를 (서버 진행 / 보이는 상태 진행)배로 보인다(진짜 기본값·수정자 + 곱하기 수정자 `furnace:custom_block_break_speed`).
두 진행은 같은 플레이어 파괴 속도(도구·효율·성급함·물속·공중)를 곱하므로 캐는 동안 배율이 유지된다. 끝나거나 그만두면 진짜 값으로 돌린다.
서버 속성은 바꾸지 않는다. 시작 패킷이 서버에 닿기 전 몇 틱은 클라이언트가 보이는 상태 속도로 캔다 — 빨리 끝내면 바닐라 지연 파괴가 서버 진행까지 기다린다.

**등록이 바뀔 때.** 보이는 상태가 바뀐 종류가 있으면 모양 세대(`CustomBlockHooks.epoch`)가 올라 그 전 청크 본문 캐시를 버리고,
불러온 청크의 그 종류 칸은 틱 끝 블록 갱신으로 다시 보낸다.

## 7. 그냥 놓인 바닐라 블록을 다른 상태로 보이기

자원 팩이 음표 블록 상태 하나를 사용자 블록 모양으로 쓰면, 진짜 음표 블록이 우연히 그 상태가 됐을 때도 사용자 블록처럼 보인다. 진짜 쪽을 다른 상태로 보여 겹치지 않게 한다:

```java
Furnace.server().customBlocks().showVanillaAs(plugin, Map.of(
    BlockData.parse("minecraft:note_block[instrument=banjo,note=3]"), BlockData.of("minecraft:note_block")));
```

- 서버 안은 진짜 상태 그대로라 소리·조율·레드스톤·저장·플러그인이 읽는 값은 바닐라와 같다. 바뀌는 것은 6절 표의 나가는 길과 떨어지는 블록 엔티티뿐이다.
- 등록된 사용자 블록 칸에는 적용하지 않는다(그 칸은 `appearance`). 등록이 빠진 표시만 남은 칸은 그냥 놓인 블록으로 본다.
- 조건은 `appearance` 와 같다(6절). 하나라도 틀리면 아무것도 바꾸지 않고 `IllegalArgumentException`. 다른 플러그인이 이미 정한 상태도 거절한다.
- 이어서 바꾸지 않는다(A→B, B→C 여도 A 는 B). 자기 자신으로 정하면 지우고, 플러그인이 꺼지면 저절로 지워진다.
- 정한 것이 없으면 volatile 읽기 하나가 는다. 있으면 청크 본문을 만들 때 팔레트에 그 상태가 있는 섹션만 펼친다. 바뀔 때는 불러온 청크의 해당 칸을 다시 보낸다.

## 8. 아이템 칸과 매 틱

```java
CustomBlockSpec.of(carrier)
    .inventory(CustomBlockInventory.of(MenuType.HOPPER, Text.text("분쇄기")))   // 5칸, 오른쪽 클릭으로 열림, 부서지면 쏟음
    .ticking(true);                                                              // blockTick 을 매 틱
```

- **길.** 서버 안에서는 진짜 블록 엔티티(`CustomContainerBlockEntity`·`CustomTickingBlockEntity`)라 창·깔때기·비교기·`World#inventoryAt` 이 바닐라 용기와 같은 코드를 탄다.
  바닐라로는 블록 엔티티가 없는 블록이므로 청크 패킷·`block_entities` 저장·NMS 블록 엔티티 조회에는 나오지 않고, 내용은 칸 표시와 함께 저장된다.
- **칸 규칙.** `canInsert`·`canExtract` 가 칸·아이템·면마다 답한다(면은 깔때기가 닿은 면, 플레이어 창이면 null). `CustomBlock#setItem` 에는 묻지 않는다.
  shift-클릭으로 같은 아이템에 합칠 때도 묻는다(바닐라 창은 합칠 때 칸 규칙을 보지 않아 결과 칸에 재료가 들어간다). 걸개가 예외를 내면 막는다.
- **바뀜.** `inventoryChanged` 는 창·깔때기·`setItem` 뒤에 불린다. 늘 도는 `ticking` 대신 여기서 `scheduleTick` 으로 깨우면 쉬는 기계가 틱을 쓰지 않는다.
- **열기.** `use` 가 PASS 일 때 연다(FAIL·SUCCESS 면 안 연다). 웅크리고 아이템을 들면 바닐라처럼 열지 않는다. `openOnUse(false)` 면 `CustomBlock#openInventory` 로만. 잠금·InventoryOpenEvent·거리 검사도 바닐라 길이다.
- **빠질 때.** `removed` 뒤에 쏟는다. 걸개에서 `setItem` 으로 비운 칸은 쏟지 않고, `dropOnRemove(false)` 면 내용물이 사라진다(드롭 아이템에 담는 블록용).
  WorldEdit 같은 원시 쓰기(섹션 들여오기)로 덮이면 바닐라 상자처럼 쏟지 않고 사라진다.
- **등록이 빠지면** 블록 엔티티를 내려 표시에 잠재운다. 다시 등록하면 살아나고, 새 판에서 칸 수를 줄여도 넘치는 아이템은 보관했다가 부서질 때 쏟는다.

## 9. 복사(/clone·구조물 블록)

- `/clone` 과 구조물 저장·불러오기(구조물 블록, `/place template`, API `Structures`, Bukkit `Structure#fill`·`place`)가 표시·데이터·아이템 칸을 함께 옮긴다. 복사본은 원본과 따로다.
- 복사된 칸에는 `placed` 대신 `CustomBlockBehavior#copied` 가 배치가 모두 끝난 뒤 불린다. 데이터에 짝 엔티티 UUID 처럼 하나뿐인 값을 뒀으면 여기서 새로 정한다.
- 구조물 `.nbt` 에는 청크와 같은 꼴로 `BukkitValues."furnace:custom_blocks"` = `[{pos, id, data?, block_entity?}]` 에 적는다(pos 는 템플릿 안 좌표). 칸 목록(`blocks`)은
  바탕 블록 그대로라 바닐라·Paper 에서 불러와도 바탕 블록으로 놓인다. 사용자 블록이 없으면 파일은 전과 같다. 플러그인이 읽는 템플릿 영속 데이터에는 섞이지 않는다.
- 청크 생성 중에 놓는 템플릿도 옮긴다: `Structures#placeTemplateInto`(월드 장식·생성 훅의 영역), Bukkit `Structure#place(LimitedRegion …)`. 이웃 청크의 장식이 옆에 블록을 놓아도
  바탕 상태가 바뀌지 않고, 다른 블록이 그 칸을 덮으면 표시도 빠진다. 등록 여부와 관계없이 표시를 남기며, `copied` 는 그 청크가 월드에 붙은 뒤 한 번 불린다
  (종류가 아직 없으면 등록될 때 — 그동안 저장 줄에 `generated: 1b` 가 붙는다).
- 회전·대칭해 불러와도 사용자 블록 칸은 돌리지 않는다(바탕 상태가 바뀌면 그 종류가 아니게 된다). 완전성·프로세서·변형기가 빼거나 바꾼 칸은 옮기지 않는다.
- 덮이는 칸의 사용자 블록은 바닐라 상자처럼 먼저 비워 쏟지 않는다. `/fill`·`/setblock` 도 같다(등록이 빠져 잠든 내용물 포함).
- 등록이 빠진 표시는 그 칸이 바닐라 규칙대로 놓인 뒤에도 바탕 상태 그대로일 때만 옮긴다(4절과 같은 규칙).

## 10. 아직 없는 것

- 자연 생성 구조물(마을·직소 등)에는 사용자 블록이 나올 수 없다 — 월드 생성기는 구조물 정의와 템플릿을 서버에 든 바닐라 자료에서만 읽고, 데이터 팩의 구조물·템플릿 풀은 아직 생성에 쓰지 않는다.
  생성 중에 놓고 싶으면 9절의 월드 장식(`World#addChunkDecorator`)이나 Bukkit `BlockPopulator` 에서 템플릿을 놓는다.
- 구조물을 불러올 때 템플릿의 평범한 블록이 같은 상태의 사용자 블록 칸에 겹치면, 바뀌는 상태가 없어 그 사용자 블록이 남는다.
- 7절의 덮개는 엔티티 메타데이터 속 블록(블록 표시 엔티티·엔더맨이 든 블록·광산 수레 속 블록)에는 적용하지 않는다.
- 음표 입자의 색은 클라이언트가 보이는 상태의 음으로 그린다. 소리는 서버가 보낸 진짜 음이다.
- 플레이어가 바닐라 블록을 놓거나 조율하면 클라이언트 예측이 진짜 상태를 먼저 그려, 서버 답이 올 때까지 한 번 깜빡일 수 있다.
