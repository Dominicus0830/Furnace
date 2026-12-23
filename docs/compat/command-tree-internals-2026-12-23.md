# 명령 트리의 안쪽 설계 (2026-12-23)

대상: 분류표 묶음 F(11) · D(4). 모두 15개다. `NmsCommands` 거울 디스패처(플러그인이 붙인 명령이 서버 트리로 올라감)는 그대로 둔다.

## 1. 뿌리: Paper 가 Brigadier 에 더한 멤버

지금은 `BrigadierPatch` 가 `CommandNode#removeCommand` 하나만 진짜 Brigadier 클래스에 넣는다. Paper 1.21.1 은 더 있다. 아래만 넣으면 F 의 대부분이 풀린다.

| 클래스 | 멤버 | 쓰는 곳 |
|---|---|---|
| `CommandNode` | `public CommandNode<CommandSourceStack> clientNode` | `fillUsableCommands`: 클라이언트에 대신 보여 줄 노드 |
| `ArgumentBuilder` | `static Predicate<S> defaultRequirement()` | `Commands` 생성자: 기본 조건인 노드 고르기 |

- 넣는 곳은 같은 `BrigadierPatch`(클래스를 정의할 때 바이트를 고침). 지금 구조는 메서드 하나 전용이므로 "클래스 이름 → 더할 멤버" 표로 바꾼다. 이미 있으면 건너뛰는 검사는 멤버마다 둔다
  (Paper 가 고친 Brigadier 를 들고 온 환경에서도 돌아야 한다).
- `clientNode` 의 형은 Paper 와 똑같이 `CommandNode` 로 둔다. 서술자가 다르면 플러그인의 `getfield` 가 못 찾는다.
- `defaultRequirement` 를 넣으면 `ArgumentBuilder.requirement` 의 첫 값도 그것이어야 한다(Paper 는 같은 객체인지로 견준다). 생성자의 초깃값 람다를 바꿔야 하므로 **ASM 으로 `<init>` 을 고친다.**
  어려우면 생성자는 두고 `defaultRequirement()` 가 새로 만든 `LiteralArgumentBuilder` 의 조건을 돌려주게 하지 말 것 — 람다가 캡처 없는 것이라 같은 객체로 보이지만 JVM 이 보장하지 않는다.
- `CommandNode.requirement` 는 비공개 필드인데 `Commands` 생성자의 람다가 고친다. 껍데기에는 같은 둥지 표시가 없어 막힌다. 필드의 접근을 풀어 주는 것(Paper 의 접근 변경 목록과 같은 일)으로 푼다.
- 컴파일할 때의 Brigadier 에는 이 멤버가 없다. 생성기의 "빠진 멤버" 검사가 쓰는 목록에도 더해야 던짐 수가 줄어든다. `removeCommand` 를 `runSync` 가 부르는데도 "빠진 멤버"로 세어지는 것이
  이 목록에 없어서다. **목록을 먼저 고치고 다시 재면 `runSync` 가 바로 풀리는지** 보는 것이 첫 일이다.

## 2. `Commands` 의 비공개 메서드 넷

서버에는 이미 같은 일을 하는 길이 있다(`sendCommands` → `updateCommands`, 비동기 이벤트 포함). 비공개 메서드는 Paper 몸통으로 풀어도 안전하다. 읽기만 하고 마지막에 패킷 하나를 보낸다.

- `fillUsableCommands`: 1장 + `SpigotConfig.sendNamespaced`. 필드는 서버의 `commands.send-namespaced` 를 비춘다. 정적 필드이므로 `SpigotConfig` 를 읽어 들일 때 값을 넣고 `/reload` 때 다시 넣는다.
  트리는 거울 디스패처의 그림자 노드라 `canUse` 가 서버의 조건을 묻는다. 구현할 때 그림자 노드가 인자 노드까지 가지는지 확인한다. 루트만 있으면 결과가 짧다. 그 경우 그림자의
  자식을 처음 물을 때 만들도록 고친다.
- `finishParsing`: `SpigotConfig.unknownCommandMessage` 를 비춘다. 서버 설정에 같은 문구가 있으면 그 값, 없으면 Paper 기본 문구.
- `sendAsync`·`runSync`: 위가 되면 풀린다. `runSync` 는 `PlayerCommandSendEvent` 를 부르고 패킷을 보낸다. Paper 는 주 스레드에서 돈다. `MinecraftServer#execute` 가 그 일을 넘기므로 그대로 된다.
  마지막 `ClientboundCommandsPacket(RootCommandNode)` 생성자가 진짜 트리를 부호화하는지 실제로 불러 확인한다. `ClientTreeBridge` 가 노드 짝을 잃으면 인자 형이 기본 형으로 바뀐다.

## 3. `Commands` 생성자와 `validate`

바닐라 명령을 **새 디스패처에 다시 등록**하는 일이다. 지금 이 생성자를 두지 않는 까닭은 "서버 트리 밖의 두 번째 디스패처"이기 때문이었다. 그래도 만들 수 있다.

