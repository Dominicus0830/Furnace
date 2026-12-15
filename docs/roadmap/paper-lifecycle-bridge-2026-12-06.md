# Paper 수명주기 API 다리 설계 (2026-12-06)

상태: 1단계 구현(이 문서와 같은 PR). 2~4단계는 계획.

## 0. 왜

러너 호환 보고서(`compat-h4-report-c0008f807`)에서 Paper 수명주기 API 를 가리키는 표본 jar 가 약 20개다
(`LifecycleEventManager` 20개, `Commands` 19개, `BootstrapContext` 13개, `PluginBootstrap` 8개, `PluginLoader` 7개).
그중 ClickMobs·ClickVillagers·CustomPlayerModels·SmartSpawner 4개는 `onEnable` 에서
`getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, …)` 를 부르다 `LifecycleEventType` 클래스가 없어 아예 안 켜진다.
네 jar 를 바이트코드로 보면 모두 같은 틀이다: COMMANDS 처리기 안에서 `event.registrar().register(Commands.literal(…)…build())`.
기본 인자(`StringArgumentType`·`IntegerArgumentType`·`BoolArgumentType`·`FloatArgumentType`·`DoubleArgumentType`)를 쓰고,
뒤의 두 jar 는 `ArgumentTypes.player()` 도 쓴다. CustomPlayerModels 는 `registrar().getDispatcher().register(…)` 로도 올린다.

## 1. Paper 1.21.1 동작(원문: Paper `33ff3dff` 의 `Add-Lifecycle-Event-system`·`Brigadier-based-command-API` 패치)

### 1.1 수명주기 사건
- `LifecycleEventOwner` = `Plugin`(모든 JavaPlugin) 또는 `BootstrapContext`(paper-plugin.yml 부트스트래퍼). `getPluginMeta()` 만 있다.
- `JavaPlugin` 은 만들 때 `Bukkit.getUnsafe().createPluginLifecycleEventManager(this, () -> allowsLifecycleRegistration)` 로 관리자를 갖는다.
  `allowsLifecycleRegistration` 은 처음 true, `setEnabled(true)` 가 `onEnable()` 을 부른 뒤 **finally 에서 false**. 그 뒤 등록하면
  `IllegalStateException("Cannot register lifecycle event handlers")`. 부트스트랩 문맥도 `bootstrap()` 이 끝나면 잠긴다.
- 사건 종류 두 가지: `Monitorable`(감시 처리기는 맨 뒤, 나머지는 등록 순) · `Prioritizable`(정수 우선순위 오름차순, 같으면 등록 순, 감시는 맨 뒤).
  처리기 설정은 `newHandler(h)` 로 만든 뒤 `.priority(n)`·`.monitor()`.
- 주인 검사: 사건 종류마다 받는 주인 클래스가 있다. 다른 주인으로 등록하면 `IllegalArgumentException("You cannot register the lifecycle event '<이름>' on <주인>")`.
- 부르기: 주인 조건(예: `Plugin.class::isInstance`)을 통과한 처리기만 차례로. 처리기가 던지면
  `RuntimeException("Could not run '<이름>' lifecycle event handler from <표시 이름>")` 으로 감싸 **던진다**(남은 처리기는 안 돈다).
  다 돌고 나면 `invalidate()` — 등록기를 그 뒤에 쓰면 오류.
- 플러그인을 끄면 그 플러그인의 처리기를 모두 지운다(`unregisterAllEventHandlersFor`).
- 부트스트랩 문맥에서 다시 불리는 사건(COMMANDS 등)을 등록하면 `/reload`(Bukkit 플러그인 리로드)가 막힌다.

### 1.2 COMMANDS 와 `Commands` 등록기
- `LifecycleEvents.COMMANDS` = `Prioritizable<LifecycleEventOwner, ReloadableRegistrarEvent<Commands>>`, 이름 `"commands"`.
- 언제 불리나:
  - 일반 플러그인(`Plugin` 주인): `enablePlugins(POSTWORLD)` 직후, `ServerLoadEvent` 직전. 원인 `INITIAL`. Bukkit `/reload` 때도(원인 `RELOAD`).
  - 데이터 팩 `/reload`(minecraft:reload): 바닐라가 명령 트리를 새로 만들고 Bukkit 명령을 옮긴 뒤 다시 부른다(원인 `RELOAD`).
  - 부트스트랩 주인: 바닐라 `Commands` 를 만들 때(첫 데이터 팩 읽기) 먼저. 원인은 서버가 없으면 `INITIAL`.
