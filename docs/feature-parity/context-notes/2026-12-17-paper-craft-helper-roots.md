# Paper·Craft 도우미 뿌리 채우기 (2026-12-17)

기준: 기준 브랜치 8593d0b5a, T-263 메서드 SHIM 47,245/55,273. 뿌리 목록은 공유 폴더 research-2026-12-17/roots-paper-craft.tsv(Mojang 이름 — 커밋 금지).

## 원인과 고친 곳
- "calls a throwing shell member" 뿌리의 실제 원인 대부분은 **손으로 쓴 도우미 클래스에 Paper 멤버가 모자란 것**이다. io.papermc·org.bukkit.craftbukkit 는 몸통 복사 범위 밖이라, 손 클래스가 있으면 껍데기가 만들어지지 않고(손이 이김) 없는 멤버는 던진다.
  - `MCUtil` 을 Paper 1.21.1 공개 멤버 전부로 넓힘(toLocation·distance·ensureMain·isMainThread 등). 주 스레드 대기열이 없으므로 `ensureMain` 은 전역 스레드로 넘기고 기다린다(도미니코 12-05 결정).
  - `PaperAdventure` 변환(Component·Key·BossBar 색/겹침/플래그·SoundSource). 글은 AdventureBridge(JSON 경유)로 옮긴다 — Paper 의 늦은 감싸개(AdventureComponent)와 값은 같다.
  - `PaperAdvancementDisplay(DisplayInfo)` 생성자 — 껍데기 DisplayInfo 가 끝에서 부른다. 값은 Furnace 표시 정보로 옮긴다(이름은 바닐라 decorateName 규칙).
  - `CraftEventFactory` 이벤트 호출 15개, `VanillaCommandWrapper`(getPermission 등; 실행·자동완성은 Furnace 가 바닐라 명령을 따로 돌리므로 예외), `CraftEquipmentSlot`·`CraftLocation`·`CraftVector`·`CraftSpawnCategory`·`CraftDimensionUtil`, `Level#getTypeKey`, `CraftServer.ignoreVanillaPermissions`, `SpigotConfig` 값 4개.
- 손 코드가 이름으로 부르는 NMS 형식(DisplayInfo·AdvancementType·Commands)은 컴파일용 ref 틀(`paper-helpers.spec`)로 둔다 — 몸통은 전체 껍데기가 정한다.

## 함정
- 개별 뿌리의 "더 풀림" 숫자는 앞선 뿌리가 풀렸다는 가정이다: `VanillaCommandWrapper#getPermission` 단독은 +0, `CraftServer.ignoreVanillaPermissions` 와 같이 해야 풀린다.
- 아직 compat 에 없는 Bukkit 이벤트 클래스(PlayerUnleashEntityEvent·VillagerCareerChangeEvent 등)를 부르는 CraftEventFactory 메서드는 API 쪽 이벤트가 들어온 뒤에 넣는다.
- 측정은 분석용 패치(`bodycopies-all-dead.patch`, 커밋 금지)를 적용해 `:fullShellsJar :jar` 뒤 ShimMethodCount 의 all 줄.
