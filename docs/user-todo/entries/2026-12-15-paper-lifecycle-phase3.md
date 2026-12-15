# Paper 수명주기 3단계(부트스트래퍼·로더)

- **loader 의 Maven 저장소 — 결정 완료(도미니코 12-15 "Paper처럼 적힌 저장소 모두 허용")**: Maven Central 을 먼저, 없으면 loader 가 더한 http·https 저장소를 차례로 받는다. 더한 저장소에 .sha1 이 없으면 경고만 한다. 라이브러리 받기 자체는 `plugins.compat.libraries.declared`(기본 켜짐)를 따른다.
- **코디네이터 확정(도미니코 위임)**: 부트스트랩 주인의 COMMANDS 는 플러그인을 켠 뒤 같은 자리에서 먼저 부른다(Paper 는 데이터 읽기 때). Furnace 가 명령을 플러그인 인스턴스에 묶어 올리기 때문.
