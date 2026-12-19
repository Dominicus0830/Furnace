# NMS 명령 디스패처 shim (2026-12-19)

## 무엇이 막혀 있었나
- `MinecraftServer#getCommands()` 가 Paper 몸통(`resources.managers().getCommands()`)이라 던졌다. 그래서 함수 관리자 몸통(`ServerFunctionManager#getDispatcher·execute·executeTagFunctions·tick`),
  `CommandSourceStack#dispatcher`, `FunctionCallback`·`FunctionTagCallback`, 마법 효과 `RunFunction#apply`, `BaseCommandBlock#performCommand`,
  `ServerGamePacketListenerImpl#parseCommand·sendServerSuggestions`, `ChaseClient` 가 함께 막혔고, NMS 로 명령을 다는 플러그인
  (`((CraftServer) Bukkit.getServer()).getServer().getCommands().getDispatcher().register(…)`)은 바로 실패했다.

## Paper 정답(1.21.1 서버 jar, javap)
- 바닐라 디스패처 하나가 정답이다. Paper API 등록기(`PaperCommands`)의 디스패처는 `ApiMirrorRootNode` 로 그 바닐라 루트를 비춘다(플러그인 노드는 그대로, 나머지는 `ShadowBrigNode`).
- 플레이어 명령은 `ServerGamePacketListenerImpl.performUnsignedChatCommand → parseCommand → getCommands().performCommand` 로 바닐라 디스패처를 그대로 탄다.
  바닐라 명령에만 `minecraft.command.<이름>` 권한이 붙는다(`Commands` 생성자 `lambda$new$0`). 나중에 NMS 로 붙인 노드는 그 노드의 `requires` 만 본다.
- `ApiMirrorRootNode.unwrapNode`: `ShadowBrigNode` 는 감싼 바닐라 노드로 풀린다 — Paper API 로도 바닐라 명령으로 리다이렉트할 수 있다. 루트(`ApiMirrorRootNode`) 자체는 못 푼다("Unknown command node passed").
- `VanillaCommandWrapper.execute`: 권한 검사 → `getListener(sender)` → `performPrefixedCommand(출처, 이름+" "+인자, 친이름+…)`. `tabComplete`: 같은 줄을 `parse` → `getCompletionSuggestions(…).thenAccept` (기다리지 않음).
- `Commands#dispatchServerCommand`: '/' 떼기 → `ServerCommandEvent` → 취소 아니면 `split(" ")` 을 `" "` 로 다시 이어 `performPrefixedCommand`.
- 실행 중 Brigadier 는 Mojang `brigadier:1.3.10` 이 아니라 Paper 가 고친 판(`CommandNode#removeCommand`·`clearAll`·`unwrappedCached`)이다. Furnace 실행 때 brigadier 는
  Mojang 판이라 이 메서드들은 없다(플러그인이 부르면 링크 오류 — 이번 범위 밖).

## Furnace 구조
- 서버 명령 트리가 정답이다(Furnace 는 바닐라 디스패처를 따로 두지 않는다). NMS 디스패처는 Paper API 등록기와 같은 거울(`BrigadierCommands`)을
  `BrigadierCommands.nms(server)` 로 하나 더 만든 것이다 — 서버마다 하나(`NmsCommands.commands()`), 무효화되지 않는다.
  - 루트에 붙이기(`register`·`getRoot().addChild`) → 노드를 `CommandBuilder` 로 바꿔 `CommandRegistry#addRoot`(Brigadier 합치기 규칙). 주인은 스택에서 가장 가까운 플러그인.
  - `getRoot().getChild(이름)`·`getChildren()` → 이 디스패처로 붙인 노드는 그 객체, 나머지 서버 명령은 그림자 노드(`NmsShadowNode`):
    조건 = 서버 노드 `canUse`, 실행 = 그 줄을 서버가 실행, 자식 = 빈 목록(던지지 않음 — Paper 에서는 진짜 노드라 자식이 보인다), `addChild` = 서버 노드에 합치기.
  - 리다이렉트 대상이 그림자면 `CommandBuilder.serverCommand(이름)`, 루트면 `CommandBuilder.serverRoot()` — 서버가 그 노드에 그대로 잇는다(새 API, 리다이렉트 대상 전용 참조).
    Paper API 등록기도 그림자로의 리다이렉트가 이제 된다(Paper 와 같다). 루트로의 리다이렉트는 Paper API 쪽에서는 여전히 오류(Paper 와 같다).
  - `parse`·`execute`·`getCompletionSuggestions` 는 줄을 서버로(`Internals#parseCommand·executeCommand·suggestCommand`). 읽기 결과에는 첫 낱말 노드와 서버 오류(문구·커서)가 담긴다.
    `execute` 는 바닐라 디스패처처럼 큐 없이 그 자리에서 실행하고 결과 수를 돌려준다. 전역 스레드가 아니면 전역으로 넘겨 기다리고, region 스레드면 큐에 넣고 0(서로 기다림 방지 — `runFunction` 과 같은 규칙).
