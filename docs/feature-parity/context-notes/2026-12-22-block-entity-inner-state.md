# 블록 엔티티 안쪽 상태 잇기에서 나온 함정 — 2026-12-22

- **`Items.X` 상수가 공기로 굳던 버그.** 아이템 레지스트리를 처음 채우는 도중 `HoeItem.<clinit>` 이 `Items.<clinit>` 을 부르면, 아직 안 들어간 아이템 511개(나무 괭이 뒤 전부)가 `Items.BREAD == AIR` 로 끝까지 굳었다. 플러그인이 `Items` 보다 레지스트리(예: `ItemStack.parse`)를 먼저 쓰면 났다. `NmsItems.get` 이 서버 목록에 있는 이름은 `Item.byKey` 객체로 돌려주고, `Item.byKey` 는 다시 불려도 되게 `computeIfAbsent` 를 뺐다. `BlockEntityStateShellTest` 가 지킨다.
- **장식 단지의 흔들린 시각.** 바닐라 `DecoratedPotBlockEntity.triggerEvent` 는 서버에서도 `wobbleStartedAtTick` 을 적는다. 우리 서버는 블록 이벤트만 보내고 값을 안 적었다. `BlockEntity.triggerEvent(BlockLevel, …)` 를 두어 맞췄다.
- **월드 밖 블록 엔티티.** 저장되는 값은 저장 꼴의 같은 칸, 저장 안 되는 값은 그 객체에 딸린 값이다(`NmsDetachedFields` 표). 새 `=> server` 줄을 더하면 이 표에도 한 줄 더해야 월드 밖 `loadAdditional` 이 산다.
- **마법 부여대.** 서버에 블록 엔티티 클래스가 없어 월드에 놓인 것의 이름은 없다. 월드 밖 객체만 이름을 든다.
- `LecternBlockEntity`·`JukeboxBlockEntity` 의 `loadAdditional` 몸통은 아직 막혀 있어(아이템 구성요소의 쪽수·노래 찾기) 시험 표에서 뺐다.

## 2차(품은 부품)에서 나온 함정

- **진동 코덱은 레지스트리 연산이 있어야 한다.** `VibrationInfo`·`VibrationSelector` 의 게임 이벤트 칸은 `RegistryFixedCodec` 이라 맨 `NbtOps` 로 쓰면 "Can't access registry minecraft:game_event" 가 난다. `registryAccess().createSerializationContext(NbtOps.INSTANCE)` 를 쓴다(`NmsBlockEntityCodecs`).
- **노래 레지스트리가 통째로 비어 있었다.** `JukeboxSong.DIRECT_CODEC` 이 막힌 글 코덱(`ComponentSerialization.CODEC`)을 불러 `registryOrThrow(JUKEBOX_SONG)` 이 진짜 서버에서도 "Missing registry" 였다. 칸이 넷뿐이라 정의 JSON 을 손으로 읽는다(`NmsJukeboxSongs`). 갑옷 장식 재료·무늬도 같은 뿌리일 수 있다(확인 안 함).
- **`ServerLevel.gameEvent` 가 막혀 있었다.** 막힌 몸통 수에는 1개로만 잡히지만 주크박스 멈추기, 독서대 책 꺼내기처럼 살아난 몸통이 실행 중에 여기서 던졌다. 숫자에 안 잡히는 뿌리는 시험을 실제로 돌려야 보인다.
- **두뇌를 안 쓰는 몹.** 서버의 소·크리퍼는 두뇌가 null 이라 기억 쓰기가 NPE 였다. 바닐라는 등록된 기억이 없는 두뇌를 주므로 읽기는 없음, 쓰기는 무시한다. 종의 `updateEntities` 가 둘레 생물 전부에 기억을 적어 드러났다.
- **종 둘레 목록은 읽기 전용이면 안 된다.** Paper `updateEntities` 가 그 목록에 `removeIf` 를 부른다.
- 도관 `Target` 은 표적 엔티티를 찾았을 때만 저장된다(바닐라). UUID 만 불러온 도관을 바로 저장하면 비어 있는 것이 맞다.
