# 패킷 직렬화·글 코덱·청크 바이트의 안쪽 설계 (2026-12-23)

대상: 분류표 묶음 I(12) · G(7) · H(4) · J(5). 모두 28개다. 대부분 서버를 고치지 않고 값과 모양만 채우면 된다.

## 1. 먼저 할 것: 원래 추상인 메서드 (7개, 가장 쉬움)

`PackResources` 다섯과 `BundlerInfo` 둘은 **Paper 에서도 몸통이 없는 추상 메서드**다(바이트코드로 확인). 손 shim 이 선언하지 않아서 생성기가 던지는 기본 메서드로 채웠고,
그래서 던지는 것으로 세어졌다. 손 shim 에 추상으로 선언하면 된다. 대신 구현하는 shim 클래스가 모두 그 메서드를 가져야 한다.

- `PackResources`: `getRootResource(String...)` `getResource` `listResources` `getNamespaces` `getMetadataSection`.
  - 폴더 팩(`PathPackResources`)은 Paper 몸통이 있다.
  - 서버가 켠 팩을 답하는 `NmsPackRepository.Opened` 에 다섯 개를 구현한다. 서버의 팩 읽기(폴더·압축 파일)에 파일 하나 읽기와 이름공간 목록이 있는지 먼저 찾고, 없으면
    `Internals` 에 읽기 전용 다리 하나(`packFile(팩 이름, 경로)`, `packFiles(팩 이름, 앞부분)`)를 더한다.
  - 내용은 파일이 아니라 **켜질 때 읽은 것**이 정답이지만, 바닐라의 폴더 팩은 부를 때마다 파일을 읽는다. 그래서 여기서도 부를 때 파일을 읽는다. 경로는 정규화한 뒤 팩 폴더 밖이면 null.
  - 내장 바닐라 팩은 원본 자료를 배포하지 않으므로 이름공간은 `minecraft`, 파일은 null(없음)이다. **Paper 와 다르며** `docs/api/compat-paper.md` 에 적는다.
- `BundlerInfo`: `unbundlePacket` `startPacketBundling` 을 추상으로 하고 `None` 에 구현한다(그대로 넘김 / null). `createForPacket` 과 안쪽 클래스 `$1`·`$1$1` 의 Paper 몸통이 풀리는지 다시 잰다.

이 방법은 `AdvancementCommands$Action` 의 추상 메서드와 같은 종류의 문제다(발전 과제 설계 5장). 인터페이스는 손 shim 으로, enum 은 생성기로 고친다.

## 2. `PacketUtils` 와 처리 스레드 (4 + `handleCustomPayload` 1)

Paper `ensureRunningOnSameThread(packet, listener, 실행기)`: 실행기의 스레드면 그대로 돌아오고, 아니면 "처리하기"를 실행기에 넘긴 뒤 `RunningOnDifferentThreadException` 을 던져
지금 처리를 멈춘다.

Furnace 의 문제: **"그 스레드"가 하나가 아니다.** 월드 실행기의 스레드는 그 플레이어의 지역 스레드다.

- `ServerLevel` 을 받는 형태: Paper 는 `level.getServer()` 로 간다. 손 shim 은 `listener` 가 `ServerGamePacketListenerImpl` 이면 **그 플레이어의 지역 스레드**를 기준으로 삼는다.
  이미 그 스레드(`Furnace 의 소유 검사`)면 돌아오고, 아니면 그 플레이어의 스케줄러에 넘긴다. 플레이어가 떠났으면 넘긴 일은 버려진다(Paper 도 `processedDisconnect` 면 버린다).
- `BlockableEventLoop` 를 받는 형태: `MinecraftServer` 면 `listener` 를 보고 위와 같이 한다. 플러그인이 만든 다른 실행기면 `isSameThread()`·`executeIfPossible` 을 그대로 쓴다.
- 지금 `BlockableEventLoop#execute` 는 주 스레드에서 불러도 뒤로 미룬다(PR 1504 에 적힌 차이). 여기서는 `isSameThread` 를 먼저 보므로 영향이 없다.
- 넘긴 일이 하는 것은 Paper 순서 그대로: `packetProcessing` 에 넣고 → 끊겼으면 세기만 → `shouldHandleMessage` 면 `handle` → `RunningOnDifferentThreadException` 이 아닌 예외는
  메모리 부족이면 다시 던지고 아니면 `onPacketError` → 수를 늘리고 `packetProcessing` 에서 뺀다. 마지막 둘은 `finally` 다.
