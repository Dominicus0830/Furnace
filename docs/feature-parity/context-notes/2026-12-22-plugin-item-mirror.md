# AxGraves·VeinMiner 호환 (2026-12-22)

- 인벤토리에서 꺼낸 아이템은 `CraftItemStack` 거울이다. `handle` 은 칸이 바뀌면 다음 Bukkit 호출 때 다시 맞춘다(Paper 는 같은 객체라 즉시). `asBukkitCopy` 는 Paper 처럼 평범한 `ItemStack`.
- 부트스트랩이 있는 플러그인은 COMMANDS 이벤트가 두 번 불려 등록기를 다시 유효하게 해야 한다(`CompatFormat#fireCommandsEvent`).
- `Packet` 손 인터페이스에 `default type()` 을 두면 껍데기 병합이 패킷 클래스의 `type()` 채움 201개를 건너뛰어 `FillParityTest` 하한에 걸린다. 두지 않는다.
- 남음: AxGraves 무덤 우클릭 회수는 NMS `GameProtocols` 코덱으로 패킷을 바이트로 바꾸는 기능(ProtocolLib 다리 3단계)이 없어 안 된다.
