# 이식 장부가 찾은 빠진 동작

이식 장부(`tools/mcup/README.md`)에 상태를 채우다가 바닐라 1.21.1 에는 있는데 Furnace 에 없다고 나온 것이다. 소스에서 찾아 확인했고 게임에서 돌려 보지는 않았다. 고치면 장부의 그 줄을 `mcup.py done <이름> --at <위치>` 로 바꾸고 여기서 지운다.

| 번호 | 빠진 것 | 바닐라에서는 | 근거 |
|---|---|---|---|
| L-02 | 채팅 거르기 서버 | `text-filtering-config` 로 바깥 거르기 서버에 채팅을 묻는다 | 이미 알려진 것(`docs/user-todo/entries/2026-12-24-server-properties.md`). 켜면 무시한다는 경고가 나온다 |
| L-05 | 옛 청크와 새 지형 잇기 | 1.18 이전에 만든 청크 옆에 새 청크를 만들 때 지형을 부드럽게 잇고, Y 0 아래를 새로 채운다 | `blending_data` 를 지우기만 하고 읽는 곳이 없다 |
| L-09 | 시험 구조물 SNBT 내보내기 | 시험 인스턴스 블록 화면의 "내보내기" 단추는 서버 폴더의 `Minecraft.Server/src/test/convertables/data/` 아래에 구조물을 SNBT 로 쓴다(개발용) | 구조물은 저장하지만 SNBT 파일은 쓰지 않고 "Failed to export" 로 알린다 |
