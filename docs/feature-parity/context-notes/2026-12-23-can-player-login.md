# 2026-12-23 canPlayerLogin·onPlayerJoinFinish

- Paper 순서: 같은 계정 내보내기(DUPLICATE_LOGIN) → 오버월드에 `ServerPlayer` → 밴·허용 목록·IP 밴·인원 결과를 담은 `PlayerLoginEvent` → 거절이면 `listener.disconnect` 후 null.
- 검사는 진짜 접속과 같은 `PlayerLists.loginRefusal`(`PlayerLifecycle#loginRefusal`). 허용 목록·가득 참 문구만 Paper 처럼 spigot.yml 값으로 바꾼다.
- Paper 와 다른 점: 내보내기 전 `save` 를 따로 부르지 않는다(퇴장 처리가 저장). Furnace API 의 `PlayerLoginEvent` 는 부르지 않는다(연결 정보가 없다).
- 남은 차이(이 작업 밖): 진짜 접속의 허용 목록·가득 참 거절 문구는 spigot.yml 이 아니라 바닐라 번역 문구다.
