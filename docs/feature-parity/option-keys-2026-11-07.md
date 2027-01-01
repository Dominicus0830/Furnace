# 설정 키 점검과 규칙 (Q1, 2026-11-07)

도미니코 결정 R4(2026-11-07): "새 옵션은 모두 지원하되 사용자가 ON/OFF 또는 수치로 바꿀 수 있게. 기본값은 바닐라와 같게. 위험한 설정은 경고."
이 문서는 그 규칙과, 지금 있는 `furnace.properties` 키 전부의 표다. 코드의 `OptionKeys`(`furnace-server/.../config/OptionKeys.java`)는 키·형식·기본값만 갖고(범위·설명 칸은 없앴다 — 설명의 원본은 생성되는 `furnace.properties` 주석, 즉 `furnace-lang` 의 `cfg.help.*`),
`OptionKeysTest` 가 표 ↔ 코드 기본값 ↔ 이 문서의 어긋남을 잡는다. 키를 더하면 `OptionKeys` 와 이 표에 한 줄씩 넣는다.

## 1. 규칙

1. **기본값 = 바닐라.** 새 옵션을 안 건드린 서버는 바닐라와 같은 결과를 낸다.
2. **키가 있다.** 모든 새 옵션은 `furnace.properties`(바닐라와 겹치는 것은 `server.properties`)의 키로 ON/OFF 또는 수치를 바꿀 수 있다. 코드 상수나 `-D` 시스템 속성만으로 두지 않는다(`-D` 는 디버그·시험용만).
3. **엄격하게 읽는다.** `true`/`false` 가 아닌 글자, 숫자가 아닌 값, 범위 밖 값은 조용히 기본값으로 돌리지 않고 어느 키가 문제인지 말하며 기동을 멈춘다(`OptionKeys.strictBool` 등). 조정(clamp)해서 쓰는 경우에는 조정했다고 경고한다.
4. **위험하면 경고한다.** 시작 로그에 한 줄씩 `WARN` — 대상: 보안을 푸는 값, 바닐라와 다른 게임 속도, 운영에 맞지 않는 개발용 값(`OptionKeys.audit`).
5. **오타는 알려 준다.** 표에 없는 키는 "무시합니다 — '○○' 를 말한 건가요?" 로 경고한다. 바닐라 키(`server-name` `port` `compression-threshold` `view-distance` `level-name` `level-seed`)는 `server.properties` 가 정하므로 `furnace.properties` 에 쓰면 따로 무시 경고가 나간다.
6. **한 곳에서 보인다.** `/furnace config` 덤프(O2)가 `OptionKeys.all()` 을 읽어 시작 때 적용된 값·기본값·출처를 함께 보여 준다. 키를 만들고 표에 안 넣으면 덤프에서도 빠지고 오타 경고가 잘못 뜬다 — `ConfigToolsTest.everyKeyAnyLoaderReadsIsInTheTable` 가 로더들의 키를 표와 맞춘다.
7. 새 묶음(B5 라이브러리 내려받기, O4 백업·저장 레인, Q2 RCON 상한, Q3·Q5 …)의 키도 같은 규칙: 기본값=바닐라(또는 꺼짐), 표에 한 줄, 위험 값 경고.

## 2. 키 표 (`furnace.properties`)