- 처리기가 돌 때 등록기의 "지금 주인"이 그 처리기의 주인이다. `register(node, 설명, 별칭)` 은 그 주인의 `PluginMeta` 로 올린다.
- 올리는 규칙(`PaperCommands.registerWithFlags`):
  1. 이름공간 = 플러그인 이름 소문자(공백 그대로). 루트 노드 `"<ns>:<label>"` 에 플러그인 트리를 그대로(자식·실행·요구 조건) 단다 — 이것이 본체.
  2. `<label>` 은 본체로 가는 **리다이렉트 노드**(본체가 자식이 없거나 `FLATTEN_ALIASES` 면 자식을 복사한 노드). 덮어쓰기=true.
  3. 별칭 `<a>`·`<ns>:<a>` 도 같은 방식, 덮어쓰기=false(단 바닐라 명령은 늘 덮어쓴다).
  4. 같은 이름이 이미 있으면: 바닐라 명령이면 지우고 올림, 다른 플러그인 명령이면 덮어쓰기일 때만 올림.
  5. 돌려주는 값 = 실제로 올라간 이름 집합.
- `register(label, 설명, 별칭, BasicCommand)` = `literal(label).requires(canUse(sender)).executes(빈 인자).then(argument("args", greedyString()).suggests(…).executes(…))`.
  인자는 `StringUtils.split(args, ' ')`(빈 칸 버림), 자동완성은 끝 빈 칸이면 빈 인자를 하나 더한다. 오프셋은 마지막 빈 칸 다음.
- 인자 타입 변환(`ApiMirrorRootNode`): Brigadier 기본 6종은 그대로, `CustomArgumentType` 은 클라이언트에 `getNativeType()` 를 보이고 읽기는 사용자 타입,
  `ArgumentTypes.*` 은 바닐라 타입, 그 밖은 `IllegalArgumentException("Custom unknown argument type was passed, should be wrapped inside an CustomArgumentType.")`.
  사용자 타입이 `listSuggestions` 를 덮어쓰면 그 노드는 서버에 자동완성을 묻는다(ask_server).
- `getDispatcher()` 는 무효 상태(사건 밖)면 `IllegalStateException("cannot access the dispatcher in this context")`. 돌려주는 디스패처의 루트에 `addChild` 하면
  바닐라 트리로 변환돼 올라간다(이 길은 별칭·이름공간 없이 그 이름 하나만).
- 실행 출처: 바닐라 `CommandSourceStack`(= Paper `CommandSourceStack`). `getSender()` 는 원래 보낸 쪽, `getExecutor()` 는 `execute as` 로 바뀐 엔티티, `getLocation()` 은 위치·시선·월드.

## 2. Furnace 구조

### 2.1 원칙
- 플러그인이 만든 Brigadier 트리(진짜 `com.mojang.brigadier`, 공유 라이브러리 묶음)를 **서버 명령 트리의 진짜 노드로 변환**한다 — Paper 의 `ApiMirrorRootNode` 와 같은 방식.
  그래서 `/execute as @a run <플러그인 명령>`, 리다이렉트, 클라이언트 쪽 구문 강조·자동완성이 바닐라 명령과 같은 길을 탄다.
- 어댑터 경계: 서버는 호환 계층을 모른다. 호환 계층은 `furnace-api` 의 `CommandBuilder`(중립 트리 명세)로 서버에 올린다. 그래서 API 를 넓힌다(2.2).
- 읽기(parse)는 플러그인 쪽 진짜 Brigadier 가 한다(`ArgumentType.parse(StringReader)`). 서버는 같은 입력·커서를 넘겨 받고 결과 값과 커서를 돌려받는다.
  오류 문구는 플러그인 Brigadier 의 기본 예외(이미 `BrigadierExceptions.furnaceInstall()` 로 바닐라 번역 키로 바뀜)를 그대로 Text 로 옮긴다.

