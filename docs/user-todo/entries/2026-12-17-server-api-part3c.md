# Server.getDataPackManager (2026-12-17, Server·UnsafeValues 3부 3차)

코디네이터 확정(도미니코 위임): Paper 와 다른 점만 기록한다.

- `getEnabledDataPacks(world)`·`getDisabledDataPacks(world)`: Paper 는 월드 level.dat 의 켜짐·꺼짐 목록을 읽는다. Furnace 는 월드별 팩 설정이 없어 서버의 지금 선택 목록(켜짐)과 나머지(꺼짐)를 돌려준다.
- `getDataPack(key)`: 없는 키면 Paper 는 NPE(생성자에서)를 내지만 API 문서대로 null 을 돌려준다(플러그인이 실패하지 않는 쪽).
- `isEnabledByFeature`: 1.21.1 에서 기능 플래그가 필요한 것은 주머니(bundle) 하나라, 그것만 bundle 플래그를 확인하고 나머지는 늘 true.
- `CraftDataPackManager`·`CraftDataPack` 의 Paper 생성자(NMS PackRepository·Pack 인자)는 두지 않는다(호환 껍데기에 PackRepository 가 없음). 서명 관문은 "Paper 에 있는데 없는 멤버"는 허용한다.
- 팩 출처 PLUGIN(Furnace 플러그인 jar 팩)은 Paper 에 없어 `DataPack.Source.DEFAULT` 로 보인다.
