# 오류 보고·ServerBuildInfo·플러그인 청크 티켓 — Paper 와 다른 점(확인용, 결정 대기 없음)

- `ServerBuildInfo`: Paper 는 서버 jar 매니페스트에서 읽지만 Furnace 는 매니페스트가 없어 같은 기본값을 쓴다. 브랜드 키 `papermc:paper`, 이름 "Furnace", 빌드 번호·git 없음(버전 글 `1.21.1-DEV (부팅 시각)`). 플러그인이 `isBrandCompatible(papermc:paper)` 로 Paper 호환을 확인하면 참이다.
- 플러그인 청크 티켓(`World/Chunk#…PluginChunkTicket`): Paper 처럼 반경 2·같은 플러그인과 청크는 한 번만. Paper 가 호출 전에 내는 "먼 청크" 경고(`warnUnsafeChunk`)는 아직 없다.
- `StacktraceDeobfuscator` 는 Mojang 이름 실행이라 입력을 그대로 돌려준다(Paper 도 reobf 가 아니면 같다).
- `ServerPlayer.stats`(`ServerStatsCounter`): 값은 서버 통계 파일의 것을 그대로 읽고 쓴다(Spigot 의 disable-stat-saving·forced-stats 검사 포함). 파일 읽기(`parseLocal`)·클라이언트로 보내기(`sendStats`)·변경 표시(`markAllDirty`)는 아직 없다. 월드 밖 플레이어도 같은 UUID 의 서버 통계를 본다(Paper 는 그 UUID 파일을 따로 읽는다).
- `ServerPlayer.textFilter` 는 필터 없음(DUMMY), `chatSession` 은 세션 없음(null) — Furnace 는 서명된 채팅 세션과 채팅 필터 서비스를 쓰지 않는다.
- `ServerPlayer.recipeBook`(코디네이터 확정, 도미니코 위임 — 12-05 결정 "주인 스레드로 넘겨 처리하고 기다리기"): `ServerRecipeBook` 의 `addRecipes`·`removeRecipes` 는 Paper 처럼 바로 수를 돌려주되 서버 쪽 일은 주인 스레드로 넘기고 기다린다(최대 10초). `contains` 는 서버가 가진 발견 목록을 본다. 책 설정(열림·필터)·강조·`toNbt`/`fromNbt` 도 서버 레시피 책을 보게 했다(서버 `Player.recipeBookOpen`·`setRecipeBookSetting`·`recipeWillHighlight`·`recipeBookNbt` 등 새 길). `known`·`highlight` 공개 필드는 서버 목록의 산 집합 보기, `bookSettings` 는 서버 설정을 모은 사본(바꿔도 서버에 안 들어가니 `setBookSetting` 을 쓴다 — Paper 와 다른 점).
- `ServerPlayer.updateOptionsNoEvents`(코디네이터 확정, 도미니코 위임): 서버에 클라이언트 설정을 바꾸는 길(`Player.applyClientInformation`)을 새로 만들어 언어·시야·채팅 보이기·스킨 부위·주 손·필터·목록 공개를 바꾼다. 이벤트를 내는 `updateOptions` 는 Paper 몸통 그대로.