### 2.2 API 확장(`org.domi.furnace.api.command`)
- `CommandBuilder.ArgType`: `longInt`·`floating` 추가(Brigadier long·float), `custom(client, parser)` — 클라이언트에 보일 타입 + 서버 밖 읽개.
- `CommandBuilder`: `redirect(target)`·`redirect(target, modifier)`·`fork(target, modifier)`, `requiresSource(Predicate<CommandSourceView>)`,
  `suggests(ContextSuggester)`(문맥·범위 있는 자동완성, 클라이언트는 서버에 묻는다).
- `CommandBuilder.Context`: `source()`(위치·시선·월드·실행 엔티티), `argument(name)` 원값, `nodes()`(지나온 노드와 범위), `range()`, `child()`.
- `CommandSourceView`: 보낸 쪽·월드·좌표·시선·실행 엔티티. 리다이렉트 수정자가 돌려준 출처를 서버가 다시 알아본다.
- `CommandParseException`(RuntimeException): 문구(Text)·입력·커서. 서버는 자기 `CommandSyntaxException` 으로 바꿔 바닐라와 같은 빨간 오류·"<--[HERE]" 줄을 낸다.
- `CommandRegistry.rootKind(name)`·`addRoot(plugin, root)`·`removeRoot(plugin, name)`: 호환 계층이 Paper `registerIntoDispatcher` 규칙(바닐라는 늘 덮어씀, 플러그인 명령은 덮어쓰기일 때만)을
  그대로 돌리고, 서버는 Brigadier `addChild` 합치기만 한다. 같은 명세는 같은 노드(정체 캐시)라 리다이렉트 대상이 하나로 모인다.

### 2.3 호환 계층
- `io.papermc.paper.plugin.lifecycle.event.**`, `Plugin#getLifecycleManager`,
  `JavaPlugin` 잠금, `UnsafeValues#createPluginLifecycleEventManager`.
- `PaperCommands`(등록기): 플러그인 쪽 진짜 `CommandDispatcher` 의 루트를 거울 루트로 둔다. 거울 루트 `addChild` → 변환 → `registerRoot`.
- 변환기: 플러그인 노드 → `CommandBuilder`(정체 지도로 리다이렉트·순환 처리). 실행 때 서버 문맥 → 플러그인 `CommandContext`(인자·노드·범위·자식) 를 다시 지어
  플러그인 `Command.run` 을 부른다. 출처는 NMS shim `CommandSourceStack`(= Paper `PaperCommandSourceStack`)에 위치·시선·월드·실행 엔티티를 실은 것.
- 스레드: 실행은 서버 명령 큐(전역 스레드)에서 `PrimaryThread` 표시 안. 자동완성은 옛 명령처럼 전역으로 넘겨 기다린다(시간 제한, 넘으면 빈 목록).
- 플러그인 읽개가 `RuntimeException` 을 던지면 서버는 오류를 남기고 바닐라 `command.failed` 구문 오류로 바꾼다(서버 명령 스레드를 깨지 않음).
- 공유 라이브러리: `io/papermc/paper/command/brigadier/` 를 쓰는 jar 도 brigadier 묶음을 받게 한다(등록기는 Brigadier 를 늘 쓴다).

### 2.4 의도한 차이(Paper 와 다름)
- **처리기 예외에 서버를 멈추지 않는다.** Paper 는 COMMANDS 처리기가 던지면 서버 시작이 실패한다. Furnace 는 같은 문구로 오류를 남기고 다음 처리기를 돈다
  (도미니코 기본 방침 "플러그인을 실패시키지 않는 쪽". 결정 기록 `docs/user-todo/entries/2026-12-06-paper-lifecycle-handler-errors.md`).
- 플러그인을 끄면 그 명령을 트리에서 뺀다(Furnace 다른 명령과 같다, 개발 모드 핫 리로드). Paper 는 남겨 둔다.

## 3. 단계

