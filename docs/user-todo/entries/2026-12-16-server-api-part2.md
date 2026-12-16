# Server API 채우기 2 — Paper 와 다른 점(코디네이터 확정 대기 없음, 확인용)

- `Bukkit.unloadWorld`: Paper 는 네더·엔드도 내릴 수 있지만 Furnace 는 기본 세 차원(오버월드·네더·엔드)을 내리지 않는다(false). 다중 월드가 꺼져 있어도 false.
- `setMotd`·`setMaxPlayers`·`setWhitelistEnforced`: Paper 처럼 server.properties 는 그대로 두고 지금 값만 바꾼다(재시작하면 원래대로). 이미 접속한 사람은 내보내지 않는다.
- `ServerTickManager.setTickRate`: 1.0 미만이면 IllegalArgumentException(바닐라 /tick rate 의 하한). Paper 소스를 직접 보지 못해 메시지는 근사.
- `CachedServerIcon.getData()`: Spigot 처럼 `data:image/png;base64,…` 문자열. Paper 소스 대조 전.
