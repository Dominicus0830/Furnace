# 오류 보고·ServerBuildInfo·플러그인 청크 티켓 — Paper 와 다른 점(확인용, 결정 대기 없음)

- `ServerBuildInfo`: Paper 는 서버 jar 매니페스트에서 읽지만 Furnace 는 매니페스트가 없어 같은 기본값을 쓴다. 브랜드 키 `papermc:paper`, 이름 "Furnace", 빌드 번호·git 없음(버전 글 `1.21.1-DEV (부팅 시각)`). 플러그인이 `isBrandCompatible(papermc:paper)` 로 Paper 호환을 확인하면 참이다.
- 플러그인 청크 티켓(`World/Chunk#…PluginChunkTicket`): Paper 처럼 반경 2·같은 플러그인과 청크는 한 번만. Paper 가 호출 전에 내는 "먼 청크" 경고(`warnUnsafeChunk`)는 아직 없다.
- `StacktraceDeobfuscator` 는 Mojang 이름 실행이라 입력을 그대로 돌려준다(Paper 도 reobf 가 아니면 같다).
- `ServerPlayer.stats`(`ServerStatsCounter`): 값은 서버 통계 파일의 것을 그대로 읽고 쓴다(Spigot 의 disable-stat-saving·forced-stats 검사 포함). 파일 읽기(`parseLocal`)·클라이언트로 보내기(`sendStats`)·변경 표시(`markAllDirty`)는 아직 없다. 월드 밖 플레이어도 같은 UUID 의 서버 통계를 본다(Paper 는 그 UUID 파일을 따로 읽는다).
- `ServerPlayer.textFilter` 는 필터 없음(DUMMY), `chatSession` 은 세션 없음(null) — Furnace 는 서명된 채팅 세션과 채팅 필터 서비스를 쓰지 않는다.
- `ServerPlayer.recipeBook`: 아직 안 함. 서버 레시피 책은 있지만 API(`discoverRecipes`)가 비동기(Future)라, Paper 처럼 `addRecipes` 가 곧바로 추가된 수를 돌려주려면 스레드 규칙 결정이 필요하다(결정 대기).
