# 아이템 동작 (2026-12-22, API 빈칸 점검 묶음 다)

`Furnace#itemBehaviors()` 에 아이템 종류(`minecraft:stick`)나 사용자 아이템 키(`test:ruby_wand`, `ItemBehaviors#tag`)로 `ItemBehavior` 를 건다.
한 스택에는 사용자 아이템 키 쪽이 먼저다. 등록이 하나도 없으면 서버는 바닐라 길만 탄다(입구마다 volatile 읽기 하나).

## 1. 불리는 자리

| 메서드 | 바닐라 자리 | 비고 |
|---|---|---|
| `use` | `Item.use` | PlayerInteractEvent 뒤, 먹기·활보다 먼저. 재사용 대기면 안 부름 |
| `useOn` | `Item.useOn` | 블록 자신의 반응(문·상자) 뒤, 블록 놓기보다 먼저 |
| `useOnEntity` | `Item.interactLivingEntity` | PlayerInteractEntityEvent·사용자 엔티티 동작 뒤, 이름표와 같은 자리 — 거래 창·먹이·타기보다 먼저. 플레이어·생물 아닌 엔티티도 |
| `useTick`·`releaseUsing`·`finishUsing` | `onUseTick`·`releaseUsing`·`finishUsingItem` | 아래 2절 |
| `cancelUsing` | 없음 | 놓거나 다 채우지 못하고 끊겼을 때 |
| `hurtEnemy`·`mineBlock`·`inventoryTick` | 같은 이름 | |

`use`·`useOn`·`useOnEntity` 는 PASS 면 바닐라가 이어지고, 예외도 PASS 로 본다.

## 2. 오래 쓰기

`ItemUseContext#startUsing(ticks)` 를 부르면 처리기가 끝난 뒤 그 손으로 쓰기 시작한다(`use`·`useOn`·`useOnEntity` 어디서나).

```java
@Override public ItemUseResult use(ItemUseContext ctx) { ctx.startUsing(72000); return ItemUseResult.CONSUME; }
@Override public void useTick(ItemUsingContext ctx) { /* 0, 1, 2 … 틱 */ }
@Override public void releaseUsing(ItemUsingContext ctx) { shoot(ctx.player(), ctx.bowPower()); }
```

- 다 채우면 `finishUsing`, 손을 떼면 `releaseUsing`, 칸·아이템이 바뀌거나 죽거나 나가면 `cancelUsing` — 셋 중 하나만 한 번 불린다.
  `useTick` 에서 `stop()` 하면 셋 다 안 불린다. 플러그인이 꺼지거나 등록을 떼면 조용히 끝난다.
- 개수·내구도가 바뀌어도 같은 동작의 아이템이면 이어진다.
- 클라이언트는 서버가 보내는 "사용 중" 표시로 누르고 있음을 안다. 그래서 어떤 아이템이든 되고, 누르는 동안 걸음이 느려진다.
- **자세는 클라이언트가 아이템 종류로 정한다:** 활·쇠뇌·삼지창·방패·망원경·솔·염소 뿔은 그 자세, `food` 컴포넌트가 있으면 먹는 자세, 그 밖에는 자세 없음.
  당기는 그림이 필요하면 바탕 아이템을 활로 고른다(화살이 없어도 된다).
- 방패를 바탕으로 해도 막기는 되지 않는다(동작이 바닐라 쓰기를 대신한다).

## 3. 한 번의 클릭에 한 번만

클라이언트는 서버 쪽 동작을 모르므로, 동작이 받아들인 클릭에도 "엔티티/블록 → 허공 → 왼손" 패킷을 이어 보낸다. 바닐라라면 첫 결과에서 멈췄을 것이라
서버가 뒤따라온 것을 버리고 클라이언트 예측을 되돌린다(같은 틱과 다음 틱, 뒤 차례만). 동작이 PASS 했거나 등록이 없으면 버리지 않는다.