- `Commands` 는 손 조각(`src/shims/java/net/minecraft/commands/Commands.java`): `getDispatcher`, `performPrefixedCommand`(큐), `performCommand`(그 줄을 큐로 — 서버가 다시 읽는다),
  `dispatchServerCommand`(Paper 와 같은 이벤트), `sendCommands`(트리 다시 보내기). 나머지 정적 멤버(`literal`·`argument`·`validateParseResults` 등)는 Paper 몸통 복사.
  바닐라 생성자(새 바닐라 명령 디스패처)는 두지 않는다(복사 막힘 그대로 — 부르면 던진다).
- `VanillaCommandWrapper` 실행·자동완성·`getListener` 를 Paper 대로 채웠다.

## 의도한 차이
- NMS 로 붙인 명령은 붙인 플러그인을 끄면 같이 내려간다(Paper 는 남는다 — 남아도 꺼진 플러그인 명령이라 돌지 않고, PlugMan 식 다시 켜기 때 새 노드가 옛 노드와 합쳐지는 것을 막는다).
  스택에 플러그인이 없으면(플러그인 밖 코드) 붙이기는 `IllegalStateException`.
- 그림자 노드의 자식은 빈 목록이다(Paper 는 진짜 바닐라 노드의 자식). 서버 명령 안쪽 노드로 리다이렉트하는 플러그인은 아직 못 쓴다(루트 아래 명령과 루트 자체만).
- `performCommand(ParseResults, …)` 는 결과 안의 노드가 아니라 줄을 서버가 다시 읽는다(같은 트리·같은 출처라 결과는 같다).

## 남은 일
- **NMS 인자 값**: NMS 인자 형(`EntityArgument` 등)으로 만든 노드는 클라이언트 모양은 바닐라 그대로지만 문맥 값은 Furnace API 값이라
  `EntityArgument.getPlayers(ctx, …)` 같은 NMS 도우미가 형 변환에서 실패한다. 전체 껍데기 조사(12-19): `EntityArgument`·`GameProfileArgument`·`MessageArgument`·`DimensionArgument` 의
  `parse` 가 아직 껍데기(던짐), `ComponentArgument.parse` 는 `Message` 형 변환 실패, `BlockPosArgument`·`Vec3Argument`·`ResourceLocationArgument`·`GameModeArgument` 는 진짜 값을 낸다.
  다음 단계 = 값 층(NMS `EntitySelector`·`Coordinates`·`GameProfileArgument$Result` 를 서버 값 위에 세우기) 뒤에 NMS 노드를 NMS 형 그대로 읽게 바꾸기.
- Paper 가 고친 brigadier 메서드(`removeCommand` 등)를 쓰는 플러그인.

## NMS 인자 값 2편 (2026-12-19)
- `Component` 가 바닐라처럼 brigadier `Message` 를 구현한다(user-todo component-brigadier-message, 코디네이터 확정 A→B). `com.mojang.brigadier.Message`(메서드 하나)는
  호환 jar 에 늘 싣는다 — brigadier 를 안 붙인 서버에서도 `Component` 가 올라간다. 이것 없이는 Paper 몸통의 바닐라 인자 클래스(오류 상수 `SimpleCommandExceptionType(Component…)`,
  `TimeArgument`·`ComponentArgument`)가 형 오류로 실패했다.
