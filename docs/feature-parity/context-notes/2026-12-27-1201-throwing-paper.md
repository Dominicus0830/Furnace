# 1.20.1 Paper 설정·플러그인 쪽 던지는 메서드 (2026-12-27)

범위: `io/papermc/paper`(청크·월드·MCUtil 제외), `com/destroystokyo/paper`(entity 제외). 처음 179개에서 120개 남음(손으로 채운 것과 다른 PR 의 생성기 규칙으로 풀린 것 합쳐)(`tools/compat/throwing/run.sh`).

## 채운 것
속성 보기 두 생성자, 게임 이벤트 태그 생성자, 블록 소리 묶음 생성자, 물고기 떼 보기 생성자, `DisplayNames`, `ServerEnvironment`, `ServerWorkerThread`,
`TickThread#softEnsureTickThread`, `LockingClassLoaderGroup$ClassLockEntry`, `SyncLoadFinder`, 서버 목록 핑 이벤트 구현(`CraftServer#getServerIcon` 반환형을 Paper 와 같게),
`SpigotWorldConfig#getInt(String,int,boolean)`, `StacktraceDeobfuscator` 의 표 칸, `PluginFileType`(jar 가 Paper·Spigot 플러그인인지와 설명 읽기), `PaperPluginManagerImpl`(Bukkit 관리자에 넘김), `FoliaEntityScheduler`(Furnace 엔티티 스케줄러에 넘김).

## 남은 것과 까닭
> 다시 가른 뒤(12-27) 이 표에서 채운 것: `DumpListenersCommand`, `/paper` 명령 자신과 자동완성, 콘솔 자동완성, ANSI·NBT 글 변환, 설정 값 변환(`Duration` 등), 플러그인 의존 그래프. 나머지의 갈래는 `2026-12-27-1201-throwing-recheck.md`.

| 수 | 묶음 | 까닭 |
|---|---|---|
| 43 | Paper 플러그인 읽기 내부(공급자, `PaperPluginClassLoader`, 저장소 등) | Furnace 는 자기 로더로 플러그인을 읽어 이 객체들을 만들지 않고 클래스 계층도 다르다 |
| 36 | Paper 설정(`Configurations`, `PaperConfigurations`, 직렬화기) | `MinecraftServer.paperConfigurations` 가 없어 `PaperConfigurations` 객체를 만들지 않는다 |
| 2 | Folia 엔티티 스케줄러의 비공개 내부 | 손 클래스가 쓰지 않는 길. Paper `EntityScheduler` 필드를 만들면 Furnace 가 틱을 돌리지 않아 작업이 조용히 안 돈다 |
| 15 | `/paper` 하위 명령 | 위 플러그인·설정·청크 내부에 기댄다. `DumpListenersCommand` 는 Paper 의 `HandlerList` 비공개 표가 Furnace API 에 없다 |
| 5 | Swing 서버 창(`gui`) | 그래프 자료 클래스가 컴파일 경로에 없다 |
| 19 | 콘솔 자동완성(jline 없음), 로그 가로채기(`System.setOut`), 파일 I/O 스레드, 다른 레드스톤 계산기, `PooledObjects`(MCUtil 몫), ANSI·NBT 글 변환(라이브러리·`TagParser` 없음) 등 | |

## 설정 라이브러리(configurate) 는 이미 있다
`ServerLibraries` 의 `configurate` 묶음(core·yaml 4.1.2, geantyref 1.3.11)이 플러그인 클래스에 `org/spongepowered/configurate/` 가 보이면 공유 로더(플러그인의 부모)에 붙는다. 서버 jar 에 싣지 않고 Maven Central 에서 받는다. 그래서 새로 실을 것은 없다.

함정: 처음에 이것을 모르고 "싣지 않는다"고 적었다. Paper 라이브러리가 있는지 볼 때는 서버 jar·빌드 파일이 아니라 `server/plugin/library/ServerLibraries.java` 를 먼저 본다. `PaperConfigurations` 객체로 가는 길(`MinecraftServer.paperConfigurations`)은 여전히 없어 위의 Paper 설정 36개는 그대로다.
