# 채팅 꾸밈·창의 기억·태그 읽기·연결 대기열 뿌리에서 배운 것 (chat-slots-tags) — 2026-12-22

- **접속자의 인벤토리 창은 `mirror` 가 null 이다.** `InventoryMenu` 는 서버 끈을 하위 클래스에서 따로 쥔다. 그래서 상위 `AbstractContainerMenu` 의 `furnaceServerWindow()` 가 거짓이 되어 `broadcastChanges`·`sendAllDataToRemote`·`broadcastFullState` 가 조용히 지나갔다. 서버 창인지는 `furnacePortPlayer() != null` 로 묻는다(하위 클래스가 재정의한다).
- **안쪽 객체의 생성자가 막히면 그 형을 검사하는 몸통도 함께 막힌다.** `Connection$PacketSendAction` 생성자는 람다로 `sendPacket` 을 부른다. `sendPacket` 하나를 손으로 두니 `runOnceConnected`·`processQueue`·`clearPacketQueue` 가 모두 살아났다.
- **`RegistryDataLoader.load` 는 살리지 않았다.** Paper 는 새로 읽은 등록표를 `PaperRegistryAccess` 에 넣어 API 등록표를 바꿔치기한다. 플러그인이 시험 삼아 읽기만 해도 서버 값이 바뀌는 길이라 그대로 던진다. 태그 읽기(`TagLoader`)는 그런 부작용이 없어 살아 있다.
- **월드 폴더 잠금(`LevelStorageAccess.lock`)도 채우지 않았다.** 여덟 개가 풀리지만 그중 `saveDataTag`·`deleteLevel` 은 서버가 쥔 월드의 파일을 직접 고친다.
- **바닐라 등록표의 자리표(`Holder.Reference`)는 얼리기 전에는 값이 없다.** 넣자마자 `value()` 를 부르면 Paper 도 던진다. 시험에서는 키를 견준다.
- **`flushQueue` 는 주 스레드 밖에서 거짓을 준다**(Paper 그대로). 빈 대기열인지는 `processQueue` 로 확인한다.
