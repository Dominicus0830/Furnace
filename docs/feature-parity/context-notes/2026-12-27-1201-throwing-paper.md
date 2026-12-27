# 1.20.1 Paper 설정·플러그인 쪽 던지는 메서드 (2026-12-27)

범위: `io/papermc/paper`(청크·월드·MCUtil 제외), `com/destroystokyo/paper`(entity 제외). 179개에서 25개를 손으로 채워 154개 남음(`tools/compat/throwing/run.sh`).

## 채운 것
속성 보기 두 생성자, 게임 이벤트 태그 생성자, 블록 소리 묶음 생성자, 물고기 떼 보기 생성자, `DisplayNames`, `ServerEnvironment`, `ServerWorkerThread`,
`TickThread#softEnsureTickThread`, `LockingClassLoaderGroup$ClassLockEntry`, `SyncLoadFinder`, 서버 목록 핑 이벤트 구현(`CraftServer#getServerIcon` 반환형을 Paper 와 같게),
`SpigotWorldConfig#getInt(String,int,boolean)`, `StacktraceDeobfuscator` 의 표 칸.

## 남은 것과 까닭
| 대략 수 | 묶음 | 까닭 |
|---|---|---|
| 약 55 | Paper 플러그인 읽기 내부(`PluginFileType`, 공급자, `PaperPluginClassLoader`, `PaperPluginManagerImpl`) | Furnace 는 자기 로더로 플러그인을 읽어 이 객체들을 만들지 않는다. `CraftServer.paperPluginManager` 를 빈 겉모양으로 두면 PlugManX 같은 도구가 Paper 내부 길로 갈 수 있어 두지 않았다 |
| 약 30 | Paper 설정(`Configurations`, `PaperConfigurations`, 직렬화기) | 설정 라이브러리(configurate)를 싣지 않는다. Furnace 는 `paper-*.yml` 을 따로 읽는다 |
| 약 23 | Folia 스케줄러 내부 | 생성기 규칙(VarHandle)이 다른 PR 로 들어오면 풀릴 것 |
| 약 20 | `/paper` 하위 명령 | 위 플러그인·설정·청크 내부에 기댄다. `DumpListenersCommand` 는 Paper 의 `HandlerList` 비공개 표가 Furnace API 에 없다 |
| 약 10 | Swing 서버 창(`gui`) | 그래프 자료 클래스가 컴파일 경로에 없다. 플러그인이 쓸 일이 없다 |
| 나머지 | 콘솔 자동완성(jline 없음), 로그 가로채기(`System.setOut`), 파일 I/O 스레드, 다른 레드스톤 계산기, `PooledObjects`(MCUtil 몫), ANSI·NBT 글 변환(라이브러리·`TagParser` 없음) | |
