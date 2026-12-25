# 1.21.3 내부 클래스 값 연결 — 확인한 것 (2026-12-25)

- **순간이동 패킷에 속도가 들어간다.** 1.21.3 의 위치 패킷은 도착 속도와 "상대값" 깃발 11개를 함께 보낸다. `sendTeleport`·`correctTo` 는 서버 속도도 같이 맞춘다. 플러그인이 `TeleportTransition` 을 넘기면 속도와 깃발이 그대로 간다.
- Bukkit `RelativeTeleportFlag` 의 옛 이름(X·Y·Z·YAW·PITCH)은 1.21.3 Paper 에서 **속도** 깃발의 다른 이름이다. 위치는 언제나 절대값이다.
- **수레 마찰(`Minecart#setFrictionState`)** 은 `OldMinecartBehavior.getSlowdownFactor` 에서 읽는다. 새 수레(`NewMinecartBehavior`)도 같은 조건을 본다.
- **던진 엔더 진주 목록(`ServerPlayer.enderPearls`)** 을 플러그인이 고치면 서버 목록이 바뀐다. 다른 region 에 있는 진주는 이 플레이어의 스레드가 만질 수 없어 거절한다.
- `TeleportTransition` 의 짧은 생성자는 얇은 껍데기에서는 몸통이 없다. `:test` 에서는 정식 레코드 생성자를 쓴다.
- 가짜 플레이어에게 가는 패킷은 통로의 이벤트 루프를 거쳐 도착한다. 시험은 틱 수를 못 박지 말고 도착할 때까지 기다린다.
- **판을 올릴 때 이름만 바뀌고 내용은 옛 판으로 남는 것**(1.21.3 에서 실제로 있던 것): Spigot 이름표 번들(`tools/compat/gen-spigot-names.md` 로 다시 만든다), `SpigotMappingFiles` 의 Mojang 매핑 sha1·크기(버전 파일의 `server_mappings`), 손으로 적은 블록 엔티티 순서(`BlockEntity.TYPES`, 새 종류는 끝이 아니라 중간에 들어갈 수 있다). `kind-classes` 는 추출기로, `kind-menus` 는 `MenuType` 을 javap 로 다시 확인했고 1.21.1 과 창 종류가 같다.

## 호환 장면 금 파일을 1.21.3 으로 다시 만든 근거
- 장면 세 개(`compat-block-reads`·`compat-entity-reads`·`compat-asm-prefilter`)는 해시만 남으므로, 두 판에서 해시 앞의 값을 풀어 이름으로 맞대 보고 나서 다시 만들었다.
- 블록: 두 판에서 다 읽은 상태는 값이 하나도 다르지 않다. 새 줄은 창백한 정원 블록과 크리킹 심장, 나머지는 상태 번호가 밀려 이웃이 바뀐 칸(놓자마자 반응해 빠지는 칸의 구성이 달라짐)이다.
- 엔티티: 두 판에 다 있는 종류는 자리(종류 순서로 정해짐)를 빼면 같다. `boat`·`chest_boat` 가 나무별 20종으로 갈라지고 크리킹 2종이 늘었다.
- 변환: `v1_21_R1` 을 부르는 클래스는 막히고 `v1_21_R2` 를 부르는 클래스가 이어진다. `Art`·`Biome` 이 인터페이스가 되어 그 호출이 인터페이스 호출로 바뀐다. 바뀐 클래스는 이 까닭들로 설명된다.
- 1.21.3 은 순간이동한 보통 엔티티의 새 자리를 `teleport_entity` 가 아니라 `entity_position_sync` 로 보낸다. 패킷을 기다리는 시험은 이 종류를 봐야 한다.

## 1.21.1 에서 되다가 1.21.3 에서 막힌 메서드
- 세는 법: 두 판의 껍데기 jar 를 만들어 던지는 메서드 목록을 견준다(`ShimThrowList`). 1.21.1 은 272개, 1.21.3 은 367개였고, 같은 서명이 1.21.1 에서는 되던 것이 24개였다. 22개를 되살리고 새 메서드 13개를 더 채워 332개가 됐다.
- 까닭은 거의 새 필드 하나씩이다(`MinecartTNT.isIncendiary`, `Display.noCulling`, `Cat.isLyingOnTopOfSleepingPlayer` 등). `ChunkSystem.screenEntity` 는 인자가 넷으로 늘어 `PersistentEntitySectionManager` 아홉 메서드를 함께 막고 있었다.
- 남긴 둘은 `ChunkStatusTasks.full`·`postLoadProtoChunk` — Paper 청크 불러오기 속 단계라 Furnace 에 짝이 없다.
- **서버가 이름으로 넘기는 Bukkit 상수**: 서버는 창백한 참나무를 `PALE_OAK` 로 실어 보내는데 `TreeType` 에 그 상수가 없어, 자람 이벤트를 듣는 플러그인이 있으면 예외가 났다. 새 판에서 서버 표에 이름을 더하면 Bukkit 상수도 있는지 본다(`BukkitGenerateTreeTest`).
- 1.21.3 의 `ExplosiveMinecart` 는 `Explosive` 다. 공개 멤버만 견주면 상위 인터페이스가 바뀐 것은 안 보이니 상속도 견준다.