| 단계 | 내용 | 표본에서 풀리는 것 |
|---|---|---|
| 1 (이 PR) | 수명주기 코어 전부, COMMANDS(INITIAL), `Commands` 등록기(노드·BasicCommand·getDispatcher·플래그), 기본 6타입, `CustomArgumentType`(기본 타입 위), 리다이렉트·포크 | ClickMobs·ClickVillagers 켜짐, 나머지 둘은 플레이어 인자 명령만 빠짐 |
| 2 | `ArgumentTypes`(바닐라 인자: 엔티티·플레이어 선택자, 좌표, 월드, 아이템, 블록 상태, 글 …)·`*Resolver`, `MessageComponentSerializer`, `CommandRegisteredEvent`, Bukkit 명령 지도에 보이기(`PluginVanillaCommandWrapper`), 데이터 팩 `/reload` 때 RELOAD 다시 부르기 | SmartSpawner·CustomPlayerModels 전체 |
| 3 | paper-plugin.yml `bootstrapper`·`loader`: `PluginBootstrap`·`BootstrapContext`·`PluginProviderContext`·`PluginLoader`·`PluginClasspathBuilder`·`MavenLibraryResolver`·`JarLibrary`, 부트스트랩 주인 COMMANDS | PlasmoVoice 등 |
| 4 (구현됨) | `LifecycleEvents.TAGS`(태그 등록기), `RegistryEvents`(레지스트리 고치기·얼리기 사건) | 마법 부여 추가 플러그인 등 |

1단계에서 `LifecycleEvents` 에는 COMMANDS 만 둔다. TAGS 는 실제로 태그를 고치는 길이 생기는 4단계에서 넣는다(부르지 않는 껍데기 상수는 만들지 않는다).
바닐라 루트(`getDispatcher().getRoot().getChild("tp")`)를 플러그인 쪽에서 보는 그림자 노드도 2단계 — 1단계 거울 루트의 `getChildren`·`getChild` 는 그 등록기로 넣은 노드만 보인다.
`BootstrapContext`·`PluginBootstrap` 형식은 3단계에서 실행과 함께 넣는다(부르는 길 없는 형식만 먼저 두지 않음).
서버가 다 켜진 뒤 늦게 켜진 플러그인(핫 리로드)은 COMMANDS 를 받지 못한다 — Paper 도 같고, RELOAD 원인으로 다시 부르는 것은 2단계.

구현 메모: 처리기를 지울 때(플러그인 끄기) 비감시 삽입 위치(`nonMonitorIdx`)를 같이 줄인다 — 줄이지 않으면 다시 넣는 처리기가 감시 뒤에 붙는다.

## 4. 시험
- 수명주기: 우선순위·감시 순서, 주인 검사, 잠금(onEnable 뒤), 끄면 지움, 처리기 예외.
- 명령: 진짜 Brigadier 모양의 대역(시험 전용 `src/brigadier`)으로 트리를 만들어 서버 디스패처로 실행·오류·자동완성·트리 패킷(이름·리다이렉트·ask_server)·`execute run` 까지.
- 실제 jar: 러너 `runner-verify`(호환 보고서 0절) — ClickMobs·ClickVillagers 가 ENABLED 로 바뀌는지.

## 5. 멈춘 자리와 남은 일 (2026-12-06, 도미니코 지시로 1단계 병합 뒤 멈춤)

1단계(PR 849)만 병합한다. 2단계는 일부를 만들어 시험까지 통과시켰지만 PR 로 내지 않았다. 그 작업은 공유 폴더에 남겨 두었다.
- `furnace/wip/paper-lifecycle-phase2-2026-12-06.bundle`: git 묶음(1단계 머리 위 커밋 2개 + 합치기). `git fetch <bundle> claude/paper-lifecycle-args` 로 받는다.
- 같은 내용의 차분: `furnace/wip/paper-lifecycle-phase2-2026-12-06.patch`.

