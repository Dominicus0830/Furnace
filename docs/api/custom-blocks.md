# 사용자 블록 종류 (2026-12-22, API 빈칸 점검 묶음 바)

플러그인이 새 블록 종류를 코드로 정의하는 길(`Furnace#customBlocks()`, 패키지 `org.domi.furnace.api.world.custom`). ItemsAdder·Oraxen·Nexo 가
"음표 블록 상태 훔치기"로 하는 일을 서버가 정식으로 한다. Bukkit·Paper 에는 없다.

## 1. 모양

- **바탕 상태**(`CustomBlockSpec#carrier`): 청크에 저장되고 클라이언트가 보는 바닐라 상태. 예: `minecraft:note_block[instrument=banjo,note=3,powered=false]`.
  겉모양은 자원 팩이 그 상태에 붙인다.
- **칸 표시**: 그 칸이 사용자 블록이라는 표시(종류 키 + 칸 데이터)를 청크 컬럼이 따로 든다. 저장은 청크 영속 데이터
  `ChunkBukkitValues."furnace:custom_blocks"` = `[{pos: [x,y,z], id: "ns:name", data?: {...}}]`. Paper 도 `ChunkBukkitValues` 를 그대로 남기므로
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
| 칸에서 빠짐 | `removed`(바탕 상태의 바닐라 onRemove 대신) |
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
칸 상태가 바뀌면(음표 블록을 눌러 음이 바뀌는 등) 표시는 지워진다. `CustomBlocks#keyAtNow` 로 등록과 무관하게 표시를 읽을 수 있다.

## 5. 쓸 수 없는 바탕 상태

공기, 블록 엔티티를 가진 블록, 유체를 품은 상태(물·용암·잠긴 상태), 덮어 놓을 수 있는 블록(풀 등)은 등록 때 거절한다.

## 6. 아직 없는 것

- 클라이언트에 바탕 상태와 다른 바닐라 상태로 보이기(바탕은 돌, 보이기는 음표 블록), 캐기 속도를 클라이언트 예측과 맞추기 — 2부.
- 같은 바탕 상태를 쓰는 자연 블록(그냥 놓은 음표 블록)을 다른 상태로 보이게 하기.
- 블록 엔티티를 가진 사용자 블록, 바닐라 블록 종류의 동작 바꾸기 걸개(점검 17위).