- **Paper 와 다른 점:** Paper 의 `packetProcessing` 은 스택처럼 맨 위를 뺀다. 한 스레드만 넣고 빼기 때문에 맞는다. 지역이 여럿이면 남의 것을 뺄 수 있으므로 넣은 것을 `removeFirstOccurrence` 로 뺀다.
- `getCurrentPacketProcessors` 는 이 줄의 사본, `getTotalProcessedPackets` 는 센 수다. **서버가 스스로 처리한 패킷도 세어야** 뜻이 있다. 서버에 `LongAdder` 하나를 두고 플레이 패킷
  처리마다 늘린다. 값은 `long` 이므로 `AtomicLong` 필드가 아니라 메서드로 잇는다. 필드 `totalMainThreadPacketsProcessed` 는 플러그인이 쓸 까닭이 없어 자리만 둔다.
- `packetProcessing` 에는 플러그인이 넘긴 것만 있다. 서버가 처리 중인 연결까지 넣으려면 패킷마다 동시 줄을 두 번 건드려야 해서 넣지 않는다. 이 값은 감시 장치의 충돌 보고서용이다.
- `handleCustomPayload`: 위가 되면 풀린다. `addChannel`·`removeChannel` 은 이미 있다. 실제로 불러 보는 시험을 넣는다.

## 3. `ClientboundPlayerInfoUpdatePacket` 과 enum 생성자 (4)

- 비공개 생성자 `(RegistryFriendlyByteBuf)` 와 `write` 를 손 shim 에 Paper 모양으로 넣는다. 동작마다 읽기·쓰기 함수가 있는 enum `Action` 의 생성자
  `(Reader, Writer)` 도 넣고, 상수 여섯에 진짜 함수를 준다: `ADD_PLAYER` `INITIALIZE_CHAT` `UPDATE_GAME_MODE` `UPDATE_LISTED` `UPDATE_LATENCY` `UPDATE_DISPLAY_NAME`.
- 순서는 이 enum 의 순서이고 집합은 비트 여섯(`writeEnumSet`)이다. `STREAM_CODEC` 은 지금 서버의 부호기로 간다. **둘이 같은 바이트를 내는지** 모든 동작 조합(64개)으로 견준다.
- `ServerboundInteractPacket$ActionType` 의 생성자는 읽기 함수 하나를 받는다. 상수 셋(때리기·상호작용·자리 있는 상호작용)에 진짜 읽기를 준다.
- enum 상수의 함수는 이름 있는 static 메서드의 참조로 쓴다. 이름 없는 클래스는 서명 관문에 걸린다.
- `ServerboundInteractPacket#getTarget`: `ServerLevel#getEntityOrPart` 가 막는다. 엔더 드래곤의 조각 표 `dragonParts` 가 필요하다. 서버 드래곤의 조각 번호(본체 번호 + 1..8)로
  조각을 찾는 손 메서드를 `ServerLevel` 에 넣는다. `dragonParts` 필드 자체는 부를 때마다 만든 바꿀 수 없는 사본으로 준다.

## 4. 글 코덱 (7)

- `TranslatableContents`: 필드 `decomposedWith`(volatile 아님, Paper 그대로)와 `decomposedParts` 를 더하면 `decompose` 와 `visit` 의 Paper 몸통이 풀린다. 이 객체는 여러 지역이 함께 읽을 수 있다.
  Paper 는 `decomposedWith` 를 먼저 쓰고 `decomposedParts` 를 나중에 쓰므로 **다른 스레드가 빈 목록을 볼 수 있다.** 손으로 쓴다: 조각을 다 만든 뒤 조각 → 언어 순서로 쓰고, 둘을
  불변 기록 하나로 묶어 한 번에 바꾼다. 필드 둘은 모양 때문에 남기되 함께 갱신한다. 결과는 같다.