**2단계에서 끝낸 것 (묶음 안, 시험 `PaperArgumentTypesTest` 5개 통과)**
- API `VanillaArg`·`ArgType.Vanilla`, `CommandRegistry.parseVanilla·suggestVanilla·vanillaExamples`, `ChatInternals.commandMessage`.
- 서버 `VanillaArgs`(바닐라 인자 → API 값, 선택자는 영역 빌리기로 동기 해석), `UuidArgument`·`FloatRangeArgument`, `EntitySelector.findRidersNow`, `MessageArgument` 동기 해석, `SignableCommand` 가 감싼 메시지 인자도 알아봄.
- 호환 `ArgumentTypes`(resource·resourceKey 빼고 전부)·`VanillaArgumentProviderImpl`·`*Resolver`·`RangeProvider`·`SignedMessageResolver`, `LookAnchor`·`Mirror`·`StructureRotation`.
- 컴파일 전 초안: `MessageComponentSerializer`(+Holder·Impl), `PaperBrigadier`, `BukkitBrigadierCommand`, `CommandRegisteredEvent`, `org.bukkit.Warning`.

**2단계에서 남은 것**
- 위 초안 컴파일·시험(`CompatLinkTest` 제외 목록에 새 Brigadier 클래스 추가 필요할 수 있음).
- `CommandRegisteredEvent` 는 Paper 1.21.1 이 부르지 않는다(Bukkit 명령을 `BukkitCommandNode` 로 바로 넣음) — 클래스만 두고 부르지 않는 것이 Paper 와 같다.
- `AsyncPlayerSendCommandsEvent`(명령 트리를 보내기 전 비동기·동기 두 번, 플러그인이 Brigadier 루트를 고침 → 고친 트리를 보냄), `AsyncPlayerSendSuggestionsEvent`(자동완성 응답, 빈 결과면 취소된 채로 부름) — 서버 트리 보내기 자리에 걸이 필요.
- 데이터 팩 `/reload` 때 COMMANDS 를 RELOAD 원인으로 다시 부르기, 바닐라 루트 그림자 노드(`getRoot().getChild("tp")`), Bukkit 명령 지도에 보이기(`PluginVanillaCommandWrapper`).
- 지울 예정 이벤트를 구독할 때 Paper 가 내는 경고(`Warning`·`Server.getWarningState`, bukkit.yml `deprecated-verbose`)는 호환 `registerEvents` 에 아직 없다 — `Server` 멤버라 네트워크 스레드 몫과 겹친다.

**3단계·4단계**: 위 3절 표 그대로, 시작하지 않았다. `ArgumentTypes.resource·resourceKey` 는 `RegistryKey` 가 생기는 4단계로 옮겼다.

**12-15 갱신**: 위 보관 작업을 기준 브랜치에 얹어 PR 855 로 냈다(컴파일 전 초안도 컴파일되고 `:furnace-compat-paper:test` 전체 통과, `CompatLinkTest` 제외 목록에 `BukkitBrigadierCommand` 추가). "2단계에서 남은 것" 중 AsyncPlayerSendCommandsEvent·AsyncPlayerSendSuggestionsEvent 걸이, RELOAD 재호출, 바닐라 루트 그림자 노드, `Warning` 연결은 아직이다.

