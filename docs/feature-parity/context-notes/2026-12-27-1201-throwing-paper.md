# 1.20.1 Paper 설정·플러그인 쪽 던지는 메서드 (2026-12-27)

범위: `io/papermc/paper`(청크·월드·MCUtil 제외), `com/destroystokyo/paper`(entity 제외). 처음 179개에서 120개 남음(손으로 채운 것과 다른 PR 의 생성기 규칙으로 풀린 것 합쳐)(`tools/compat/throwing/run.sh`).

## 채운 것
속성 보기 두 생성자, 게임 이벤트 태그 생성자, 블록 소리 묶음 생성자, 물고기 떼 보기 생성자, `DisplayNames`, `ServerEnvironment`, `ServerWorkerThread`,
`TickThread#softEnsureTickThread`, `LockingClassLoaderGroup$ClassLockEntry`, `SyncLoadFinder`, 서버 목록 핑 이벤트 구현(`CraftServer#getServerIcon` 반환형을 Paper 와 같게),
`SpigotWorldConfig#getInt(String,int,boolean)`, `StacktraceDeobfuscator` 의 표 칸, `PluginFileType`(jar 가 Paper·Spigot 플러그인인지와 설명 읽기), `PaperPluginManagerImpl`(Bukkit 관리자에 넘김), `FoliaEntityScheduler`(Furnace 엔티티 스케줄러에 넘김).

## 남은 것과 까닭
| 수 | 묶음 | 까닭 |
|---|---|---|
| 43 | Paper 플러그인 읽기 내부(공급자, `PaperPluginClassLoader`, 저장소 등) | Furnace 는 자기 로더로 플러그인을 읽어 이 객체들을 만들지 않고 클래스 계층도 다르다 |
| 36 | Paper 설정(`Configurations`, `PaperConfigurations`, 직렬화기) | 아래 "설정 라이브러리" |
| 2 | Folia 엔티티 스케줄러의 비공개 내부 | 손 클래스가 쓰지 않는 길. Paper `EntityScheduler` 필드를 만들면 Furnace 가 틱을 돌리지 않아 작업이 조용히 안 돈다 |
| 15 | `/paper` 하위 명령 | 위 플러그인·설정·청크 내부에 기댄다. `DumpListenersCommand` 는 Paper 의 `HandlerList` 비공개 표가 Furnace API 에 없다 |
| 5 | Swing 서버 창(`gui`) | 그래프 자료 클래스가 컴파일 경로에 없다 |
| 19 | 콘솔 자동완성(jline 없음), 로그 가로채기(`System.setOut`), 파일 I/O 스레드, 다른 레드스톤 계산기, `PooledObjects`(MCUtil 몫), ANSI·NBT 글 변환(라이브러리·`TagParser` 없음) 등 | |

## 설정 라이브러리(configurate) — 싣지 않는다 (코디네이터 확정, 도미니코 위임)
- 크기: Paper 1.20.1 의 configurate-core 4.1.2(326KB)·configurate-yaml 4.1.2(27KB)·geantyref 1.3.11(69KB), 모두 약 420KB. SnakeYAML 은 이미 있다.
- 라이선스: Apache-2.0 으로 알고 있다(jar 안에서 확인하지는 않았다). 실으면 확인하고 고지를 넣어야 한다.
- 충돌: `PluginJarLoader` 는 부모 우선(`URLClassLoader` 기본)이라, 서버에 실으면 configurate 를 이름 바꾸지 않고 담은 플러그인도 서버 것(4.1.2)을 쓰게 된다. 더 새 판을 담은 플러그인이 깨질 수 있다.
- 얻는 것이 작다: 라이브러리를 실어도 `PaperConfigurations` 객체로 가는 길(`MinecraftServer.paperConfigurations`)이 없어 설정 읽기 내부는 여전히 따로 만들어야 한다. 플러그인이 쓰는 `GlobalConfiguration.get()`·`level.paperConfig()` 는 지금도 된다.

**알려진 차이:** AdvancedServerList 5.4.1 의 `/asl migrate serverlistplus` 는 서버의 configurate 를 쓰므로 Furnace 에서 안 된다(jar 171개를 코드로 확인해 이 하나, 실행은 안 함).
