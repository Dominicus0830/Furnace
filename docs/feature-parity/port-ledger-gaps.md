# 이식 장부가 찾은 빠진 동작

이식 장부(`tools/mcup/README.md`)에 상태를 채우다가 바닐라 1.21.1 에는 있는데 Furnace 에 없다고 나온 것이다. 소스에서 찾아 확인했고 게임에서 돌려 보지는 않았다. 고치면 장부의 그 줄을 `mcup.py done <이름> --at <위치>` 로 바꾸고 여기서 지운다.

| 번호 | 빠진 것 | 바닐라에서는 | 근거 |
|---|---|---|---|
| L-02 | 채팅 거르기 서버 | `text-filtering-config` 로 바깥 거르기 서버에 채팅을 묻는다 | 이미 알려진 것(`docs/user-todo/entries/2026-12-24-server-properties.md`). 켜면 무시한다는 경고가 나온다 |
| L-05 | 옛 청크와 새 지형 잇기 | 1.18 이전에 만든 청크 옆에 새 청크를 만들 때 지형을 부드럽게 잇고, Y 0 아래를 새로 채운다 | `blending_data` 를 지우기만 하고 읽는 곳이 없다 |
| L-06 | 염소 들이받기의 두 번째 막기 처리(1.21.8) | 들이받은 뒤 `applyItemBlocking` 을 한 번 더 불러 막는 아이템이 한 번 더 닳고 밀린다 | Furnace 는 밀림 절반만 옮겼다(`entity.ai.behavior.RamTarget#blocks`). entity 묶음의 applyItemBlocking 이 들어오면 부른다 |