**12-15 갱신(2)**: 2단계 나머지를 이어 끝냈다. Paper 1.21.1 `Commands.sendCommands/sendAsync/runSync`·`ServerGamePacketListenerImpl` 845·877줄 소스로 시점·횟수·스레드를 맞췄다.
- `AsyncPlayerSendCommandsEvent`: 서버가 플레이어 몫으로 거른 클라이언트 트리 복사본(`ClientCommandNode`, API)을 만들고, 비동기 단계(전용 풀 스레드, `hasFiredAsync=false`) → 전역 스레드(`true`) 순서로 두 번 부른 뒤 `PlayerCommandSendEvent` 를 부르고 보낸다. `PlayerCommandSendEvent` 의 이름 모음은 Paper 처럼 **고치기 전** 최상위 이름이다. 호환 `ClientTreeBridge` 가 복사본을 플러그인 진짜 Brigadier 루트로 비춰 주고 고친 루트를 되돌린다(서버 인자 형·후보 제공자는 원래 노드를 그대로 재사용, 플러그인이 더한 노드는 기본 인자 형만 보낼 수 있다). 구독자가 없으면 기존 길과 같다(`CommandTreePacket` 를 복사본 → 패킷 두 단계로 나눴고 기존 시험이 같은 바이트를 낸다).
- `AsyncPlayerSendSuggestionsEvent`: 서버 후보 길(후보를 만든 스레드, 동기)과 `AsyncTabCompleteEvent` 후보 길(자동완성 전용 스레드, 비동기) 두 곳. 후보가 비면 취소된 채로 부르고, 응답은 1000개로 다시 자른다.
- `/reload`(데이터 팩) 뒤 `PluginFormat.dataPacksReloaded` → 호환이 `LifecycleEvents.COMMANDS` 를 `RELOAD` 로 다시 부른다. Furnace 는 디스패처를 새로 만들지 않아 플러그인 명령이 그대로 남고 처리기가 같은 명령을 다시 올릴 뿐이다.
- 바닐라 루트 그림자 노드: 등록기 루트의 `getChild`·`getChildren` 이 서버 루트 전체를 비춘다(이 등록기가 붙인 노드는 그대로, 나머지는 자식을 못 보는 `ShadowNode`). `CommandRegistry.rootNames()` 추가.
- `Warning` 연결: `Server#getWarningState`, 지울 예정인 이벤트의 `registerEvents` 경고(Paper `PaperEventManager`), `AuthorNagException`. `PlayerChatEvent` 에 Paper 와 같은 `@Warning` 을 달았다.

**아직 안 한 것**: ① `getWarningState` 의 원천이 bukkit.yml `settings.deprecated-verbose` 가 아니라 시스템 속성 `furnace.compat.deprecated-verbose`(없으면 default) — 운영자 옵션 키와 설정 가져오기는 후속. ② 그림자 노드를 리다이렉트 대상·자식으로 다시 올리는 길(`redirect(root.getChild("tp"))`)은 아직 `IllegalArgumentException` — API 가 서버 노드를 가리키는 말이 필요하다. ③ Bukkit 명령 지도에 보이기(`PluginVanillaCommandWrapper`). ④ `/reload` 가 Bukkit 플러그인 리로드일 때의 RELOAD 는 하지 않는다.

**12-15 갱신(3)**: 3단계 구현. Paper 1.21.1 `PaperPluginProviderFactory.build`·`BootstrapProviderStorage`·`PaperPluginParent.PaperServerPluginProvider`·`ReloadableServerResources.loadResources` 소스로 맞췄다.
- 서버↔호환 SPI(`PluginFormat`): `loaderLibraries`(클래스로더 만들기 전, 플러그인 jar 만 보이는 임시 로더에서 `PluginLoader.classloader` 를 돌려 더할 jar 를 받음), `bootstrapPlugins`(모든 로더가 선 뒤·플러그인 켜기 전, 주 스레드, 실패한 이름 돌려줌). 서버 `PluginBootstrapper.prepare/run` 이 부른다.
- 호환 `PluginBootstraps`: 부트스트랩 의존 순서(BEFORE=그쪽 먼저, AFTER=나중, 필수 의존은 부트스트래퍼가 있는 플러그인만 채움) 위상 정렬, 던지면 "Failed to run bootstrapper for … This plugin will not be loaded." 로 그 플러그인 제외(걸린 처리기는 거둠). `createPlugin(PluginProviderContext)` 는 `CompatFormat.create` 가 부른다. 부트스트랩 문맥은 끝나면 처리기 등록이 잠긴다.
- API: `PluginBootstrap`·`BootstrapContext`·`PluginProviderContext`·`PluginLoader`·`PluginClasspathBuilder`·`ClassPathLibrary`·`LibraryStore`·`LibraryLoadingException`·`JarLibrary`·`MavenLibraryResolver`, 그리고 `MavenLibraryResolver` 가 서명에 쓰는 `org.eclipse.aether` 의 `DefaultArtifact`·`Dependency`·`RemoteRepository`(좌표 읽기만 하는 얇은 형식).
- `LifecycleEvents.COMMANDS`: 부트스트랩 주인(`BootstrapContext`)도 건다. Paper 는 데이터 읽기 때 부르지만 Furnace 는 명령을 플러그인에 묶어 올리므로 플러그인을 켠 뒤 같은 자리(INITIAL, 데이터 팩 /reload 때 RELOAD)에서 부트스트랩 주인 → 일반 플러그인 순으로 부른다.
- 시험 `PaperBootstrapTest`: loader→bootstrap→createPlugin 순서·loader 가 더한 jar 가 플러그인에 보임·부트스트랩 주인 COMMANDS·던진 부트스트래퍼의 플러그인 제외.

