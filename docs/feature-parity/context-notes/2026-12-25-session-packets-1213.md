# 접속·이동·사망·부활 대조(1.21.3)

`tools/scene-diff` 의 `session` 장면(`compare_join`, 봇 `respawn`)으로 바닐라 1.21.3 과 패킷·저장을 견줬다.

- 고침: 죽을 때 달리던 플레이어가 부활 뒤에도 달리기·웅크리기 상태였다(새 ServerPlayer 는 둘 다 꺼짐).
- 고침: 죽고 20틱 뒤에도 죽은 플레이어가 엔티티 추적에 남아 이동 패킷을 계속 받았다(바닐라 ChunkMap.removeEntity 는 모두 지우라고 보낸다).
- 남긴 것: 부활 때 held_item_slot·simulation_distance(Paper), 접속 때 자기 입장 메시지(Paper), 접속 직후 위치 재확정 패킷 1개(낙하 방지 게이트), 본인 엔티티 데이터가 두 패킷으로 나뉨(값은 같음).
- 무시: 체력 회복 시점, 죽을 때 떨어진 아이템·경험치 구슬의 무작위 값, warden_spawn_tracker 틱(접속 시점 차이).