- 새 디스패처는 서버 트리에 이어지지 않는다. Paper 에서도 `MinecraftServer.getCommands()` 에 넣기 전까지는 그렇다. 플러그인이 하는 일은 대개 "원래 바닐라 명령 노드를 꺼내 오기"다.
- 몸통은 `XxxCommand.register(dispatcher)` 를 순서대로 부른다. 대부분 이미 풀려 있다. 남은 `register` 는 3·4장과 프로파일러 설계에서 푼다. **하나라도 던지면 생성자 전체가 던지므로** 이것은 맨 마지막이다.
- 만들어진 명령을 실행하면 Paper 명령 몸통이 shim 세계에서 돈다. 서버 명령과 다른 길이므로 결과가 같다고 보장하지 못한다. **추천: 서버에 같은 이름이 있는 리터럴은 실행을 서버 줄 실행(`performLine`)으로 보낸다.**
  트리 모양과 조건은 바닐라, 실행은 서버라 결과가 같다. `NmsCommands` 의 그림자 노드가 이미 하는 방식이다.
- 생성자의 `CommandSelection` 이 고르는 것(전용 서버만의 명령)은 Paper 그대로.
- `validate()`: 레지스트리를 새로 만들어 디스패처를 짓고 인자 형 등록을 확인한다. 개발용이다. `VanillaRegistries.createLookup()` 이 레코드 `DimensionType` 에 걸린다. 월드 생성 자료 전부를 코드로
  다시 만드는 일이라 값이 없다. **하지 않는다.** 대신 손으로, 서버의 지금 레지스트리로 생성자를 돌리고 같은 검사를 한다. 결과(문제가 없으면 조용히 끝남)는 같다.

## 4. 예약 함수 `ScheduleCommand` 셋

- 뿌리는 `PrimaryLevelData.scheduledEvents` (`TimerQueue`). 서버에는 `ServerCore.scheduledEvents` 가 있다.
- `getScheduledEvents()` 는 서버 큐를 비추는 `TimerQueue` 를 준다. `TimerQueue` 는 이미 `ref` 틀에 올라 있다(`level-ticks.spec`). 거기에 `schedule(이름, 때, 콜백)` `remove(이름)` `getEventsIds()` 를 잇는다.
- 콜백은 형이 둘이다: `FunctionCallback` 과 `FunctionTagCallback`. 이 둘은 서버의 함수·태그 예약으로 바꾼다. **플러그인이 만든 다른 콜백**은 서버 큐에 "호환 콜백" 항목으로 넣고, 때가 되면 전역 스레드에서
  `handle(server, queue, time)` 을 부른다. 저장은 하지 않는다(바닐라도 등록되지 않은 콜백 형은 저장할 때 던진다. 여기서는 저장에서 빼고 한 번 경고한다).
- 같은 때의 순서는 넣은 차례(`UnsignedLong` 번호)다. 서버 큐가 같은 규칙인지 확인한다.
- 스레드: 서버 큐는 전역 스레드의 것이다. 다른 스레드에서 부르면 넘겨 기다린다.
- `ScheduleCommand.<clinit>` 의 셋째 값은 자동완성 제공자다. 큐가 되면 풀린다.

## 5. 작은 것

- `EntitySelector.type` 필드: 이미 `EntityTypeTest` 가 있으니 서버 선택자의 형 조건을 비춘다. 조건이 없으면 `ANY_TYPE`. `addEntities` 는 그러면 Paper 몸통이 풀리고, 엔티티 찾기는 이미 이어진 `ServerLevel#getEntities` 로 간다.
- `CommandSource#getBukkitSender` 는 **Paper 에서도 추상**이다. 손 shim 에 추상으로 선언한다(패킷 설계 1장과 같은 문제). 구현하는 shim(`ServerPlayer`, `MinecraftServer`, `RconConsoleSource`, 명령 블록)이 모두 가졌는지 본다.
- `CommandSource$1`(NULL 출처): `NullCommandSender` 의 정적 초기화가 던진다. 권한 없는 빈 명령자다. 호환 모듈에 진짜 클래스로 쓴다: 이름은 빈 글, 메시지는 버림, 권한은 `PermissibleBase` 하나.

## 6. 서명 채팅 인자를 쓰는 등록 넷 (묶음 D)

`EmoteCommands` `MsgCommand` `SayCommand` `TeamMsgCommand` 의 `register`. 뿌리는 `MessageArgument.resolveChatMessage` 하나다.

- Paper: 명령 출처의 서명 문맥(`CommandSigningContext`)에서 그 인자의 서명된 메시지를 꺼내고, 글 거르기와 `ChatDecorator` 를 거친 뒤 `출처의 채팅 사슬(TaskChainer)` 에 이어 붙여 콜백을 부른다.
- 앞 설계에서 `PlayerChatMessage`·`SignedMessageChain`·`FutureChain` 은 끝났다. 남은 것은 `CommandSourceStack` 의 `getSigningContext()` 와 `getChatMessageChainer()` 다.
  - 서버의 명령 출처에 서명 문맥이 있으면(플레이어가 친 `/msg` 등) 그것을 비춘 `SignedArguments` 를, 없으면 `ANONYMOUS` 를 준다.
  - `getChatMessageChainer()` 는 그 플레이어의 `FutureChain`, 플레이어가 아니면 `TaskChainer.immediate(server)`.
- 콜백은 Paper 처럼 **그 사슬의 실행기**에서 돈다. 그 플레이어의 지역 스레드다. 명령이 끝난 뒤 늦게 불릴 수 있는 것도 Paper 와 같다.
- 등록 넷은 그러면 `register` 가 부르는 람다까지 풀린다. 3장의 "실행은 서버 줄 실행으로" 를 넣으면 이 길은 플러그인이 `register` 를 직접 부른 자기 디스패처에서만 쓰인다.

## 7. 차례

1장의 목록 고치기(다시 재기) → 5장 → 2장 → 4장 → 6장 → 3장. 앞의 셋은 한 PR.
