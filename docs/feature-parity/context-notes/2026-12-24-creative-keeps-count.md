# 크리에이티브에서 하나뿐인 아이템이 없어지던 것 (2026-12-24)

- 바닐라 1.21.1 은 크리에이티브일 때 `ServerPlayerGameMode.useItemOn`(블록에 쓰기)과 `Player.interactOn`(엔티티에 쓰기) 앞뒤로
  손 스택의 개수를 되돌린다. 아이템 코드가 `shrink(1)` 로 0 을 만들어도 남는다.
- Furnace 의 스택은 불변이라 0 개가 되면 `EMPTY` 로 바뀐다. 되돌릴 때 "같은 아이템인가"만 보면 0 개 경우를 놓친다.
- `BlockPlacement.creativeKeeps` 하나로 두 길을 맞춘다. 새 `interactOn` 길을 만들면 `ConnectionHandler.interactEntity` 안에 둔다
  (밖에 두면 되돌리기가 빠진다). INTERACT_AT(갑옷 거치대 장비 바꾸기)은 바닐라도 되돌리지 않는다.
