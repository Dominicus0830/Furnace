# 영역 2 이식 다리 13차 — 엔티티 인자·반환 줄 (2026-12-06)

- 코디네이터 확정(도미니코 위임): `TamableAnimal.isOwnedBy` 서버가 null 인자에 거짓을 냈다(바닐라는 owner 가 없으면 참, `entity == getOwner()`). 서버를 바닐라 식으로 고침.
- 틀 한계: 엔티티 인자에 null 을 주면 호환 `Peers.entity` 가 NPE 로 거절한다(바닐라는 null 허용 메서드가 많음). 틀 스레드에 null 허용 표지 요청.
- 제외(이유는 `.ports` 주석): hasIndirectPassenger(서버 방향이 반대), canRide·getCollisionHorizontalEscapeVector(protected), setInLove(Paper 이벤트).

## 필드 잇기 시도(원시형 13줄) — 증명 관문이 거절해 뺐다
러너 필드 짝 증명이 `ageLocked`·`aware`·`maxAirTicks`·`removeArrowTime` 등 13줄을 "Paper 가 쓰는 곳에 서버 짝이 그 필드를 쓰지 않는다 / 서버는 setter 로만 쓴다"로 거절했다. 이 필드는 서버가 값을 setter·다른 필드로 들고 있어 단순 같은 이름 잇기가 맞지 않는다. 다음에 하려면 서버 쪽 쓰기 자리를 바닐라와 같은 필드 쓰기로 맞춘 뒤 줄을 넣는다.
