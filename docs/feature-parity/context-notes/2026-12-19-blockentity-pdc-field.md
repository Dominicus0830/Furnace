# BlockEntity.persistentDataContainer 필드 리다이렉트 (2026-12-19)

- 읽기 전용 리다이렉트 `=> NmsBlockEntityPdc.persistentDataContainer read=any`. 늘 같은 객체(Paper 는 생성자에서 한 번 만든다).
- 월드의 보기: `BlockEntityPdc`(TileState getState(false) 와 같은 살아 있는 몸 — 호출마다 주인 region). 떨어진 블록 엔티티: PublicBukkitValues 사본을 든 메모리 몸, 저장 꼴(`base()`)이 그 내용을 싣고 새로 실으면(loadWithComponents·furnaceDetachedLoad) 몸을 버린다.
- 한계: 새 컨테이너를 필드에 대입하는 플러그인은 거절(쓰기 접근자 없음).
