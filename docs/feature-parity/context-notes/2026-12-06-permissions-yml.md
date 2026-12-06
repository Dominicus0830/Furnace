# 2026-12-06 Bukkit 서버 권한 파일(permissions.yml)·reloadPermissions

Paper 바이트코드(CraftServer.enablePlugins·reloadPermissions·loadCustomPermissions·enablePlugin, PluginDescriptionFile)를 따랐다.

- 읽는 때: `plugins.compat.permissions-before-plugins`(기본 true, Paper `misc.load-permissions-yml-before-plugins`)가 켜져 있으면
  STARTUP 플러그인을 켜기 전(새 `PluginFormat.beforePluginsEnable`), 꺼져 있으면 POSTWORLD 뒤 Bukkit 기본 권한을 올린 다음.
  겹친 노드는 먼저 올린 쪽이 남는다(플러그인 쪽 경고 "tried to register permission … already registered", 파일 쪽 SEVERE "was already defined").
- 파일: `plugins.compat.permissions-file`(기본 permissions.yml, Paper bukkit.yml `settings.permissions-file`), 서버 폴더 기준. 없으면 빈 파일을 만든다.
  빈 파일은 INFO "is empty, ignoring it". YAML 은 서버 설정 해석기로 읽는다(호환 jar 컴파일 경로에 SnakeYAML 이 없다).
- `reloadPermissions`: 전부 지운 뒤 (파일) → Bukkit 플러그인 `getDescription().getPermissions()` → (파일) → Bukkit·바닐라 기본 권한.
  Paper 에 없는 Furnace 고유 플러그인 권한도 지워지므로 같은 자리에서 다시 올린다.
- `PluginDescriptionFile.getPermissions()`·`getPermissionDefault()` 가 없었다 — Paper 처럼 늦게 읽어 고정(default-permission 기본 OP).
- Paper 설정 가져오기가 두 키를 옮긴다(기본과 같으면 DEFAULT 로만 기록).
