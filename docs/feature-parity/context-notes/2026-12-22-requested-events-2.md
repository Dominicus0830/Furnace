# 2026-12-22 요청 이벤트 2차

아이템 옮긴 뒤(InventoryItemMovedEvent)·블록 불 꺼짐·불 시간 변경·개체 놓기·개체 부딪힘·가마솥 씻기·책 열기·화살 없이 활 당기기·귓속말·명령 끝난 뒤, 포만감의 포화도, 스폰 이유 BUCKET.

남긴 틈:
- 새 이벤트는 Furnace API 만이다(Bukkit 다리 없음). Bukkit EntityPlaceEvent 는 Block·BlockFace 가 필요해 따로 해야 한다.
- BlockExtinguishEvent 는 양초·양초 케이크만. 모닥불·불 블록은 안 부른다.
- CommandExecutedEvent 는 성공 여부와 결과 값만. 출력 글자는 담지 않는다.
- EntityCollideEvent 는 생물끼리 미는 길(PushScratch)만. 보트·광산 수레 밀기는 안 부른다.
- 호환 SpawnReason 에 BUCKET 이 없어 Bukkit 쪽은 DEFAULT 로 보인다.
