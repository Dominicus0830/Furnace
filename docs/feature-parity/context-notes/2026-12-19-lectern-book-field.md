# 독서대 한 칸 인벤토리와 Lectern.book 필드 (2026-12-19)

- 서버 `WorldHandle.inventoryOn` 에 독서대를 넣었다. 칸 1개(책). 쓰기는 Paper `LecternInventory.setItem` 바이트코드 그대로: 칸 0 이면 `setBook(책)` 뒤 레벨이 있으면 `LecternBlock.resetBookState(has_book = 책 있음)`. 서버 `setBook(책, 레벨)` 은 쪽 0·쪽 수·서명 책 풀이까지 한다.
- `Lectern.book` 필드는 읽기 전용 리다이렉트 `NmsLecternBook.book`(월드 보기=서버 칸 읽기, 떨어진 것=저장 꼴 `Book`). 읽을 때마다 사본이라 바닐라처럼 같은 객체는 아니다. 필드 대입은 setBook 쪽 부작용(상태·쪽)이 있어 이어 주지 않음.
- Paper 바이트코드(LecternBlockEntity$LecternInventory)로 확인한 것: removeItem/removeItemNoUpdate 는 onBookItemRemove(쪽 0, has_book=false) — 서버 LecternContainer 가 이미 같다.