| 키 | 종류 | 기본값 | 허용 값 | 설명 | 경고 |
|---|---|---|---|---|---|
| `tick-nanos` | 수 | 50000000 | 1 이상 | 한 틱 길이(나노초). 바꾸면 게임 속도가 바닐라와 달라진다 | 50000000 이 아니면 경고 |
| `entity-view-distance` | 수 | 없음(32) | 1 이상 | Furnace 추가 상한: 플레이어가 서로 보이는 거리(청크). 적지 않으면 server.properties `entity-broadcast-range-percentage`·시야·종류별 추적 거리를 따른다 |  |
| `region-section-shift` | 수 | 3 | 1~8 | 동적 region 구역 크기(2^값 청크). 다른 region 까지 띠 2^값×16 블록(3 이면 128, 기본 4 였다 — T-101, 형식 3 마이그레이션이 옛 기본 줄을 옮긴다). 128 이하 반경 읽기만 region 안에서 끝난다: `region-boundary-radii.md` |  |
| `region-merge-radius` | 수 | 1 | 1 이상 | region 합치기 반경(구역 단위) |  |
| `light.async` | ON/OFF | false | true\|false | 빛 계산을 빛 스레드에 맡긴다(T-064, 바닐라 ThreadedLevelLightEngine 방식). 켜면 빛 스레드가 밀릴 때 빛이 한두 틱 늦게 보이고 새 청크 전송이 한 틱 늦다(바닐라 과부하와 같은 성질). 저장은 밀린 빛을 기다린다 |  |
| `light.async-threads` | 수 | 1 | 1 이상 | `light.async` 빛 스레드 수(서버 전체) | `light.async=false` 인데 쓰면 경고 |
| `worldgen.tick-guard` | ON/OFF | false | true\|false | 생성 조절기(T-172, 결정 W-2 기본 꺼짐). 켜면 가장 느린 region 의 최근 1초 TPS < 19 일 때 동시 청크 생성 수를 하나씩 줄이고(1 까지) ≥ 19.8 이면 늘린다(생성 스레드 수까지). 빛 미리 계산 같은 이어 하기는 세지 않는다. TPS 바닥 보호 ↔ 생성 속도. 생성과 무관한 렉(다른 차원의 큰 농장 등)이어도 모든 생성을 1개까지 묶는다. `-Dfurnace.gen.tickGuard` 가 이긴다 |  |
| `entity-activation-range.enabled` | ON/OFF | **true** | true\|false | 엔티티 활성 범위(D11, Spigot·Paper 방식). **기본 켜짐 — 규칙 1(기본=바닐라)의 예외(도미니코 결정 2026-11-14)**. 켜면 먼 몹이 AI·이동을 대부분 쉬어 바닐라와 결과가 다르다. false = 바닐라와 바이트까지 같음 | 켜져 있으면 시작 때 경고 |
| `entity-activation-range.animals` | 수 | 32 | 정수 | 활성 범위: 동물(PathfinderMob·박쥐 등) |  |
| `entity-activation-range.monsters` | 수 | 32 | 정수 | 활성 범위: 적대 몹(Enemy) |  |
| `entity-activation-range.raiders` | 수 | 64 | 정수 | 활성 범위: 습격 몹(Raider) |  |
| `entity-activation-range.misc` | 수 | 16 | 정수 | 활성 범위: 그 밖(아이템·경험치 구슬·화살·구름 등) |  |
| `entity-activation-range.water` | 수 | 16 | 정수 | 활성 범위: 물 동물(WaterAnimal) |  |
| `entity-activation-range.villagers` | 수 | 32 | 정수 | 활성 범위: 주민 |  |
| `entity-activation-range.flying-monsters` | 수 | 32 | 정수 | 활성 범위: 나는 적대 몹(가스트·팬텀) |  |
| `entity-activation-range.wake-up-inactive.animals-max-per-tick` | 수 | 4 | 정수 | 활성 범위: 비활성 동물을 깨우는 수(틱마다 1씩 차오르는 상한) |  |
| `entity-activation-range.wake-up-inactive.animals-every` | 수 | 1200 | 정수 | 활성 범위: 동물이 이 틱보다 오래 비활성이면 깨울 후보 |  |
| `entity-activation-range.wake-up-inactive.animals-for` | 수 | 100 | 정수 | 활성 범위: 깨운 동물이 활성인 틱 |  |
| `entity-activation-range.wake-up-inactive.monsters-max-per-tick` | 수 | 8 | 정수 | 활성 범위: 비활성 적대 몹(습격 몹 포함)을 깨우는 수 상한 |  |
| `entity-activation-range.wake-up-inactive.monsters-every` | 수 | 400 | 정수 | 활성 범위: 적대 몹 깨우기 간격(틱) |  |
| `entity-activation-range.wake-up-inactive.monsters-for` | 수 | 100 | 정수 | 활성 범위: 깨운 적대 몹이 활성인 틱 |  |
| `entity-activation-range.wake-up-inactive.villagers-max-per-tick` | 수 | 4 | 정수 | 활성 범위: 비활성 주민을 깨우는 수 상한 |  |
| `entity-activation-range.wake-up-inactive.villagers-every` | 수 | 600 | 정수 | 활성 범위: 주민 깨우기 간격(틱) |  |
| `entity-activation-range.wake-up-inactive.villagers-for` | 수 | 100 | 정수 | 활성 범위: 깨운 주민이 활성인 틱 |  |
| `entity-activation-range.wake-up-inactive.flying-monsters-max-per-tick` | 수 | 8 | 정수 | 활성 범위: 비활성 나는 적대 몹을 깨우는 수 상한 |  |
| `entity-activation-range.wake-up-inactive.flying-monsters-every` | 수 | 200 | 정수 | 활성 범위: 나는 적대 몹 깨우기 간격(틱) |  |
| `entity-activation-range.wake-up-inactive.flying-monsters-for` | 수 | 100 | 정수 | 활성 범위: 깨운 나는 적대 몹이 활성인 틱 |  |
| `entity-activation-range.villagers-work-immunity-after` | 수 | 100 | 정수 | 활성 범위: 주민이 이 틱 넘게 비활성이고 일하는 중이면 잠깐 활성(0 이하 = 끔) |  |
| `entity-activation-range.villagers-work-immunity-for` | 수 | 20 | 정수 | 활성 범위: 일하는 주민 활성 틱 |  |
| `entity-activation-range.tick-inactive-villagers` | ON/OFF | true | true\|false | 활성 범위: 비활성 주민도 두뇌(일정·기억)를 돌린다. false 면 두뇌 없이 거래 타이머 등만 |  |
| `entity-activation-range.ignore-spectators` | ON/OFF | false | true\|false | 활성 범위: 관전자 주변은 활성으로 만들지 않는다 |  |
| `entity-activation-range.villagers-active-for-panic` | ON/OFF | true | true\|false | 활성 범위: 숨기·습격 전·습격·공황 중인 주민은 5초 활성 |  |
| `merge-radius.item` | 수 | 0.5 | 0 이상(소수) | 아이템 합치기 반경(T-122, spigot.yml 이름, Spigot 식 상자 inflate(r, r-0.5, r)). 0.5 = 바닐라·Paper 기본 | 0.5 가 아니면 경고 |
| `merge-radius.exp` | 수 | -1 | 소수 | 경험치 구슬 합치기 반경(T-122). 0 이하(기본) = 바닐라. 켜면 새 구슬이 반경 안 같은 count 구슬 값을 흡수(Spigot·Paper) | 0 보다 크면 경고 |
| `collisions.max-entity-collisions` | 수 | **8** | -1 이상 | 생물 하나가 한 틱에 미는 수 상한(T-122, Paper Cap Entity Collisions). **기본 8 = Paper 1.21.1 — 규칙 1 의 예외(도미니코 결정 B3-1, 2026-11-14)**. -1 = 제한 없음(바닐라), 0 = 밀지 않음(Paper 와 같은 뜻) | -1 이 아니면 시작 때 경고 |
| `entity-tracking-range.enabled` | ON/OFF | **true** | true\|false | 종류별 추적 거리(T-122, Spigot·Paper). **기본 켜짐 = Paper 1.21.1 — 규칙 1 의 예외(결정 B3-1)**. false = 바닐라(종류마다 clientTrackingRange × 16, 플레이어 512) | 켜져 있으면 시작 때 경고 |
| `entity-tracking-range.players` | 수 | 128 | 0 이상 | 추적 거리(블록): 플레이어. 실제는 min(값 × entity-broadcast-range-percentage/100, 시야 × 16) |  |
| `entity-tracking-range.animals` | 수 | 96 | 0 이상 | 추적 거리: 동물·물 동물·주민(Paper 는 물 동물·주민도 동물 범위) |  |
| `entity-tracking-range.monsters` | 수 | 96 | 0 이상 | 추적 거리: 적대·습격·나는 적대 몹(엔더 드래곤 포함 — Paper 의 드래곤 예외는 닿지 않는 코드) |  |
| `entity-tracking-range.misc` | 수 | 96 | 0 이상 | 추적 거리: 떨어진 아이템·경험치 구슬·그림·아이템 액자 |  |
| `entity-tracking-range.display` | 수 | 128 | 0 이상 | 추적 거리: 디스플레이 엔티티 |  |
| `entity-tracking-range.other` | 수 | 64 | 0 이상 | 추적 거리: 그 밖(화살·탈것·폭발물·갑옷 거치대 등). 0 = 그 종류는 아무에게도 보내지 않음(Paper 와 같다) |  |
| `item-merge.always-into-ticking` | ON/OFF | **true** | true\|false | 아이템을 합칠 때 늘 틱을 도는 쪽으로 모은다(T-122, Spigot·Paper 고정 변경 `if (true \|\| …)`). **기본 켬 — 규칙 1 의 예외(T122-1, 2026-11-15 위임 결정)**. false = 바닐라(적은 쪽을 많은 쪽에) | 켜져 있으면 시작 때 경고 |
| `collisions.skip-unpushable` | ON/OFF | **true** | true\|false | 밀 수 없는 생물(사다리·덩굴에 매달림·관전자 등)은 남을 밀지 않고 cramming 피해도 없음(T-122, Paper "Don't run entity collision code if not needed"). **기본 켬 — 규칙 1 의 예외(T122-1)**. false = 바닐라 | 켜져 있으면 시작 때 경고 |
| `collisions.allow-player-cramming-damage` | ON/OFF | **false** | true\|false | 플레이어가 maxEntityCramming 피해를 받는가(T-122 검토 N1, Paper "Don't apply cramming damage to players", 1/4 굴림은 그대로). **기본 false = Paper — 규칙 1 의 예외**. true = 바닐라 | false 면 시작 때 경고 |
| `damage.invulnerable-window-heal` | ON/OFF | **false** | true\|false | 몹 무적 시간 중 더 센 공격에서 (방어 뒤 최종 피해 - 앞 피해)가 음수일 때 체력이 차는가. true = Paper 1.21.1 버그 그대로, **기본 false = 0 으로 잘라 체력이 늘지 않음**(도미니코 결정 2026-12-19). 바닐라는 방어 앞에서 빼서 음수가 없다 | true 면 시작 때 경고 |
| `lootables.auto-replenish` | ON/OFF | false | true\|false | 전리품 상자 다시 채우기(Paper `lootables.auto-replenish`). 켜면 처음 열어도 표를 남기고 refresh-min~max 뒤 다른 플레이어가 열 때 다시 채운다. false = 바닐라 | 켜져 있으면 시작 때 안내 |
| `lootables.restrict-player-reloot` | ON/OFF | true | true\|false | 털어 간 플레이어는 다시 채운 용기를 또 털지 못한다(Paper) | — |
| `lootables.restrict-player-reloot-time` | 글 | disabled | 시간(12h·2d…)\|disabled | 위 제한이 풀리는 시간. disabled = 영영(Paper 기본) | — |
| `lootables.reset-seed-on-fill` | ON/OFF | true | true\|false | 채울 때마다 씨앗을 0(무작위)으로(Paper) | — |
| `lootables.max-refills` | 수 | -1 | -1 이상 | 다시 채우는 횟수 상한, -1 = 무한(Paper) | — |
| `lootables.refresh-min` | 글 | 12h | 시간 | 다시 채우기까지 최소(Paper Duration: 마지막 글자 d·h·m, 그 밖은 초) | — |
| `lootables.refresh-max` | 글 | 2d | refresh-min 이상 | 다시 채우기까지 최대 | 짧으면 시작 실패 |
| `lootables.retain-unlooted-shulker-box-loot-table-on-non-player-break` | ON/OFF | true | true\|false | 한 번도 안 채운 전리품 셜커 상자를 플레이어 아닌 것이 부수면 아이템에 표를 남긴다(true = 바닐라) | — |
| `region-threads` | 수 | CPU 수 | 1 이상 | region 작업 스레드 수(공유 풀이면 서버 전체, 끄면 차원마다) | 워커가 코어의 2배를 넘으면 경고 |
| `shared-region-pool` | ON/OFF | true | true|false | 모든 차원·추가 월드가 region 워커 풀 하나를 쓴다(Q5). false 면 차원마다 region-threads 개 | -D 와 충돌하면 경고 |
| `region-pool-dim-cap` | 수 | 0 | 0 이상 | 다른 차원 큐에 일이 있을 때 한 차원이 쓸 수 있는 워커 상한(0 = 워커 수−1) | 공유 풀이 꺼져 있으면 쓰이지 않는다고 경고 |
| `region-pool-starve-ticks` | 수 | 2 | 1 이상 | 차원의 가장 이른 일이 이 틱 수만큼 밀리면 그 차원을 먼저 돌린다 | 공유 풀이 꺼져 있으면 쓰이지 않는다고 경고 |
| `io-threads` | 수 | 4 | 1 이상 | 청크 입출력 스레드 수 |  |
| `gen-threads` | 수 | 0 | 0 이상 | 땅을 만드는 스레드 수, 모든 차원이 나눠 쓴다(0 = 자동: 코어 하나를 남긴 수). 다시 켜야 적용 |  |
| `chunk-threads` | 수 | 0 | 0 이상 | 플레이어에게 보낼 청크를 준비하고 압축하는 스레드 수(0 = 자동: 코어 수). 다시 켜야 적용 |  |
| `autosave-ticks` | 수 | 6000 | 1 이상 | 자동 저장 간격(틱) |  |
| `chunk-eviction-grace-ticks` | 수 | 100 | 1 이상 | 쓰지 않는 청크를 내리기 전 유예(틱) |  |
| `spawn-chunk-radius` | 수 | 2 | 0 이상 | 스폰 청크 반경 |  |
| `chunks-per-tick` | auto\|수 | auto | auto 또는 1 이상 | 플레이어당 틱마다 보내는 청크 수. auto = 클라이언트가 알린 만큼(최대 64, 바닐라), 준비된 청크만 배치로. 수 = 그 수로 고정(예전 동작, 예전 기본 16) |  |
| `velocity-secret` | 글자 | (없음) | - | 비어 있지 않으면 Velocity 모던 포워딩을 켠다(프록시와 같은 비밀값) |  |
| `bungeecord` | ON/OFF | false | true|false | BungeeCord 레거시 IP 포워딩. velocity-secret 과 함께 쓸 수 없다 | online-mode 조합 경고 |
| `proxy-required-message` | 글 | (빈 값) | 아무 글 | 프록시를 거치지 않은 접속에 보이는 안내문. 비우면 Paper·Spigot 문구 | |
| `hide-hashed-seed` | ON/OFF | false | true\|false | 클라이언트에 보내는 hashed seed 를 섞는다. 바닐라와 달리 바이옴 경계 색이 조금 다를 수 있다 | |
| `chat.strict-order` | ON/OFF | true | true|false | true(바닐라): 순서가 어긋난 채팅이면 서명 체인을 끊는다. false: 그 메시지만 버린다 |  |
| `chat.unsigned-as-system` | ON/OFF | false | true|false | 채팅을 서명 없는 시스템 메시지로 보낸다(채팅 신고 불가) | true 면 경고 |
| `server-brand` | 글자 | Furnace | - | F3 서버 브랜드와 level.dat ServerBrands |  |
| `announce-sleep-status` | ON/OFF | true | true|false | 자는 사람 수·밤 건너뛰기 액션바 |  |
| `world.tick-when-empty` | auto\|vanilla\|always | auto | auto\|vanilla\|always | 플레이어도 /forceload 도 없는 차원의 몹·블록 엔티티. vanilla=15초 뒤 쉼, always=CraftBukkit·Paper 기본(늘 돎), auto=Bukkit 플러그인이 있으면 always |  |
| `commands.send-namespaced` | ON/OFF | true | true|false | 바닐라 명령의 minecraft:이름 별칭을 접속자 명령 트리·자동완성에 보낸다(Paper 와 같다). false 면 안 보여도 입력하면 실행된다 |  |
| `commands.region-drain` | ON/OFF | true | true|false | 명령 큐가 도는 동안 region 에 보낸 급한 작업을 다음 틱을 기다리지 않고 곧바로 돌린다(전역 틱당 명령 블록 예산 20ms 공유, 넘으면 다음 틱). false 면 region 접근 한 줄이 한 틱씩 걸린다 |  |
| `gravity-block-portal-dupe` | ON/OFF | true | true|false | 엔드 포털로 넘어간 중력 블록(모래·자갈 등)이 제자리에도 놓이는 바닐라 복제 현상. false 면 복제되지 않는다(바닐라와 달라짐) |  |
| `explosion.paper-rules` | ON/OFF | true | true\|false | Paper 만의 폭발 규칙: 반경 0.1 미만 무시, 터진 피스톤 머리의 받침도 파괴, 엔더 드래곤은 본체 기준 피해. false 면 바닐라(vanilla 프리셋) |  |
| `motd-format` | plain|legacy|markup | plain | plain|legacy|markup | server.properties motd 해석 방식(plain=바닐라) |  |
| `messages.whitelist` | text | You are not whitelisted on this server! | 글(& 색 코드, \n 줄바꿈) | 화이트리스트 거절 문구(spigot.yml). 비우면 바닐라 번역 문구 |  |
| `messages.server-full` | text | The server is full! | 글 | 서버가 꽉 찼을 때 문구(spigot.yml). 비우면 바닐라 |  |
| `messages.unknown-command` | text | Unknown command. Type "/help" for help. | 글 | 없는 명령 이름에 보내는 문구(spigot.yml). 비우면 바닐라 오류 |  |
| `messages.outdated-client` | text | Outdated client! Please use {0} | 글({0}=서버 버전) | 옛 버전 접속 거절 문구(spigot.yml). 비우면 바닐라 |  |
| `messages.outdated-server` | text | Outdated server! I'm still on {0} | 글({0}=서버 버전) | 새 버전 접속 거절 문구(spigot.yml). 비우면 바닐라 |  |
| `shutdown-message` | text | Server closed | 글 | 서버를 끌 때 내보내는 문구(bukkit.yml). 비우면 바닐라 |  |
| `allow-end` | ON/OFF | true | true\|false | false 면 엔드 포털이 작동하지 않는다(bukkit.yml settings.allow-end) |  |
| `attribute.max-health.max` | number | 2048 | 1 이상 | 최대 체력 상한(spigot.yml, 바닐라 1024) |  |
| `attribute.movement-speed.max` | number | 2048 | 1 이상 | 이동 속도 상한(spigot.yml, 바닐라 1024) |  |
| `attribute.attack-damage.max` | number | 2048 | 1 이상 | 공격력 상한(spigot.yml, 바닐라 2048) |  |
| `block-updates.disable-noteblock-updates` | ON/OFF | false | true\|false | 소리 블록이 이웃·신호에 반응하지 않는다(paper-global.yml) |  |
| `block-updates.disable-tripwire-updates` | ON/OFF | false | true\|false | 덫줄이 이어지거나 켜지지 않는다(paper-global.yml) |  |
| `block-updates.disable-chorus-plant-updates` | ON/OFF | false | true\|false | 후렴 식물이 모양을 바꾸거나 부서지지 않는다(paper-global.yml) |  |
| `block-updates.disable-mushroom-block-updates` | ON/OFF | false | true\|false | 버섯 블록이 모양을 바꾸지 않는다(paper-global.yml) |  |
| `unsupported-settings.allow-piston-duplication` | ON/OFF | false | true\|false | 피스톤 복제 허용(paper-global.yml). 기본은 막음 |  |
| `fixes.fix-curing-zombie-villager-discount-exploit` | ON/OFF | true | true\|false | 다시 치료해도 할인이 안 쌓임(paper-world-defaults.yml) |  |
| `entities.behavior.phantoms-do-not-spawn-on-creative-players` | ON/OFF | true | true\|false | 창조 모드에게 팬텀 안 생김(paper-world-defaults.yml) |  |
| `entities.behavior.phantoms-only-attack-insomniacs` | ON/OFF | true | true\|false | 잠 안 잔 사람만 겨눔(paper-world-defaults.yml) |  |
| `entities.behavior.player-insomnia-start-ticks` | 수 | 72000 | 0~2147483647 | 팬텀이 오기 시작하는 잠 안 잔 틱(paper-world-defaults.yml) |  |
| `item-validation.resolve-selectors-in-books` | ON/OFF | false | true\|false | 책 속 선택자·점수 풀기(paper-global.yml) |  |
| `moved-too-quickly-multiplier` | 수 | 10 | 0~1.0e9 | 너무 빠른 이동 한도 배수(spigot.yml) |  |
| `moved-wrongly-threshold` | 수 | 0.0625 | 0~1.0e9 | 어긋난 이동 한도, 거리²(spigot.yml) |  |
| `players.disable-saving` | ON/OFF | false | true\|false | 플레이어 파일 저장 끔(spigot.yml) |  |
| `stats.disable-saving` | ON/OFF | false | true\|false | 통계 저장 끔(spigot.yml) |  |
| `advancements.disable-saving` | ON/OFF | false | true\|false | 발전 과제 저장 끔(spigot.yml) |  |
| `misc.max-joins-per-tick` | 수 | 5 | 0~1.0e9 | 틱당 접속 수, 0 = 제한 없음(paper-global.yml) |  |
| `sample-count` | 수 | 12 | 0~1.0e9 | 서버 목록 이름 수(spigot.yml) |  |
| `commands.log` | ON/OFF | true | true\|false | 친 명령 콘솔 기록(spigot.yml) |  |
| `commands.spam-exclusions` | 글 | /skill | 쉼표 목록 | 도배 검사에서 뺄 글머리(spigot.yml) |  |
| `commands.silent-commandblock-console` | ON/OFF | false | true\|false | 명령 알림 콘솔 기록 끔(spigot.yml) |  |
| `messages.kick.authentication-servers-down` | 글 | (빈 값) | 글자 | 로그인 서버에 닿지 못할 때의 문구(& 색 코드). 비우면 바닐라 문구 |  |
| `messages.kick.connection-throttle` | 글 | (빈 값) | 글자 | 너무 빨리 다시 접속할 때의 문구. 비우면 기본 문구 |  |
| `messages.kick.flying-player` | 글 | (빈 값) | 글자 | 비행이 꺼진 서버에서 떠 있어 내보낼 때의 문구. 비우면 바닐라 문구 |  |
| `messages.kick.flying-vehicle` | 글 | (빈 값) | 글자 | 탈것이 오래 떠 있어 내보낼 때의 문구. 비우면 바닐라 문구 |  |
| `messages.no-permission` | 글 | (빈 값) | 글자 | 플러그인 명령 권한이 없을 때의 문구. 비우면 Bukkit 기본 문구 |  |
| `messages.use-display-name-in-quit-message` | ON/OFF | true | true\|false | 나감 알림에 표시 이름을 쓴다(바닐라). false 면 계정 이름 |  |
| `commands.time-command-affects-all-worlds` | ON/OFF | false | true\|false | true 면 /time set·add 가 모든 월드의 시각을 바꾼다 |  |
| `commands.suggest-player-names-when-null-tab-completions` | ON/OFF | true | true\|false | 플러그인 자동완성이 아무것도 안 주면 접속자 이름을 보여 준다 |  |
| `unsupported-settings.perform-username-validation` | ON/OFF | true | true\|false | 접속 이름의 글자·길이 검사(바닐라). false 는 위험하다 |  |
| `misc.compression-level` | 수 | -1 | -1~9 | 패킷 압축 세기 1~9(-1 = 기본 6, 0 = 압축 안 함) |  |
| `netty-threads` | 수 | 0 | 0~1024 | 네트워크 입출력 스레드 수(0 = 자동). 다시 켜야 적용 |  |
| `warn-on-overload` | ON/OFF | true | true\|false | 서버가 밀리면 "Can't keep up" 경고를 남긴다 |  |
| `query.plugins` | ON/OFF | true | true\|false | GS4 조회 답에 플러그인 목록을 싣는다 |  |
| `player-auto-save.rate` | 수 | -1 | -1 이상 | 플레이어 저장 주기(틱). -1 이면 autosave-ticks 를 따른다 |  |
| `console.has-all-permissions` | ON/OFF | false | true\|false | 콘솔이 모든 플러그인 권한을 가진다 |  |
| `user-cache-size` | 수 | 1000 | 1 이상 | usercache.json 에 남기는 이름 수 |  |
| `save-user-cache-on-stop-only` | ON/OFF | false | true\|false | usercache.json 을 끌 때만 쓴다 |  |
| `stats.forced-stats` | 글 | (빈 값) | 글자 | 접속할 때 덮는 통계. 예: minecraft:time_since_rest=0 (쉼표로 여러 개) |  |
| `misc.use-alternative-luck-formula` | ON/OFF | false | true\|false | 전리품 행운 계산을 Paper 의 다른 식으로 한다 |  |
| `minimum-api` | 글 | none | 글자 | 이보다 낮은 api-version 플러그인은 켜지 않는다(예: 1.13). none = 모두 켠다 |  |
| `commands.tab-complete` | ON/OFF | true | true\|false | 명령 목록·자동완성을 접속자에게 보낸다(Spigot `commands.tab-complete`, 음수 = 끔) |  |
| `advancements.disabled` | 글 | (빈 값) | 글자 | 읽지 않을 발전 과제: 이름·네임스페이스·`*`, 쉼표(Spigot `advancements.disabled`) |  |
| `messages.kick.too-many-packets` | 글 | (빈 값) | 글자 | 패킷을 너무 많이 보내 끊을 때의 문구(Paper `packet-limiter.kick-message`) |  |
| `log-villager-deaths` | ON/OFF | true | true\|false | 주민 죽음 기록(spigot.yml) |  |
| `log-named-deaths` | ON/OFF | true | true\|false | 이름 붙은 개체 죽음 기록(spigot.yml) |  |
| `confirm-interrupt` | ON/OFF | false | true|false | 콘솔 Ctrl+C 를 두 번 눌러야 종료 |  |
| `confirm-interrupt-seconds` | 수 | 5 | 1~60 | 두 번째 Ctrl+C 를 기다리는 초 |  |
| `connection.read-timeout-seconds` | 수 | 30 | 1~3600 | 읽기 무응답 제한(초) |  |
| `connection.throttle-millis` | 수 | 4000 | -1~86400000 | 같은 IP 재접속 제한(Paper `bukkit.yml` `settings.connection-throttle`). 0·-1 끔, 127.0.0.1 과 Velocity·BungeeCord 뒤는 제한 없음 |  |
| `limits.chat-length` | 수 | 256 | 1~256 | 채팅 최대 글자 수(바닐라 256) |  |
| `limits.command-length` | 수 | 256 | 1~256 | 명령 최대 글자 수(바닐라 256) |  |
| `limits.use-window-ms` | 수 | 300 | 0~60000 | 이 밀리초 안에 온 우클릭 요청이 9개를 넘으면 버림(Paper `spam-limiter.incoming-packet-threshold`, 0 = 바닐라, 제한 없음) |  |
| `limits.tab-spam` | 수 | 500 | 0~1000000 | 자동완성 요청을 모아 받아 주는 수, 1초에 20개씩 다시 참(Paper `spam-limiter.tab-spam-limit`, 0 = 바닐라). 관리자는 빼 준다 |  |
| `limits.recipe-spam` | 수 | 20 | 0~1000000 | 조합법 놓기 요청을 모아 받아 주는 수, 1초에 20개씩 다시 참(Paper `spam-limiter.recipe-spam-limit`, 0 = 바닐라) |  |
| `limits.packet-overrides` | 글 | 빈 값 | `이름=초당개수/초/drop·kick`, 쉼표 | 패킷 하나마다의 속도 제한(Paper `packet-limiter.overrides`) |  |
| `limits.book.page-bytes` | 수 | 2560 | 0~1000000 | 고친 책의 크기를 재는 한 쪽 바이트(Paper `item-validation.book-size.page-max`, 0 = 바닐라) |  |
| `limits.book.total-percent` | 수 | 98 | 30~100 | 쪽마다 더 허용하는 비율(Paper `item-validation.book-size.total-multiplier` 0.98) |  |
| `connection.bytes-per-second` | 수 | 8388608 | 0 이상 | 접속 하나가 1초에 보낼 수 있는 바이트, 압축을 푼 뒤(0 = 바닐라, 제한 없음) |  |
| `connection.bytes-burst` | 수 | 33554432 | 8388608 이상 | 접속 하나가 한꺼번에 보낼 수 있는 바이트, 압축을 푼 뒤 |  |
| `limits.item.display-name` | 수 | 0 | 0~1000000 | 아이템 표시 이름 글자 수 상한(0 = 바닐라, 상한 없음) |  |
| `limits.item.item-name` | 수 | 0 | 0~1000000 | 아이템 기본 이름 글자 수 상한(0 = 상한 없음) |  |
| `limits.item.lore-line` | 수 | 0 | 0~1000000 | 아이템 설명 한 줄 글자 수 상한(0 = 상한 없음) |  |
| `limits.item.book-page` | 수 | 0 | 0~1000000 | 책 한 쪽 글자 수 상한(0 = 상한 없음) |  |
| `limits.item.book-author` | 수 | 0 | 0~1000000 | 책 저자 글자 수 상한(0 = 상한 없음) |  |
| `proxy-protocol` | ON/OFF | false | true|false | PROXY 프로토콜(HAProxy v1/v2) 헤더로 실제 클라이언트 주소를 받는다 | trusted 가 비면 경고 |
| `proxy-protocol.trusted` | 목록 | (없음) | IP/CIDR,... | PROXY 헤더를 받아 줄 앞단 주소(비면 모두 — 위험) |  |
| `plugins.fail-fast` | ON/OFF | false | true|false | 플러그인이 하나라도 실패하면 서버 시작을 멈춘다 |  |
| `plugins.data-root` | 경로 | (없음) | - | 플러그인 데이터 폴더 뿌리(비면 plugins/<이름>/) |  |
| `plugins.dev-mode` | ON/OFF | false | true|false | 개발 모드 — 플러그인 핫 리로드를 허용한다 | true 면 경고 |
| `plugins.dev-mode.auto-reload` | ON/OFF | false | true|false | 개발 모드에서 jar 가 바뀌면 자동으로 다시 읽는다 |  |
| `worlds.autoload` | 목록 | (없음) | 이름,... | 시작 때 불러올 추가 월드 |  |
| `worldgen-hooks.overworld` | 키 | (없음) | namespace:path | 오버월드에 걸 플러그인 월드젠 훅(비면 바닐라, `docs/api/worldgen-hooks.md`) |  |
| `worldgen-hooks.the_nether` | 키 | (없음) | namespace:path | 네더에 걸 플러그인 월드젠 훅(비면 바닐라) |  |
| `worldgen-hooks.the_end` | 키 | (없음) | namespace:path | 엔드에 걸 플러그인 월드젠 훅(비면 바닐라) |  |
| `world-storage.overworld` | 키 | (없음) | namespace:path | 오버월드 청크·엔티티·POI 를 둘 플러그인 저장 백엔드(비면 바닐라 .mca, 없는 키면 시작 안 함, `docs/api/storage-backends.md`) |  |
| `world-storage.the_nether` | 키 | (없음) | namespace:path | 네더 저장 백엔드(위와 같다) |  |
| `world-storage.the_end` | 키 | (없음) | namespace:path | 엔드 저장 백엔드(위와 같다) |  |
| `player-storage` | 키 | (없음) | namespace:path | playerdata·stats·advancements 를 둘 플러그인 저장 백엔드(비면 바닐라 파일, 없는 키면 시작 안 함) |  |
| `world-generator.overworld` | 키 | (없음) | 플러그인[:id] | 오버월드(기본 월드)의 생성기 플러그인 — bukkit.yml `worlds.<이름>.generator` 와 같은 뜻(T-219, 비면 바닐라) |  |
| `world-generator.the_nether` | 키 | (없음) | 플러그인[:id] | 네더(기본 월드)의 생성기 플러그인 — bukkit.yml `worlds.<이름>.generator` 와 같은 뜻(T-219, 비면 바닐라) |  |
| `world-generator.the_end` | 키 | (없음) | 플러그인[:id] | 엔드(기본 월드)의 생성기 플러그인 — bukkit.yml `worlds.<이름>.generator` 와 같은 뜻(T-219, 비면 바닐라) |  |
| `world-biome-provider.overworld` | 키 | (없음) | 플러그인[:id] | 오버월드(기본 월드)의 바이옴 공급자 플러그인 — bukkit.yml `worlds.<이름>.biome-provider`(T-219, 비면 바닐라) |  |
| `world-biome-provider.the_nether` | 키 | (없음) | 플러그인[:id] | 네더(기본 월드)의 바이옴 공급자 플러그인 — bukkit.yml `worlds.<이름>.biome-provider`(T-219, 비면 바닐라) |  |
| `world-biome-provider.the_end` | 키 | (없음) | 플러그인[:id] | 엔드(기본 월드)의 바이옴 공급자 플러그인 — bukkit.yml `worlds.<이름>.biome-provider`(T-219, 비면 바닐라) |  |
| `enchantments.disabled` | 목록 | (없음) | id,... | 끌 마법부여 id(예: minecraft:mending) |  |
| `io-uring` | ON/OFF | false | true\|false | 리눅스 io_uring 으로 접속을 받는다(못 쓰면 경고 후 epoll/NIO) |  |
| `rcon.max-clients` | 수 | 16 | 1 이상 | RCON 동시 연결 수 상한 | 낮추거나 올리면 경고(StartupWarnings) |
| `rcon.max-clients-per-ip` | 수 | 4 | 1 이상 | RCON 주소 하나당 동시 연결 수 상한 | 위와 같음 |
| `rcon.max-fails-per-connection` | 수 | 5 | 1 이상 | RCON 연결 하나당 인증 실패 허용 수 | 위와 같음 |
| `rcon.max-fails-per-ip` | 수 | 10 | 1 이상 | RCON 주소 하나당 60초 인증 실패 허용 수 | 위와 같음 |
| `metrics.prometheus.enabled` | ON/OFF | false | true\|false | Prometheus 형식 메트릭을 HTTP GET /metrics 로 내보낸다 |  |
| `metrics.prometheus.bind` | 글자 | 127.0.0.1 | 주소 | 메트릭 HTTP 바인딩 주소 | 루프백이 아닌데 토큰이 없으면 경고 |
| `metrics.prometheus.port` | 수 | 9225 | 0~65535 | 메트릭 HTTP 포트(0 = 빈 포트) |  |
| `metrics.prometheus.token` | 글자 | (없음) | - | 비어 있지 않으면 Bearer 토큰이 맞아야 응답 |  |
| `metrics.jmx.enabled` | ON/OFF | false | true\|false | 같은 값을 JMX MBean 으로 등록 |  |
| `idle-pause.empty-seconds` | 수 | 0 | 0~86400 | 접속자가 없으면 이 초 뒤 게임 틱을 멈춘다(0 = 끔, 바닐라) | 켜면 경고 |
| `idle-pause.flush-caches` | ON/OFF | true | true\|false | 일시정지할 때 캐시를 비운다 |  |
| `backup.interval-minutes` | 수 | 0 | 0~525600 | 주기 백업 간격(분, 0 = 끔) | 5분 미만이면 경고 |
| `backup.directory` | 경로 | (없음) | - | 백업 폴더(비면 backups) |  |
| `backup.keep` | 수 | 10 | 0~100000 | 남길 백업 수(0 = 지우지 않음) | 0 이면 경고 |
| `backup.format` | 글자 | zip | zip\|folder | 백업 형식 |  |
| `backup.compression` | 글자 | stored | stored\|fast | 백업 zip 안의 파일 압축(stored = 다시 압축 안 함) |  |
| `backup.skip-if-no-players` | ON/OFF | true | true\|false | 접속자가 없었으면 백업을 건너뛴다 |  |
| `backup.hold-timeout-seconds` | 수 | 10 | 1~600 | 백업 기준점에서 저장을 기다리는 최대 초 |  |
| `plugins.compat.bukkit` | ON/OFF | true | true\|false | Bukkit·Paper 플러그인(plugin.yml) 호환 어댑터 — 끄면 plugin.yml jar 를 읽지 않는다(호환 모듈이 있을 때) |  |
| `plugins.compat.nms.enabled` | ON/OFF | true | true\|false | Bukkit 호환 플러그인을 올릴 때 NMS·CraftBukkit 이름 변환(CraftBukkit 버전 접미사 v1_21_R1 풀기)을 한다 — 끄면 그런 플러그인은 그 이름에서 실패한다 |  |
| `plugins.compat.nms.strict` | ON/OFF | false | true\|false | 미지원 NMS·CraftBukkit 심볼을 쓰는 Bukkit 호환 플러그인은 불러오지 않는다(끄면 그 호출만 실행 때 실패하고 나머지는 돈다). 판정은 플러그인 jar 만 훑는다 — `libraries:` 클래스는 로드 때 같은 변환기를 거쳐, 정의할 수 없는 클래스는 그 클래스에서 실패한다(12-04 PR 692) |  |
| `plugins.compat.nms.missing-class-log` | 글자 | summary | summary\|each | 플러그인이 리플렉션으로 찾다 이 서버에 없는 NMS 클래스를 알리는 방식 — summary 는 모아서 플러그인마다 한 줄(개수·앞 5개 이름), each 는 켜는 중·켠 뒤 모두 이름마다 WARN 한 줄(플러그인 개발자가 어느 이름에서 실패하는지 볼 때). ProtocolLib 처럼 여러 이름을 차례로 시도하는 플러그인은 Paper 에서도 같은 실패라 대개 정상 |  |
| `plugins.compat.nms.version-package` | 글자 | plain | plain\|versioned | 플러그인이 읽는 CraftBukkit 패키지 이름 — plain 은 Paper 처럼 접미사 없음, versioned 는 Spigot 처럼 v1_21_R1 을 붙인다(두 이름 모두 클래스는 풀린다) |  |
| `plugins.compat.nms.spigot-mappings` | 글자 | download | download\|files\|off | Spigot 이름으로 컴파일된 NMS 플러그인(매니페스트에 `paperweight-mappings-namespace: mojang` 이 없는 jar)의 NMS 이름을 Mojang 이름으로 바꿔 올린다(H7d). download: 그런 플러그인이 있을 때만 Mojang·Spigot 매핑을 처음 한 번 받아 캐시에 둔다. files: 받지 않고 아래 키의 파일을 쓴다. off: 바꾸지 않는다(그 NMS 호출은 실패) |  |
| `plugins.compat.nms.spigot-mappings.files` | 글자 | (빈칸) | 경로 구분자로 이은 세 파일 | files 모드의 Mojang server.txt, Spigot 클래스 csrg, Spigot 멤버 csrg 경로 |  |
| `plugins.chunk-tickets.max-per-plugin` | 수 | 16384 | 1~100000000 | 플러그인 하나가 청크 티켓으로 붙잡을 수 있는 청크 수 상한(겹침 포함) |  |
| `plugins.compat.config.paper-default-separator` | ON/OFF | false | true\|false | 플러그인이 `options().pathSeparator` 를 바꿨을 때 `addDefault` 기본값 트리를 Paper 처럼 언제나 '.' 로 쪼갠다(끄면 플러그인이 정한 구분자) | 잘못된 값은 기동 거부 |
| `plugins.compat.permissions-file` | 텍스트 | permissions.yml | 파일 경로 | Bukkit 플러그인 호환: 서버 권한 파일(Paper `bukkit.yml` `settings.permissions-file`). 서버 폴더 기준, 없으면 빈 파일을 만든다. `Server#reloadPermissions` 도 이 파일을 다시 읽는다 | 빈 값은 기본 |
| `plugins.update-folder` | 텍스트 | update | 폴더 이름 | `plugins/` 아래 업데이트 폴더. 시작할 때 같은 이름 플러그인 jar 를 바꾼다(Paper `settings.update-folder`) | 빈 값은 끔 |
| `plugins.compat.permissions-before-plugins` | ON/OFF | true | true\|false | 서버 권한 파일을 플러그인 권한보다 먼저 올린다(Paper `paper-global.yml` `misc.load-permissions-yml-before-plugins`). 끄면 플러그인을 다 켠 뒤 읽는다 | 잘못된 값은 기동 거부 |
| `plugins.async-threads` | 글자 | platform | platform\|virtual | Furnace 플러그인 비동기 실행기(`asyncExecutor`·`PluginTasks.async`)의 스레드. platform: 이름 붙은 플랫폼 스레드 풀 `Furnace Async Thread - N`(Paper 비동기 스케줄러 모양), virtual: 가상 스레드(JDK 21 pinning 위험). 접속 전·구성 이벤트는 이 값과 상관없이 `User Authenticator #N` (T-034, 결정 D1) | 잘못된 값은 기동 거부 |
| `plugins.compat.scheduler.async-threads` | 글자 | platform | platform\|virtual | Bukkit 비동기 작업을 도는 스레드. platform: 이름 붙은 플랫폼 스레드 풀(Paper 모양), virtual: 가상 스레드 | 잘못된 값은 기동 거부 |
| `plugins.compat.libraries` | 글자 | needed | needed\|all\|off | Paper 가 싣는 라이브러리(Guava·Adventure·SnakeYAML·Brigadier 등)를 호환 플러그인 클래스가 쓸 때만(needed)·호환 플러그인이 있으면 전부(all) 받아 공유 로더에 붙인다(H4 묶음 B, `docs/api/plugin-libraries.md`). Guava·SnakeYAML 은 서버 jar 에 실려 받지 않고 꺼낸다 | 잘못된 값은 경고 후 needed |
| `plugins.compat.libraries.mojang` | ON/OFF | true | true\|false | Brigadier·authlib·DataFixerUpper 를 Mojang 저장소에서 받는다 | off 인데 적혀 있으면 경고 |
| `plugins.compat.libraries.declared` | ON/OFF | true | true\|false | 호환 플러그인 plugin.yml 의 libraries 를 Paper·Spigot 처럼 받는다 |  |
| `plugins.libraries.enabled` | ON/OFF | false | true\|false | 플러그인 설명 파일의 libraries 를 Maven Central 에서 받아 붙인다 | 켜면 안내 |
| `plugins.libraries.offline` | ON/OFF | false | true\|false | 캐시에 있는 라이브러리만 쓴다(Furnace·호환 플러그인 내려받기 모두) | 내려받기가 모두 꺼졌는데 적혀 있으면 경고 |
| `plugins.libraries.transitive` | ON/OFF | true | true\|false | 라이브러리의 compile/runtime 의존까지 받는다 | 위와 같음 |
| `plugins.libraries.require-checksum` | ON/OFF | false | true\|false | 체크섬 기록이 없는 jar 는 받지 않는다 | 위와 같음 |
| `plugins.libraries.cache` | 경로 | (없음) | - | 받은 라이브러리 폴더(비면 plugins/.libraries) |  |
| `plugins.libraries.timeout-seconds` | 수 | 30 | 1~600 | 라이브러리 요청 하나의 제한 시간(초) |  |
| `plugins.libraries.max-size-mb` | 수 | 64 | 1~1024 | 라이브러리 파일 하나의 크기 상한(MB) |  |
| `config-version` | 수 | 1 | 1 이상 | 설정 파일 형식 버전. 키 이름이 바뀌면 서버가 파일을 옮기고 이 값을 올린다(원본은 `.bak`) | 서버보다 새 버전이면 경고 |
| `config.preset` | 글자 | none | none\|vanilla\|performance | 파일에 없는 키를 프리셋 값으로 채운다(파일에 적은 키가 이긴다) |  |
| `jvm.check` | ON/OFF | true | true\|false | 기동 때 Java 버전·힙·GC 옵션을 점검해 경고한다 |  |
| `console.jline` | ON/OFF | true | true\|false | 콘솔 줄 편집·자동완성·기록(터미널이 아니면 자동으로 꺼진다) |  |
| `console.history-size` | 수 | 500 | 0~100000 | 콘솔 명령 기록 줄 수(0 = 파일에 저장 안 함) |  |
| `language` | 글자 | auto | auto\|en\|ko | 서버 메시지(콘솔 로그·콘솔 명령 결과) 언어. auto = 실행 환경 언어를 따른다. -Dfurnace.language·환경변수 FURNACE_LANGUAGE 가 있으면 그쪽이 이긴다. 번역이 없으면 영어 |  |
| `connection.<단계>.packets-per-second` | 수 | 200 | 0~1000000 | 접속 단계(`handshake` `status` `login` `configuration` `play`)별 초당 패킷 평균 상한, 0 = 제한 없음 | 0 이면 경고 |
| `connection.<단계>.packets-burst` | 수 | 400 | 1~10000000 | 단계별 순간 패킷 상한 | |
| `connection.<단계>.max-frame-bytes` | 수 | 단계별(play 2097152) | 16~2097152 | 단계별 한 패킷 최대 크기, 넘으면 조정 | 조정 시 경고 |
| `connection.<단계>.timeout-seconds` | 수 | login 30, 나머지 0 | 0~86400 | play 를 뺀 단계별 제한 시간(초) | |

