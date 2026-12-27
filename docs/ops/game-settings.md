# 게임 설정 furnace.yml

서버 폴더의 `furnace.yml` 은 몹·아이템·호퍼 같은 게임 규칙을 정한다. 처음 켤 때 모든 키와 설명이 든 파일이 만들어지고, 아무것도 안 고치면 기본 동작 그대로다.
포트·스레드 같은 서버 구조 값은 계속 `furnace.properties` 에 있다.

## 모양
```yaml
items:
  enabled: true            # false 면 이 묶음에 적은 값을 무시하고 기본 동작
  despawn-ticks: default   # default = 안 적은 것과 같다. 틱은 30s, 5m, 1h 로도 적는다
  by-item:
    cobblestone:
      despawn-ticks: 1m
    "*_shulker_box":
      despawn-ticks: -1
worlds:
  world_nether:
    items:
      despawn-ticks: 3000
```

- 이기는 순서: 종류별 > 월드별 > 전체. 종류별끼리는 월드 안에 적은 것, 정확한 이름, 별표, `#묶음` 순이다.
- `entity-activation-range`·`entity-tracking-range` 의 `enabled` 는 기능 자체를 켜고 끄는 스위치다. 이 네 묶음은 `furnace.properties` 의 같은 키를 이어받는다.
- 같은 자리면 플러그인 > `furnace.yml` > `furnace.properties` 다. 두 파일에 다르게 적었으면 켤 때 알린다.
- `##` 줄은 Furnace 가 서버 언어로 단 설명이다. 언어를 바꾸면 이 줄만 바뀐다. `#` 주석과 값은 건드리지 않는다. `##` 줄을 지우면 다시 달지 않는다.
- 값이 틀리면 켤 때는 줄 번호와 이유를 모두 알리고 멈추고, 다시 읽을 때는 그 값만 옛 값을 지킨다.

## 들어 있는 묶음
| 묶음 | 정하는 것 | 종류별 |
|---|---|---|
| `items` | 떨어진 아이템이 사라지는 시간 | 아이템 |
| `mob-spawning` | 몹 묶음 상한·플레이어 둘레 상한·주기, 플레이어와의 최소 거리, 스폰 범위, 몬스터가 스폰하는 밝기, 몹마다 확률·상한 | 몹 묶음, 몹 |
| `chunk-mob-limit` | 한 청크에 모이는 몹 수(전체·같은 종류) | 몹 |
| `mob-despawn` | 바로 사라지는 거리, 가끔 사라지는 거리와 기다리는 시간 | 몹 |
| `projectiles` | 화살(크리에이티브·사람이 쏘지 않은 것 따로)·삼지창이 사라지는 시간 | |
| `hoppers` | 옮기는 속도·개수, 빈 호퍼가 다시 보는 간격, 이동 이벤트 | |
| `entity-activation-range` | 플레이어에게서 먼 엔티티를 쉬게 하는 거리(`enabled: false` = 바닐라처럼 쉬지 않음) | 몹(`range`) |
| `entity-tracking-range` | 엔티티가 보이는 거리(`enabled: false` = 바닐라 거리) | 몹(`range`) |
| `merge-radius`, `collisions` | 아이템·경험치가 합쳐지는 거리, 몹끼리 미는 수 | |
| `view` | 월드별 시야·시뮬레이션·보내는 거리(`-1` = `server.properties`). 자세한 규칙은 `docs/api/view-distance.md` | |
| `growth` | 식물이 자라는 속도(%) | 자라는 블록 |
| `block-changes` | 풀 번짐·구리 녹슮·얼음 녹음 같은 변화 속도(%) | 바뀌는 블록 |
| `growth-height` | 선인장·사탕수수·대나무가 저절로 자라는 키 | |
| `tick-rates` | 스포너·창 갱신·주민의 일감 찾기와 침대 확인 주기, 몹이 둘레를 살피는 간격 | 몹(`sensor-interval-percent`) |
| `fishing` | 물고기가 나타나고 찌까지 오는 시간 | |
| `liquids` | 물·용암이 흐르는 속도, 용암 옆의 물 | |
| `explosions` | 폭발에 밀려나는 세기(%) | 맞는 쪽(플레이어는 `player`) |
| `portals` | 네더 차원문을 찾고 만드는 거리. 도착하는 월드의 값을 쓴다 | |
| `nether-roof` | 네더 천장 위에서 허공 피해를 주는 높이 | |
| `frosted-ice`, `treasure-maps` | 살얼음이 녹는 시간, 보물·탐험 지도를 줄지와 같은 곳을 또 가리켜도 되는지 | |
| `entity-save-limit` | 한 청크에 저장하는 수. 넘친 것은 사라지므로 종류를 하나씩 적을 때만 듣는다 | 엔티티 |
| `world-generation` | 평평한 기반암(새로 만드는 청크만) | |