- `ComponentSerialization.createCodec` 둘: 지금 `CODEC` 은 Furnace 의 JSON 읽기·쓰기를 쓴다. `createCodec` 은 Paper 의 조립(내용 형 고르기 + 자식 + 모양, 문자열이나 목록도 받음)이다.
  내용 형 여섯의 `CODEC` 과 `Style$Serializer.MAP_CODEC` 이 있어야 한다.
  - 막는 뿌리는 `Style$Serializer` 의 정적 값 하나다(`StyledFormat$1` 둘도 같은 까닭). `Style$Serializer.MAP_CODEC` 을 손으로 만든다: 색·굵게·기울임·밑줄·취소선·흐림·누르기·올리기·끼워 넣기·글꼴
    열 칸의 `RecordCodecBuilder`. 칸 이름과 선택 여부는 바닐라 1.21.1 JSON 그대로.
  - `Style` 의 비공개 생성자와 `create` 는 월드·청크 스레드 몫으로 적혀 있다. **시작 전에 그 스레드의 PR 이 들어왔는지 본다.** 겹치면 그쪽 것을 쓴다.
  - `CODEC` 상수는 바꾸지 않는다. 지금 것이 서버와 같은 결과를 내며 빠르다. `createCodec(자식 코덱)` 으로 만든 것과 `CODEC` 의 결과가 같은지 글 표본으로 견준다.
- `ComponentSerialization$3#encode`: `PaperAdventure.hasAnyTranslations()` 가 던진다. Paper 는 전역 번역기에 등록된 번역이 하나라도 있는지 본다. adventure 의 `GlobalTranslator` 를 그대로 보면 된다.

## 5. 청크 바이트 (4)

막는 것은 `ChunkPacketInfo` 하나다. 배열 다섯 개와 읽기·쓰기 메서드뿐인 값 클래스이므로 호환 모듈에 진짜 클래스로 쓴다(`com.destroystokyo.paper.antixray`, 서버로 이을 것 없음).
단원 수는 `chunk.getSectionsCount()` 다.

- 그다음 막는 것은 `LevelChunkSection#write(buf, info, 바닥 단원 번호)` 와 `PalettedContainer#write(buf, info, 단원 번호)` 다. 둘은 **서버 부호기의 바이트**를 써야 한다.
  서버에 단원 하나를 버퍼에 쓰는 함수가 있으므로 그것으로 보낸다. 팔레트를 다시 고르면 바이트가 달라질 수 있다.
- `info` 가 있으면 `setBits`·`setPalette`·`setIndex`·`setPresetValues` 를 채워야 한다. 광물 숨기기 플러그인이 이 값으로 바이트를 고친다. `setIndex` 는 자료 배열이 시작하는 버퍼 자리다.
  Paper 와 같은 자리인지 시험으로 확인한다: `info` 의 자리에서 읽은 칸 번호로 되찾은 블록이 청크의 블록과 같아야 한다.
- 생성자는 높이 지도(클라이언트로 보내는 둘), 바이트, 블록 엔티티 자료를 만든다. `calculateChunkSize` 로 잰 크기와 쓴 크기가 다르면 버퍼에서 예외가 난다. 크기도 서버 함수로 잰다.
- `TE_LIMIT`(기본 750)을 넘는 블록 엔티티는 따로 보내는 목록(`extraPackets`)에 간다. 서버의 청크 패킷도 같은 규칙인지 본다.
- **스레드:** 청크는 그 지역 스레드에서 읽는다. 비동기로 부르는 플러그인이 있으므로 이미 있는 `LevelChunk` 보기의 읽기 규칙(잠금 없는 읽기인지, 넘겨 기다리는지)을 따른다. 단원 하나 안에서는
  팔레트와 자료 배열을 한 번에 읽어야 한다. 단원을 읽는 중에 팔레트가 커지면 깨진 바이트가 나간다. 서버의 단원 사본 뜨기를 쓴다.

## 6. 차례와 시험

1장 → 3장 → 5장 → 2장 → 4장. 각 장이 PR 하나로 알맞다(1·3장은 합쳐도 된다).

모든 직렬화 시험은 두 방향이다: shim 이 쓴 바이트 = 서버가 쓴 바이트, 서버가 쓴 바이트를 shim 이 읽어 같은 값.
