## 2026-12-24 메모리 누수·낭비 점검 3부: 다시 읽기·예약 작업·지도 (memory-leaks-3)

플러그인이 켤 때 서버에 맡기는 것 19가지(명령·이벤트·예약·서비스·채널·메타데이터·제작법·청크 티켓·AI 목표·지도·NMS 보기 …)를 모두 하는 시험용 플러그인을 `/reload plugin` 으로 5번 다시 읽고 남은 클래스로더를 셌다. 고치기 전 옛 플러그인 5개가 모두 남았고, 고친 뒤 0개다.

- **취소한 예약 작업이 원래 돌 틱까지 대기열에 남던 것.** `LegacyScheduler`(BukkitScheduler)가 힙이라 취소해도 못 뺐다. 긴 지연을 걸고 취소하기를 되풀이하는 플러그인(전투 시간 재기 등)은 다시 읽지 않아도 작업과 그것이 쥔 플레이어가 쌓인다. 트리(`TreeSet`)로 바꿔 바로 뺀다. Furnace·Folia 스케줄러(`TaskScheduler.Once`·`Repeating`, `PluginTasks`)는 껍데기만 남기고 몸통을 놓는다. 시험: `LegacySchedulerTest.cancelledTasksAreCollected`.
- **꺼진 플러그인의 한참 뒤 작업.** 차례가 와야 놓았다. 200틱 넘게 기다리는 작업과 반복 작업을 약하게 적어 두고 꺼질 때 놓는다(`ProfiledScheduling.retire`). 시험: `HotReloadTest.longDelayedTasksDoNotKeepOldClassLoader`.
- **스레드가 붙들던 것.** 새 스레드는 태어날 때 호출 스택의 보호 영역(`Thread.inheritedAccessControlContext`)을 평생 들고, `URLClassLoader` 가 만든 보호 영역은 로더를 든다. 플러그인이 부른 자리에서 태어난 풀 스레드(서버·JDK·라이브러리 어디든)마다 옛 플러그인 하나가 남는다. 플러그인 클래스의 보호 영역에 로더 칸을 비워 모두 해결했다(`PluginClassLoader.domain`). `getProtectionDomain().getCodeSource()` 는 그대로고 `getProtectionDomain().getClassLoader()` 만 null 이 된다. 시험: `HotReloadTest.threadsBornUnderPluginCodeDoNotKeepOldClassLoader`.
- **메타데이터.** 값이 플러그인의 객체면 약한 표여도 안 풀린다. Paper `CraftServer.reload` 가 떼는 것을 우리는 안 부르고 있었다. 플러그인 하나를 다시 읽을 때도 뗀다.
- **지도.** `MapData` 의 든 사람 목록은 바닐라처럼 다른 사람이 같은 지도를 갱신할 때 나간 사람을 뺀다. 자기만의 지도를 들고 나가면 그때가 안 와 플레이어(약 0.7MB)가 남는다. 나갈 때 이름만 남긴 자리로 바꾸고, 표식·순서·패킷이 같은지는 `MapCrowdIdentityTest.releasingGonePlayersSendsTheSamePackets` 가 무작위 장면 60개로 본다. `CraftMapView` 의 사람별 판은 UUID 로 적는다. **판을 지우면 안 된다** — 한 번만 그리는 도구가 다시 들어온 사람에게 빈 지도를 보여 주게 된다.

**안 쌓이는 것으로 확인:** 봇 4명과 돼지를 세 차원으로 315번 옮김(222.6 → 221.8 → 221.3MB).

**기각한 의심**
- Paper 도 똑같이 남기는 것: 콘솔·플레이어에 붙이고 안 뗀 권한(`PermissionAttachment`), 지도 보기의 사람별 그림(한 사람·지도에 32KB), 엔티티 UUID 로 적는 메타데이터.
- 상한이 있거나 스스로 비는 것: `World.travelScans`(64개 넘으면 정리), `trackers`, `VillageSiege.reports`(밤이 끝나면 비움), `DeliveredPackets.MARKS`(시간으로 정리), `NmsGameModes.CALLS`, `NmsTickets.BY_CHUNK`, `VirtualEntitiesImpl.tabLists`, `SharedChunkFrames`·`NmsStructures`(약한 열쇠, 값이 열쇠를 안 듦), `LiveFeatures.CACHE`(월드를 만들고 내린 뒤에도 3개), `EventBusImpl` 의 경고 기록(플러그인이 꺼질 때 뺌).
- 아주 작은 것: `PlayerData.LAST_SEQ`·`LOCKS`(접속한 사람당 약 0.1KB), `CompatInventories.DRAGS`, `TemplateManager.BY_DIR`(만든 월드 이름당 약 0.3KB), `StructureEngine.decisions`(구조물 이벤트를 듣는 플러그인이 있을 때 구조물당 약 0.1KB).
- `MapStore.CACHE` 는 한 번 본 지도(16KB)를 계속 든다 — 바닐라와 같다.
