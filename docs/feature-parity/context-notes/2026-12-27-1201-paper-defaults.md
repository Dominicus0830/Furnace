# 1.20.1 기본 설정 ↔ Paper 1.20.1 기본값 (2026-12-27)

Paper 1.20.1-196 이 처음 켤 때 만드는 `spigot.yml`·`bukkit.yml`·`config/paper-global.yml`·`config/paper-world-defaults.yml` 을 읽어 Furnace 키 표(`OptionKeys`)와 견줬다.
1.21.1 Paper 값을 물려받아 달랐던 것만 맞췄다. 1.21.1 판은 그대로다.

## 맞춘 것

| Furnace 키 | 이전 | Paper 1.20.1(지금) | Paper 자리 |
|---|---|---|---|
| `merge-radius.item` | 0.5 | 2.5 | spigot `merge-radius.item` |
| `merge-radius.exp` | -1(끔) | 3 | spigot `merge-radius.exp` |
| `entity-tracking-range.players` | 128 | 48 | spigot `entity-tracking-range` |
| `entity-tracking-range.animals` | 96 | 48 | 〃 |
| `entity-tracking-range.monsters` | 96 | 48 | 〃 |
| `entity-tracking-range.misc` | 96 | 32 | 〃 |
| `entity-activation-range.raiders` | 64 | 48 | spigot `entity-activation-range` |

## 이미 같은 것
추적 거리 display 128·other 64, 활성 범위의 나머지 값, `max-entity-collisions` 8, `allow-player-cramming-damage` 끔, `autosave-ticks` 6000, `lootables.*`,
`limits.use-window-ms` 300·`tab-spam` 500·`recipe-spam` 20·책 크기 2560/98%, 권한 파일 두 키, 프록시(모두 끔), `send-namespaced`, spawn 상한(bukkit 값 = 바닐라).

## 다르지만 그대로 둔 것(1.21.1 판과 같은 Furnace 자체 값)

| 항목 | Furnace | Paper 1.20.1 | 까닭 |
|---|---|---|---|
| `limits.item.*` | 0(끔) | 8192 | 새 옵션 기본값은 바닐라(R4 규칙 1) |
| `connection.*` 패킷 상한 | 단계별 초당 200 | `packet-limiter` 7초 평균 초당 500 | Furnace 접속 방어(N2) 설계 |
| `chunk-eviction-grace-ticks` | 100 | `delay-chunk-unloads-by` 10초(200) | 청크 생명주기 설계 값. 100 으로 둔다(코디네이터 확정·도미니코 위임, 2026-12-27) |
| `gravity-block-portal-dupe` | 끔 | (바닐라처럼 됨) | 기존 결정 |
| `io-threads`·`chunks-per-tick` | 4·auto | 자동·초당 75 | 구현이 다름 |

## Furnace 에 해당 키가 없는 것
- 스폰 청크 반경: Paper `keep-spawn-loaded-range` 는 처음 만들 때 view-distance 를 따라 적힌다(view 5 → 5, 10 → 10). Furnace 는 바닐라 1.20.1 처럼 고정(약 11).
  squaremap 비교의 -7..7 대 -11..11 이 이것이다(비교 시험은 view-distance 5). 기본 view-distance 10 에서는 거의 같다.
- 지옥·엔드 스폰 청크 상시 로드(Paper 만), `per-player-mob-spawns`(Paper 만), `connection-throttle`.

## 이미 쓰던 서버
`ConfigMigration` 에 단계를 더하지 않았다 — 있는 `furnace.properties` 는 옛 값 그대로다. `config.preset=vanilla` 는 그대로 바닐라 값(합치기 0.5/-1, 추적·활성 범위 끔).
바닐라 대조 도구(`tools/scene-diff`·`tools/mob-diff`)는 vanilla 값으로 돌고, 단위 시험 JVM 도 vanilla 손잡이가 기본(`EntityHandlesVanillaExtension`)이다.
