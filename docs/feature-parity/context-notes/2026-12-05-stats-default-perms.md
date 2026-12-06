# 2026-12-05 플레이어 통계 API·Bukkit 기본 권한

## 플레이어 통계 (OfflinePlayer get/set/increment/decrementStatistic 18개)
- 서버 `StatsInternals`(api.internal) → `StatsInternalsImpl`: 접속 중이면 `Player.setStatFromApi`(통계 + 점수판 통계 기준 목표 갱신),
  아니면 월드 폴더 `stats/<uuid>.json` 을 바로 읽고 쓴다(Paper CraftOfflinePlayer 처럼 파일 저장).
- 호환 `BukkitStatistics`: Paper 검사 순서·메시지 그대로. 증가·감소는 get ± n(Paper 도 포화 없음). 종류 있는 통계 이름은
  `minecraft:<mined|crafted|used|broken|picked_up|dropped|killed|killed_by>:<키>`, 서버가 모르는 이름이면 Paper 처럼 IAE.
- 함정: 서명 관문 때문에 CraftPlayer·CraftOfflinePlayer 에 Paper 가 선언한 메서드는 인터페이스 기본 메서드가 아니라 손 클래스에 직접 써야 한다.

## Bukkit·바닐라 기본 권한
- Paper `CraftServer.enablePlugins(POSTWORLD)` 는 POSTWORLD 플러그인을 다 켠 **뒤** `DefaultPermissions.registerCorePermissions()`(craftbukkit·bukkit.command.*·bukkit.broadcast.*)
  와 `CraftDefaultPermissions.registerCorePermissions()`(minecraft·minecraft.command.* 79개·nbt·debugstick·commandblock)를 부른다.
- Furnace: `PluginFormat.pluginsEnabled`(서버 시작에서 모든 플러그인을 켠 직후, 핫 리로드 제외) → `CompatFormat` 이 두 함수를 부른다.
- 이름·설명·기본값·자식은 Paper 바이트코드에서 옮겼다. Bukkit 의 `registerPermission(perm, withLegacy)` 는 "craft" 접두 권한을 만들기만 하고
  원래 권한을 다시 올린다(버그) — 그대로 따랐다. `minecraft.debugstick.always` 는 부모 없음(FALSE).
- `broadcastMessage(String)`·`broadcast(Component)` 는 Paper 처럼 `broadcast(…, "bukkit.broadcast.user")` 로 간다. 기본 권한을 올리기 전(플러그인 onEnable 안)에는
  아무도 받지 않는다 — Paper 도 같다.
- 남은 차이: `Server.reloadPermissions`·permissions.yml 은 아직 없다. Furnace 바닐라 명령은 여전히 OP 등급으로 판정한다(minecraft.command.* 노드로 막지 않음).
