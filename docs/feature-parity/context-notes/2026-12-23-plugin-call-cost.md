# 플러그인 기능 호출 비용 (2026-12-23)

Bukkit·Paper·NMS 기능 205개를 같은 플러그인으로 Paper 1.21.1(빌드 133)과 Furnace 에서 한 번에 몇 나노초(ns, 10억분의 1초)
걸리는지 재고, 느린 것부터 뿌리를 찾아 고친 기록이다. 숫자는 이벤트 처리기 안(플레이어 region 스레드)에서 잰 가운데값이다.

## 1. 다리를 꺼낼 때마다 하던 스택 훑기

`Furnace#internals()`·`Internals#chunks()` 는 부른 쪽이 플러그인이면 이름을 한 번 로그로 남기려고 호출 스택을 훑는다(한 번에 1~2µs, 약 1KB).
호환 계층과 서버 코드도 같은 길로 다리를 꺼내서, 플러그인이 속도·통계·점수판을 읽을 때마다 그 비용을 냈다.

- 호환 계층은 `CompatInternals.get()`(서버마다 한 번만 꺼내 둠), 청크 다리는 원래 있던 `NmsChunks.bridge()` 로 꺼낸다.
- 서버 코드는 `PluginHost#internalsQuiet()`·`PluginHost.currentInternals()` 를 쓴다.
- 플러그인이 다리를 직접 꺼내면 지금처럼 한 번 로그를 남긴다(`InternalsApiTest`).
- `InternalsImpl#entityNow` 는 부를 때마다 오류 문구용 글자를 이어 붙였다 → 오류일 때만 만든다.
- `Bukkit.getPlayer(UUID)` 는 접속자 목록을 복사해 훑었다 → 접속자 배열이 바뀔 때만 새로 만드는 색인.

| 기능 | Paper | 전 | 후 |
|---|---|---|---|
| `Block#isSolid` | 38 | 2,272 | 102 |
| `Player#getScoreboard` | 29 | 1,063 | 38 |
| `Player#getStatistic` | 113 | 1,156 | 56 |
| `Entity#getVelocity` | 25 | 2,951 | 273 |
| `Entity#setVelocity` | 42 | 9,557 | 5,288 |
| NMS `Mob.goalSelector` | 23 | 1,049 | 63 |
| 점수판 팀 목록 | - | 1,193 | 173 |

**새 코드에서**: 호환 계층에서 `Internals.get()`·`Furnace.server().internals()` 를 쓰지 말고 `CompatInternals.get()` 을 쓴다.
