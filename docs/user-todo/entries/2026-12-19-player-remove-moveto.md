# 플레이어에 Entity.remove·discard·moveTo (NMS shim) — 도미니코 확정(2026-12-19: "끊기로")

**확정: remove/discard(플레이어)는 연결 끊기.** 아래 "추천"대로 간다.

플러그인(Axiom·FAWE·GSit·LagFixer)이 엔티티 목록을 돌면서 NMS `Entity#remove/discard/moveTo` 를 부르는데, 접속한 플레이어도 그 목록에 끼어 있으면 예전엔 예외가 나서 플러그인이 멈췄다. 이제 이렇게 한다.

- **moveTo(플레이어)**: Paper 바이트코드와 같게 서버 쪽 좌표·각도만 바꾸고 클라이언트에는 알리지 않는다. 클라이언트가 다음에 보내는 위치 패킷이 서버 값과 어긋나면 서버가 되돌리는 것(되돌림)도 Paper 와 같다. 눈에 띄게 옮기려면 Bukkit `teleport` 를 쓴다.
- **remove/discard(플레이어)**: 바닐라/Paper 는 플레이어를 월드에서만 떼고 연결은 남겨 어중간한 상태가 된다. Furnace 는 그 상태를 못 만들어서 "접속을 끊는다"(사유 `disconnect.disconnected`, 원인 PLUGIN)로 풀었다. 청크 내림·차원 이동 이유(UNLOADED_*, CHANGED_DIMENSION)는 서버가 알아서 하므로 아무 일도 안 한다.
  - 예: 청소 플러그인이 "모든 엔티티 discard" 를 돌리다 플레이어에 닿으면 그 플레이어가 튕긴다(Paper 에선 유령 상태).
  - 안 하면? 예외로 플러그인이 중단된다(예전 동작).
- **추천**: 위 그대로. 대안은 "플레이어는 조용히 무시(아무 일 없음)" — 플러그인이 안 튕기지만 지우려던 의도와 달라진다. 도미니코가 다른 쪽을 원하면 `Entity.furnaceRemovePlayer` 한 곳만 고치면 된다.
