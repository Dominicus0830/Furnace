# 1.20.1 설정: 넣지 않은 Paper·Spigot·Bukkit 항목 (확인만, 결정할 것 없음)

2026-12-27. Paper 1.20.1 이 만드는 기본 설정 파일을 통째로 가져와 보고 남은 것이다. 나머지는 furnace.properties 나 furnace.yml 에 넣었다.

## 바닐라 결과를 바꾸거나 악용을 허용해서 뺀 것
- `unsupported-settings.allow-grindstone-overstacking`·`allow-headless-pistons`·`allow-permanent-block-break-exploits`: 복제·파괴 악용을 열어 준다.
- `unsupported-settings.fix-invulnerable-end-crystal-exploit`: 바닐라 동작을 바꾼다.
- `max-tick-time.entity`·`max-tick-time.tile`: 시간이 넘으면 엔티티·블록 처리를 건너뛰어 결과가 달라진다.
- `entities.spawning.per-player-mob-spawns`: 바닐라 몹 수 계산을 쓴다. 플레이어별 상한은 furnace.yml 에 따로 있다.
- `entities.spawning.duplicate-uuid`·`scan-for-legacy-ender-dragon`: Paper 만의 저장 파일 손질이다.
- `entities.spawning.filter-bad-tile-entity-nbt-from-falling-blocks`·`filtered-entity-tag-nbt-paths`: Paper 만의 악용 막기 거름망이다. 보안 점검에서 따로 본다.
- `environment.disable-teleportation-suffocation-check`: 기본(검사함)이 바닐라다.
- `misc.strict-advancement-dimension-check`·`use-dimension-type-for-custom-spawners`·`fix-entity-position-desync`: Paper 만의 손질로 기본이 바닐라다.

## Furnace 구조에 없는 것
- `chunk-system.worker-threads`·`gen-parallelism`·`chunk-loading-basic`·`chunk-loading-advanced`(보내기 속도 빼고): Furnace 는 자체 청크 스레드와 `chunks-per-tick` 을 쓴다.
- `misc.redstone-implementation`: 다른 구현은 갱신 순서를 바꾼다.
- `misc.light-queue-size`·`region-file-cache-size`·`chat-threads`·`use-map-color-cache`·`chunk-gc`: Paper·Spigot 내부 구조용 값이다.
- `environment.optimize-explosions`·`hopper.cooldown-when-full`: Paper 의 성능 요령이고 Furnace 는 자기 방식이 있다.
- `chunks.max-auto-save-chunks-per-tick`·`player-auto-save.max-per-tick`: Furnace 는 시간 예산과 플레이어별 시간표로 나눠 저장한다.
- `chunks.flush-regions-on-save`: server.properties `sync-chunk-writes` 가 같은 일을 한다.
- `unsupported-settings.compression-format`: 저장 압축은 server.properties `region-file-compression` 이 정한다.
- `spam-limiter.tab-spam-increment`·`recipe-spam-increment`: `limits.tab-spam`·`limits.recipe-spam` 값으로 같은 효과를 낸다.
- `spigot.yml commands.replace-commands`: 명령 구현이 하나라 바꿀 것이 없다.
- `settings.player-shuffle`: 처리 순서를 섞으면 결과가 매번 달라진다.

## 그 기능 자체가 없는 것
- `timings.*`: Paper timings 가 없다(Furnace 는 플러그인별 측정이 있다).
- `watchdog.early-warning-*`·`settings.restart-on-crash`·`restart-script`·`messages.restart`: 자동 재시작과 /restart 가 없다.
- `plugin-profiling`·`deprecated-verbose`·`debug`·`verbose`·`logging.deobfuscate-stacktraces`: Spigot·Paper 진단용 값이다.
- `console.enable-brigadier-completions`·`highlighting`, `commands.fix-target-selector-tag-completion`: 콘솔 꾸밈·보정 값이다.
- `item-validation.book.title`: 패킷이 이미 128자로 자른다.
- `spawn.keep-spawn-loaded-range`: 바닐라 고정 범위를 쓴다(켜고 끄기는 있다).
- `scoreboards.*`(저장·플러그인 추적·비플레이어 점수·이름 색): 바닐라 점수판 규칙을 따른다.
- `collisions.enable-player-collisions`: `/team` 의 collisionRule never 로 끈다.
- `collisions.send-full-pos-for-hard-colliding-entities`: Paper 만의 전송 손질이다.
- `below-zero-generation-in-existing-chunks`·`hopper-can-load-chunks`: 옛 월드 손질과 호퍼의 청크 불러오기는 지원하지 않는다.
- `markers.tick`: 표식 엔티티는 틱마다 하는 일이 없다.
- `feature-seeds.generate-random-seeds-for-all-features`: 시드는 `seeds.features` 에 직접 적는다.

## 하나 바뀐 기본 동작
- 표지판을 눌러 실행한 명령의 결과 문구가 누른 사람에게 더는 보이지 않는다(바닐라와 같게). furnace.yml 의 `misc.show-sign-click-command-failure-msgs-to-player: true` 로 실패 문구를 보이게 할 수 있다.
