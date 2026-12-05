# 2026-12-05 Adventure 보스바·책 열기·리소스 팩

## 보스바
- Paper 는 Adventure `BossBarImplementation.Provider` 서비스(BossBarImplementationImpl)로 보스바마다 서버 쪽 객체를 단다. Furnace 도 같은 서비스
  (`compat/paper/AdventureBossBars`, `META-INF/services/net.kyori.adventure.bossbar.BossBarImplementation$Provider`) — 호환 jar 와 Adventure 가
  한 공유 로더(PluginBootstrapper.sharedLoader)라 Adventure 의 ServiceLoader 가 찾는다.
- 처음 보일 때 Furnace 보스바 생성 + 듣는 이, 마지막 사람이 숨기면 떼고 버림, `viewers()` 는 지금 보는 CraftPlayer. CraftPlayer.activeBossBars 는 Paper 처럼 Set(없으면 null).

## 책 열기
- Paper openBook(Book): 주 손 칸(창 0, 슬롯 36+선택, 열린 창의 상태 번호)에 written_book(제목·저자 = 번역한 평문, resolved=false) → open_book(주 손) → 원래 칸.
  인벤토리는 그대로. openBook(ItemStack) 은 실제 손을 바꿨다 되돌리지만 보이는 패킷은 같다. 서버 `Audience.openBook`·`Player.openBook(ItemStack)`.
- 함정: 서버 runOnOwner 작업은 시험에서 `server.tick()` 해야 나간다(안 하면 기다리다 30초 뒤 연결이 끊긴다).

## 리소스 팩
- Paper 는 플러그인 팩을 연결의 Furnace 팩 대기표 없이 패킷으로 바로 보낸다 — Furnace 도 GenericPacket(resource_pack_push/pop)으로 보낸다.
  그래서 필수 팩 거절로 내보내는 것은 server.properties 필수 팩일 때만(Paper `isResourcePackRequired` 와 같다).
- 응답: 서버가 연결마다 마지막 상태(`PlayerConnection.lastResourcePackStatus`, 구성 단계 포함)와 팩 번호별 콜백(`onResourcePackStatus`, 끝 상태에서 뗌)을 두고,
  플레이 중이면 Furnace `PlayerResourcePackStatusEvent` → Bukkit 같은 이름 이벤트. 내보내기 뒤에도 콜백·이벤트는 간다(Paper 순서).
- Adventure 콜백은 Paper 처럼 주 스레드(전역)에서 부른다. 안내 문구는 요청의 마지막 팩에만.
- 남은 차이: Furnace 자체 `sendResourcePack`(Future) 은 플러그인 필수 팩 거절 때 서버가 내보낸다(Furnace API 규칙, Bukkit 경로는 해당 없음).