Paper 설정과 이름이 다른 것: `tick-rates.grass-spread: N` 은 `block-changes.by-block.grass_block.speed-percent` 에 100/N 을 적는다. `disable-explosion-knockback` 은 `explosions.by-mob.player.knockback-percent: 0`,
`entity-per-chunk-save-limit` 은 `entity-save-limit.by-mob.<종류>.max-per-chunk`, `max-growth-height.reeds` 는 `growth-height.sugar-cane` 이다. 차원문을 찾는 거리는 128 보다 늘릴 수 없다(다른 region 의 차원문을 못 볼 수 있다).

## 언어
설명 주석과 콘솔 문구는 서버 언어를 따른다. `furnace.properties` 의 `language` 에 적은 언어가 먼저고, 없으면 시스템 언어, 번역이 없는 언어면 영어다.
언어를 바꾸고 다시 켜면 `furnace.yml` 과 `furnace.properties` 에서 Furnace 가 쓴 설명만 바뀐다. `furnace.properties` 는 옛 판이 쓴 문장이 지금 문장과 다르면 그 줄을 그대로 둔다.
다른 언어를 더하려면 서버 폴더에 `furnace-lang/<언어 코드>.properties`(예: `ja.properties`)를 두고 `language=ja` 로 정한다. 문장 이름은 `furnace-server` 의 `furnace-lang/en.properties`,
플러그인 호환 문구는 `furnace-compat-lang/en.properties` 와 같고 한 파일에 함께 적는다. 빠진 문장은 영어로 나온다. `ko.properties` 를 두면 적은 문장만 바뀐다.

## 끄지 않고 바꾸기 (권한 3)
- `/furnace settings` 묶음 목록, `/furnace settings get <묶음이나 키> [in <월드>] [for <종류>]` 값과 그 값을 정한 곳
- `/furnace settings set <키> <값> [in <월드>] [for <종류>]`, `/furnace settings reset <키> …`
- 파일을 직접 고쳤으면 `/furnace settings reload`(`/reload config` 도 함께 읽는다)

플러그인은 `World#settings()`(`WorldSettings`)로 같은 값을 읽고 바꾼다. 플러그인이 정한 값은 파일에 남지 않고 플러그인이 꺼지면 사라진다.

## 새 키 넣기 (개발)
`server/config/game/GameKeys.java` 머리말 순서대로 한 줄과 `furnace-lang` 설명 두 줄을 넣으면 파일·주석·월드별·명령·다시 읽기·API 가 따라온다.
기본값은 아무것도 안 적은 서버의 지금 동작이어야 하고, 품질을 낮추는 값은 기본으로 켜지 않는다. 쓰는 곳은 `level.game().i(GameKeys.키)` 로 읽는다.
다른 서버 설정을 가져와 켜기 전에 적을 때는 `GameSettings.importInto(파일, 값 목록)` 을 쓴다(이미 적힌 자리는 지킨다).