**3단계에서 다른 점·남은 것**: ① Maven 저장소: 서버 해석기가 Central 을 먼저, 없으면 loader 가 `addRepository` 로 더한 저장소(http·https)를 차례로 시도한다(Paper 처럼 적힌 저장소 모두 허용 — 도미니코 결정 12-15). 더한 저장소에 .sha1 이 없으면 경고만. 라이브러리 받기는 `plugins.compat.libraries.declared`(기본 켜짐)를 따른다. ② `dependencies.bootstrap` 의 `joinClasspath` 는 읽지 않는다(Furnace 는 플러그인 로더끼리 이미 서로의 클래스를 찾는다). ③ 부트스트랩 주인의 COMMANDS 시점(위). ④ 순서 고리는 Paper 처럼 빼지 않고 읽은 순서로 돈다.

**12-15 갱신(4)**: 4단계 구현. Paper 1.21.1 `PaperTagListenerManager`·`TagLoader.loadAndBuild`·`TagManager.reload`·`PaperRegistryListenerManager.registerWithListeners/runFreezeListeners`·`WritableCraftRegistry`·`PaperEnchantmentRegistryEntry$PaperBuilder` 바이트코드로 시점·순서·예외 문구를 맞췄다.
- 서버↔호환 SPI `RegistryEditor`(`furnace-api`, `PluginFormat.registryEditor()`): 서버가 데이터를 읽을 때(시작 INITIAL, `/reload` RELOAD) 레지스트리마다 처리기가 있는지 묻고, 있으면 태그 풀기 전(`preFlatten`: 팩 태그 파일을 쌓은 직후)과 푼 뒤(`postFlatten`)에 끼어든다. 서버 쪽은 `TagLoader.load(…, editor, initial)`, `DynamicRegistries.load(…, editor)`.
- 마법부여: 항목마다 `enchantmentAdded`(바닐라·데이터 팩·플러그인 모두, 바꾼 정의는 효과(effects)를 그대로 두고 필드만 덮어 클라이언트에 데이터째 보낸다), 다 읽은 뒤 `enchantmentsFreeze`(플러그인이 항목을 더하고 더한 항목도 추가 사건을 받는다).
- 호환 계층: `RegistryKey`·`TypedKey`·`TagKey`·`Tag`·`RegistrySet`·`Reference`·`RegistryAccess`·`PaperRegistries`(표), `EnchantmentRegistryEntry`·`GameEventRegistryEntry`(+빌더), `RegistryEvents`·`RegistryEntryAddEvent`·`RegistryFreezeEvent`·`WritableRegistry`, `LifecycleEvents.TAGS`(`PreFlattenTagRegistrar`·`PostFlattenTagRegistrar`·`TagEntry`), `ItemType`·`BlockType`(키+`asMaterial()`), 키 상수 모음(`tools/compat/gen-paper-registry-keys.py` 가 만든다).
- 게임 이벤트: 호환 계층이 부트스트랩이 끝난 직후(Paper: 내장 레지스트리를 채울 때) 내장 항목마다 추가 사건 → 고정 사건을 직접 부른다. 더한 항목은 `GameEvent.registerPlugin` 으로 Bukkit 목록에만 들어간다.
- 시험: 서버 `RegistryEditorTest`(태그 전·후, 던지는 어댑터, 마법부여 수정·고정·중복), 호환 `PaperRegistryEventsTest`(실제 부트스트래퍼 jar 로 처리기 등록 → 순서·우선순위·키 거르개·예외 문구·게임 이벤트).
- 남은 틈·다르게 둔 곳: `docs/user-todo/entries/2026-12-15-paper-lifecycle-phase4.md`.
