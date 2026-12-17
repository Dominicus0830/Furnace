# Paper·Craft 도우미 shim 뿌리 2차 (2026-12-17)

- io.papermc·org.bukkit.craftbukkit 클래스는 몸통 복사 범위 밖이라, 손 클래스가 없으면 껍데기 전체가 던지고 손 클래스에 없는 멤버도 던진다. 해법은 Paper 바이트코드(javap -c)대로 손 클래스에 멤버를 더하는 것.
- 이번 묶음 1: `CraftBlockStates.getBlockState(…, BlockState, CompoundTag)` 계열 6개(놓이지 않은 상태 + 블록 엔티티 NBT 사본), `CraftRemoteConsoleCommandSender(RconConsoleSource)`·`getListener`(Furnace 발신자 없이 Paper 처럼 listener 로 보냄), `PaperAdventure.WRAPPER_AWARE_SERIALIZER` + 손 `AdventureComponent`(Paper 바이트코드 그대로, deepConverted).
- 시험: `PaperHelperShellTest`(전체 껍데기 로더, `AdventureComponent` 는 클래스 초기화가 던지지 않는지까지 본다).
- 함정: 손 클래스가 없는 io.papermc 클래스는 `Class.forName` 만으로도 `<clinit>` 에서 던진다(NmsShell.unsupportedClass). 컴파일 틀이 없으면 시험은 리플렉션으로 부른다.
- 보류: `StackedContentsExtraMap`(Recipe·StackedContents·ItemStackLinkedSet·fastutil 형식까지 한꺼번에 필요), `CraftMerchantRecipe`·`CraftBlockInventoryHolder`(NMS MerchantOffer·Container → Furnace 인벤토리 다리 필요).
