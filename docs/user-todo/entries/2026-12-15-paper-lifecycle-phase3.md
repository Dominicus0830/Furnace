# Paper 수명주기 3단계(부트스트래퍼·로더) — 도미니코 확인

- **loader 의 Maven 저장소(결정 필요)**: Paper `MavenLibraryResolver.addRepository` 로 Central 밖 저장소를 더하는 플러그인이 있다. Furnace 해석기는 Maven Central 만 쓴다(보안 결정). 지금은 경고하고 Central 에서만 찾는다 — 그 저장소에만 있는 라이브러리를 쓰는 플러그인은 loader 단계에서 실패한다. 허용 저장소 목록(운영자 설정, 기본 비어 있음)을 둘지 정해 주세요.
- **코디네이터 확정(도미니코 위임) 후보**: 부트스트랩 주인의 COMMANDS 는 플러그인을 켠 뒤 같은 자리에서 먼저 부른다(Paper 는 데이터 읽기 때). 이유는 Furnace 가 명령을 플러그인 인스턴스에 묶어 올리기 때문.
