# 명령 트리 안쪽 (2026-12-23, 설계 1·2·5장)

- Paper 가 Brigadier 에 더한 멤버는 두 곳에 같이 적어야 한다: 실행 때의 `BrigadierPatch` 와 생성기의 `BodyCopies.paperBrigadier`(바닐라 jar 에는 없어 "빠진 멤버"로 센다). 시험용 로더도 `CommandNode` 에 패치를 넣어야 한다(`NmsCommandsShellTest.Patched`).
- `Commands#sendAsync`·`runSync`: 거울 디스패처의 그림자 노드는 뿌리뿐이라 Paper 몸통으로는 인자 없는 트리가 나가고, Brigadier 트리를 패킷으로 바꾸는 길도 없다. 그래서 서버의 `updateCommands`(같은 이벤트)를 탄다. `runSync` 에 넘긴 `root` 는 쓰지 않는다.
- `CommandSource#getBukkitSender` 는 Paper 에서 추상이지만 여기서는 default 다. 추상으로 두면 엔티티 shim 200여 개가 컴파일에서 걸린다.
- `EntitySelector#addEntities` 는 손 몸통(Paper 의 월드 전체 훑기는 청크 시스템 `EntityLookup` 이라 막힘). 종류 조건은 서버 선택자의 `onlyType()` 에서 온다.
- 남음: `requirement`·`defaultRequirement`(생성자와 함께), 3장(생성자·validate), 4장(예약 함수), 6장(서명 채팅 등록).