- 엔티티 선택자: `EntityArgument`·`EntitySelector` 손 조각. 읽기는 서버 선택자 읽개(인자 판대로 검사 → 오류·커서 바닐라와 같음), 고르기는 같은 글자를 여럿 고르는 판으로 다시 읽은
  서버 선택자(`NmsSelectors`). 하나만·플레이어만 오류는 바닐라 `find*` 그대로. 꺼내기(`getPlayers` 등)·오류 상수는 Paper 몸통. 고른 엔티티는 Bukkit 엔티티의 NMS 손잡이.
  `getMaxResults` 는 @p·@r·@s·이름·UUID=1, 그 밖은 limit 옵션(없으면 무한) — 정렬·조건 필드는 들고만 있다(서버가 고른다). `EntitySelectorParser` 가 직접 만든 선택자는 고르기가 아직 안 된다.
- NMS 노드의 값: `NativeArgumentTypes.readsNmsValue` 목록(엔티티·좌표·색·점수판 칸·리소스 이름·범위·게임 모드·높이 지도·UUID·점수 기준)은 노드 값이 그 형이 손수 읽은 NMS 값,
  클라이언트 형·자동완성은 서버의 같은 바닐라 형. 나머지는 Furnace 값(아래 실측).
- 실측(전체 껍데기, 형마다 parse): 됨 — 엔티티(손 조각)·좌표·색·점수판 칸·리소스 이름·범위·게임 모드·높이 지도·UUID·점수 기준. 안 됨 — `GameProfileArgument`·`MessageArgument`
  (parse 가 `EntitySelectorParser#parse` 에 막힘), `DimensionArgument`·`EntityAnchorArgument`(옛 손 조각이 던짐), `StyleArgument`(껍데기), `TimeArgument`(단위 표 정적 초기화가 빠져 "Invalid unit"),
  `ComponentArgument`·블록·아이템 인자(등록 조회 `CommandBuildContext`/`HolderLookup.Provider` 필요).


## NMS 인자 값 3편 (2026-12-19)
- 조사(전체 껍데기에서 형마다 parse + Paper 꺼내기): 문자 덩어리·블록 상태는 이미 됨. 막힌 까닭은 넷 — 선택자 읽개(`EntitySelectorParser#parse` ← 옵션 표 비어 있음),
  옛 손 조각이 던짐(차원·시선 기준), 몸통 복사가 정적 초기화의 표 채우기(put)를 안 옮김(시간 단위 표), 손 `Style` 이 Furnace 값이라 Paper Style 코덱 없음.
- `EntitySelectorParser` 손 조각: 필드는 Paper 와 같게 전부(손 클래스엔 Paper 필드가 안 온다 — 게터·세터 몸통 복사용), `parse(Z)` 만 손. 앞머리 오류(@ 허락·빠진 종류·
  모르는 종류 a·e·n·p·r·s 밖)는 Paper 정적 상수를 이름으로 읽어 같은 객체로 던진다 — `MessageArgument.parseText` 가 `e.getType()` 이 그 두 상수인지로 "a@b" 같은 글을
  건너뛴다. 나머지는 서버 선택자 읽개(`NmsSelectors.parse`). Paper 대로 허락은 allowSelectors 만, 권한 넘기기면 usesSelector 거짓(실행 때 선택자 권한 안 봄).
- 시간: 단위 표·보기 목록·parse 를 손 조각에(오류 상수는 이름으로). 시선 기준: `Anchor.getByName`·parse. 차원: `ResourceLocation.read`. 글자 모양: 서버 style 읽개 →
  `Style.fromFurnace`. `Component.translatableEscape`(바닐라 정적) 추가, `TagParser.readValue`(+`Snbt.readValue`) 추가 — 아이템 인자의 부품 값·NBT 인자 몸통 복사가 기다리던 것.
- 아이템 인자는 이제 ItemParser 가 돌지만 `ItemStack.get(DataComponentType container)` 에서 막힘(shim 부품 값 변환 없음). 블록·아이템 조건은 옛 손 조각이 던진다. 다음 묶음.
- 시험: `NmsCommandsShellTest.paperArgumentHelpersReadTheRemainingVanillaArguments`(전체 껍데기), `NmsCommandDispatcherTest.nmsDimensionAndTimeArgumentsCarryVanillaValues`.
  메시지의 선택자는 플레이어 표시 이름을 주인 스레드에서 읽어, 시험은 다른 스레드에서 부르고 `server.tick` 을 돌린다.
