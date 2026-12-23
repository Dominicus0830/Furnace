## 2026-12-24 메모리 누수·낭비 점검 4부: 긴 시험에서 나온 것 (memory-leaks-4)

봇 60명이 드나들고, 2명이 세 차원을 돌아다니고, 엔티티·메뉴·점수판 만들고 지우기를 되풀이하는 구간을 여러 번 돌리고, 구간마다 모두 내보낸 뒤 쟀다.

- **마지막 피해 기록.** `getLastDamageCause` 값을 서버 전체 표(엔티티 UUID → 이벤트, 최대 8,192칸)에 두었다. 이벤트가 맞은 쪽과 때린 쪽을 강하게 들고 있어, 다친 적 있는 플레이어와 몹이 나가거나 사라져도 통째로 남았다(나간 사람 한 명에 약 0.7MB, 이론상 끝은 8,192명). Bukkit 플러그인이 하나라도 있으면 늘 쌓인다. 값을 `CraftEntity` 의 칸으로 옮겼다. 감싸개는 엔티티가 사는 동안 엔티티가 붙들므로(`Entity.retainPluginView`) 살아 있는 몹의 값은 GC 에 사라지지 않는다.
  - 덤으로 Paper 와 같아진 것: 나갔다 다시 들어온 사람의 값은 비어 있다(전에는 지난 접속의 이벤트가 나왔다).
  - 차원을 건너면 새 서버 엔티티가 감싸개도 이어 받는다(`inheritApiTasks`). 전에는 옮긴 뒤 처음 묻기 전에 GC 가 돌면 감싸개가 사라질 수 있었다.
- **접속자 색인.** `ServerCore.byUuid` 와 `PluginHost.onlineSnapshot` 은 접속자 배열이 바뀌어도 다음에 찾을 때까지 옛 배열을 들었다. 모두 나간 서버는 찾는 일이 없어 마지막 접속자들이 남는다. 퇴장 때 놓는다(`dropStaleRoster`).

시험: `QuitReleasesCraftPlayerTest.lastDamageDoesNotHoldGonePlayers`·`lastDamageLivesAsLongAsTheMob`, `QuitReleasesPlayerTest.lookupsMadeWhileOnlineDoNotKeepTheLastPlayers`, `EntityTeleportApiTest.crossWorldKeepsThePluginSideObject`.

**기각한 의심**
- 몹의 공격 대상(`Mob.target`)과 `lastHurtByMob` 이 나간 플레이어를 든다. 바닐라도 똑같이 들고, 그 몹이 다음에 틱할 때 놓는다. 미리 비우면 대상을 잃는 이벤트의 순서가 달라져 고치지 않았다. 개수는 멈춰 있는 몹 수를 넘지 않는다.
- 퇴장 저장의 늦음 감시(`QUIT_SAVE_LINE_TIMEOUT_MS`)는 나간 뒤 5초만 든다.