접두 가족(이름만 다르다): `spawn.limit.<분류>` · `spawn.player-limit.<분류>`(몹 스폰 상한), `plugins.log-level.<플러그인>`(JUL 수준 이름, 틀린 값은 경고하고 무시), `dimension-seed.the_nether` / `dimension-seed.the_end`(비우면 주 월드 시드 — 바닐라), `world-generator.name.<월드 이름>` · `world-biome-provider.name.<월드 이름>`(플러그인[:id] — 그 이름의 추가 월드를 Bukkit `createWorld` 가 생성기·공급자 없이 만들 때 쓴다, bukkit.yml `worlds.<이름>.generator`·`biome-provider` 와 같은 뜻, T-222. 이름은 대소문자까지 같아야 하고 한글 이름은 `\uXXXX` 로 적는다 — Properties 형식).

## 3. R4 대상 항목별 점검 결과

| 번호 | 항목 | 켜는 곳 | 상태 |
|---|---|---|---|
| 47 | zstd 지역 파일 | `server.properties` `region-file-compression=zstd` (바닐라 키, 값 `deflate`/`gzip`/`lz4`/`none`/`zstd`) | 키 있음. 기본 `deflate`. zstd 면 시작 로그에 "바닐라·Paper 는 읽지 못한다" 경고 |
| 63 | 채팅 신고 끄기 | `chat.unsigned-as-system` | 키 있음, 기본 false, true 면 경고 |
| 64 | 순서 어긋난 채팅 킥 끄기 | `chat.strict-order` | 키 있음, 기본 true(바닐라) |
| 95 | 서버 브랜드 · 잠자기 메시지 · Ctrl+C 확인 | `server-brand` · `announce-sleep-status` · `confirm-interrupt`(+`confirm-interrupt-seconds`) | 키 있음, 기본은 바닐라 |
| 97 | 주기 백업 | (아직 없음) | O4 에서 구현 — 이 규칙대로 키와 표 한 줄을 함께 넣는다 |
| 103 | 길이 한도 | `limits.chat-length` `limits.command-length` `limits.item.*` | 키 있음, 기본은 바닐라(채팅·명령 256, 아이템 상한 없음) |
| 104 | PROXY 프로토콜 | `proxy-protocol` · `proxy-protocol.trusted` | 키 있음. **이번에 추가:** trusted 가 비면 경고 |
| N2 | 접속 단계별 한도 | `connection.<단계>.*` · `connection.read-timeout-seconds` | 키 있음. **이번에 추가:** 속도 제한/로그인 시간 제한을 0 으로 끄면 경고 |
| B5 | 라이브러리 내려받기 | (아직 병합 전) | 규칙에 따라 키(기본 꺼짐)와 표 한 줄을 넣는다 |

