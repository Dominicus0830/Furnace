# 오류 보고·ServerBuildInfo·플러그인 청크 티켓 — Paper 와 다른 점(확인용, 결정 대기 없음)

- `ServerBuildInfo`: Paper 는 서버 jar 매니페스트에서 읽지만 Furnace 는 매니페스트가 없어 같은 기본값을 쓴다. 브랜드 키 `papermc:paper`, 이름 "Furnace", 빌드 번호·git 없음(버전 글 `1.21.1-DEV (부팅 시각)`). 플러그인이 `isBrandCompatible(papermc:paper)` 로 Paper 호환을 확인하면 참이다.
- 플러그인 청크 티켓(`World/Chunk#…PluginChunkTicket`): Paper 처럼 반경 2·같은 플러그인과 청크는 한 번만. Paper 가 호출 전에 내는 "먼 청크" 경고(`warnUnsafeChunk`)는 아직 없다.
- `StacktraceDeobfuscator` 는 Mojang 이름 실행이라 입력을 그대로 돌려준다(Paper 도 reobf 가 아니면 같다).
