# 2026-12-05 이식 다리 V1(값 레코드) — 네트워크 영역 첫 줄

- G4 네트워크 짝 82줄 중 현재 틀로 잇는 줄은 없었다(레코드·`ByteBuf`·서버 연결 객체). 첫 조각으로 값 레코드(V1) 종류를 만들고 `SignedMessageLink`(root·unsigned·advance 3줄)를 이었다. 바닐라(Paper 같음) 바이트코드와 서버 몸통이 같은 식임을 javap 로 확인했다.
- 껍데기가 빈 레코드인 것(`SignedMessageBody` — 패킷 껍데기가 성분 없이 만든 자리표시)은 `records.spec` + `shimLock` 으로 성분을 먼저 받아야 한다. `PlayerChatMessage`는 `Component`·`FilterMask` 성분이 얽혀 다음 조각.
- 8영역 정적 둘: `SharedSuggestionProvider.matchesSubStr`, `ChunkTrackingView.isWithinDistance`. 서버 `isWithinDistance` 는 반지름 제곱을 long 곱셈으로 했는데 바닐라는 int 곱셈 뒤 long 비교(`imul`·`i2l`)라 같게 고쳤다(뷰 거리 46341 이상에서만 갈림).
- 새 컨테이너에서 서명표: `tools/compat/sig-tables.sh` 가 `./gradlew` 를 부르므로 429 가 나면 스크립트 복사본에 `-I <미러 init>` 를 넣어 돌린다(`~/.gradle/init.d` 쓰기는 자동 모드가 막는다).
