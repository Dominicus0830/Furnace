# 영역 2 이식 다리 13차 — 엔티티 인자·반환 줄 (2026-12-06)

- 코디네이터 확정(도미니코 위임): `TamableAnimal.isOwnedBy` 서버가 null 인자에 거짓을 냈다(바닐라는 owner 가 없으면 참, `entity == getOwner()`). 서버를 바닐라 식으로 고침.
- 틀 한계: 엔티티 인자에 null 을 주면 호환 `Peers.entity` 가 NPE 로 거절한다(바닐라는 null 허용 메서드가 많음). 틀 스레드에 null 허용 표지 요청.
- 제외(이유는 `.ports` 주석): hasIndirectPassenger(서버 방향이 반대), canRide·getCollisionHorizontalEscapeVector(protected), setInLove(Paper 이벤트).
