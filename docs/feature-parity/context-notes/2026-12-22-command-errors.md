# 플러그인 명령 예외 문구 — Paper 1.21.1 실측 (2026-12-22)

Paper 1.21.1(build 133)과 Furnace 에 예외를 던지는 시험 플러그인(plugin.yml 명령, lifecycle Brigadier, BasicCommand)을 넣고 mineflayer 로 비교했다.

- 친 사람: Paper 는 빨간 `command.failed`(클라이언트 번역), 마우스 올림 = 예외 문구. Bukkit 명령은 `Unhandled exception executing command '<친 이름>' in plugin <이름 v판>`,
  Brigadier·BasicCommand 는 던진 예외의 문구. "An internal error occurred…" 는 플레이어 경로에서 나오지 않는다.
- 콘솔에서 친 Bukkit 명령: `WARN Unexpected exception while parsing console command "…"` 만, 문구는 안 보낸다. Brigadier 는 `Command exception` + 빨간 줄.
- `Bukkit.dispatchCommand`: 호출자에게 `CommandException`(전부터 같았음).
- 고친 것: LegacyCommands 가 CommandException 으로 던지고 CommandRegistryImpl.reportFailure 가 처리. 서버는 호환 클래스를 이름으로 못 부르므로
  (CompatIsolationStaticTest) 표지 `api.internal.ConsoleQuietCommandError` 로 알아본다.
- 안 본 것: RCON(콘솔과 같게 처리한 것은 가정), 명령 블록.
