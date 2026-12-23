# 패킷·코덱 설계 1장·3장 (2026-12-23)

- `PackResources` 다섯 메서드와 `BundlerInfo` 둘은 Paper 에서도 추상이라 손 shim 에 추상으로 선언했다. 손 인터페이스에 선언이 없으면 생성기가 던지는 기본 메서드를 채운다.
- 서버가 켠 팩의 파일 읽기는 `Internals#packOpen`(서버 `Pack#open`)이다. 데이터 팩만이라 `CLIENT_RESOURCES` 는 빈다. 경로 검사(`.`·`..`)는 호환 계층(`NmsPackRepository.Opened`)이 한다 — 서버 `PathPack` 은 검사하지 않는다.
- 탭 목록 패킷의 동작별 읽기·쓰기 함수는 선 위 형식을 다시 적지 않고, 그 동작만 든 항목 하나짜리를 서버 코덱에 읽히고 쓴다(`PlayerInfoBridge#readField·writeField`). 바이트는 `PlayerInfoWireTest` 가 64개 조합으로 견준다.
- 생성 패킷 shim 의 안쪽 enum 에 함수 생성자를 더하려면 `packet-shim-extras.txt` 의 `@@ …$ActionType` 구역에 생성자 둘(상수용 무인자 + Paper 모양)을 둔다.
