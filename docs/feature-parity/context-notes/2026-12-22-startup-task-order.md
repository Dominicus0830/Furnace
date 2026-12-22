# 시작 중 예약 작업의 순서 — 2026-12-22

squaremap 을 새 서버에서 켤 때마다 `web/tiles/settings.json` 을 쓰다 `NoSuchFileException` 이 한 번 났다(Paper 1.21.1-133 에서는 같은 조건으로 켜도 안 남).

- **Paper 순서(바이트코드로 확인):** STARTUP 플러그인 켜기 → 월드 준비 → 나머지 플러그인 켜기 → `ServerLoadEvent` → 접속 받기 → Bukkit 스케줄러 첫 박동 → "Done" → 서버 틱마다 Bukkit 스케줄러·`GlobalRegionScheduler`.
- **Furnace 의 차이:** 서버 틱 박동이 시작되기 전에는 전역 지연 작업을 벽시계 50ms 로 세는 대체 박동이 돌았다. 그래서 플러그인이 켜지며 건 작업이 월드 준비보다 먼저 돌았다. `ServerLoadEvent` 도 접속을 받기 시작한 뒤, 첫 서버 틱과 겹치는 때에 갔다.
- **고침:** `FurnaceMain` 이 스케줄러를 만들자마자 서버 틱으로만 세게 하고(`driveByServerTicks`), `ServerLoadEvent` 를 접속을 받기 전으로 옮겼다.
- **확인:** `StartupTaskOrderTest` 가 진짜 서버를 따로 띄워 순서를 본다(고치기 전 코드에서는 실패). 실제 squaremap 으로도 오류가 사라졌다.
- **남은 차이:** Paper 는 "Done" 직전에 Bukkit 스케줄러를 한 번 돌린다. Furnace 는 첫 서버 틱에서 돈다. 월드별 `RegionScheduler` 의 지연 작업은 region 틱으로 세므로 시작 중에도 돌 수 있다(확인만 하고 안 고침 — 코드로 본 것이고 재현하지는 않았다).