### 이번에 고친 것
- **오타 키 경고 신설.** `ConnectionLimits.knownKeys()` 는 "오타 경고용"이라고 적혀 있었지만 쓰는 곳이 없었다. 이제 모든 키가 한 표에 모여 기동 때 확인한다.
- **플러그인 키 엄격화.** `plugins.fail-fast` `plugins.dev-mode` `plugins.dev-mode.auto-reload` 는 `Boolean.parseBoolean` 이라 `ture` 같은 오타가 조용히 `false` 가 됐다. 다른 키처럼 잘못된 값이면 키 이름을 밝히며 기동이 멈춘다.
- **경고 추가:** `proxy-protocol` trusted 없음, `plugins.dev-mode`, `tick-nanos` ≠ 50000000, 패킷 속도 0, 로그인 제한 시간 0.

### 키가 아닌 것(남긴 것)
- `-Dfurnace.sharedRegionPool`(S4 공유 풀) — Q5 에서 키 `shared-region-pool`(기본 true)로 올렸다. `-D` 는 되돌리기 스위치로 남아 파일 값보다 우선한다(`shared-scheduler-default-2026-11-07.md`).
- `-Dfurnace.console.colors` `-Dfurnace.timer.spin` `-Dfurnace.network.compressionLevel` `-Dfurnace.region.compressionLevel` `-Dfurnace.io.backlogLimit`, 그리고 `furnace.watch` 등 월드젠 디버그용 `-D` — 성능 조정·디버그용으로 키를 만들지 않는다. 운영자가 바꿔야 할 일이 생기면 규칙 2 에 따라 키로 올린다.

## 4. `spawn-animals=false` / `spawn-npcs=false` 바닐라 대조

바닐라 1.21.1 서버 바이트코드(`tools/vanilla-data/server-1.21.1`, `javap -c`)와 다시 대조했다.
- `DedicatedServerProperties` 가 `spawn-animals`·`spawn-npcs` 를 읽고, `DedicatedServer.isSpawningAnimals()`·`areNpcsEnabled()` 가 그 값을 돌려준다.
- 소비처는 `ServerLevel.shouldDiscardEntity(Entity)` 하나다: `!isSpawningAnimals() && (e instanceof Animal || e instanceof WaterAnimal)` 이면 지우고, 아니면 `!areNpcsEnabled() && e instanceof Npc` 이면 지운다. 나머지는 `false`.
- Furnace `ChunkLevel.shouldDiscardEntity` 는 같은 논리다(Animal·WaterAnimal, 그리고 `Npc` 인 `Villager`·`WanderingTrader`). 틱 루프에서 이미 있는 개체를 지우는 위치도 같다.
- 결론: **바닐라와 결과가 같다**(결정: 같으면 OK). 바꾼 것 없음.
