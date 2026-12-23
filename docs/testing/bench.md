# 벤치 소스셋과 실행기 (T-002 / O15 T-O15-03)

벤치는 `furnace-server/src/bench/java` 에 둔다. `src/test` 가 아니다. 평소 `:furnace-server:test` 에는 들어가지 않으므로 시험 요약에 "건너뜀"이 섞이지 않는다(옛 `assumeTrue(furnace.bench)` 약 16곳을 없앴다 — 이동한 벤치 파일 기준).

## 실행
```
./gradlew -PskipOracle=true :furnace-server:bench                                # 전부(약 8분)
./gradlew -PskipOracle=true :furnace-server:bench --tests '*RegionTickBench*'    # 하나만
./gradlew -PskipOracle=true :furnace-server:bench --tests '*RegionTickBench*' -Dfurnace.bench.scene=clock -Dfurnace.bench.ticks=600
```
- 명령줄의 모든 `-Dfurnace.*` 는 벤치 JVM 으로 그대로 넘어간다. 속성 이름은 `furnace.bench.*` 하나다(`furnace.profile`·`furnace.profile.nostruct`·`furnace.profile.pristine` 은 `furnace.bench`·`furnace.bench.nostruct`·`furnace.bench.pristine` 으로 바뀌었다).
- `PristineHashBench`·`NoiseIdentityBench` 는 T-003 에서 `src/bench` 로 옮겼고 `furnace.profile` 대신 bench 작업으로 돈다(`-Dfurnace.bench=true` 를 따로 줄 필요 없음).
- `furnace.sweep` 은 벤치가 아니라 옵트인 정합 시험(`ChunkSweepParityTest`, `src/test`)이라 그대로다.
- 소스셋 클래스패스에는 `src/main` 과 `src/test` 출력이 들어 있다. 같은 패키지 이름을 쓰므로 패키지 비공개 멤버·시험 도우미에 닿는다.
- 시험(`test`)은 `compileBenchJava` 에 의존한다 — 벤치를 돌리지는 않지만 컴파일이 깨지면 바로 알린다.

## 고정된 JVM 옵션 (`furnace-server/build.gradle.kts`)
| 옵션 | 이유 |
|---|---|
| `-Xms3g -Xmx3g` (`-Pbench.heap=…` 로 변경) | 힙 크기가 GC 빈도를 바꿔 틱 시간이 흔들린다 |
| `-XX:+UnlockDiagnosticVMOptions -XX:+DebugNonSafepoints` | 없으면 JFR 이 자기 시간을 엉뚱한 줄에 몰아 준다(O08 실측: 가짜 36% 가 실제 0.1%) |
| `-XX:FlightRecorderOptions:stackdepth=512` | 기록 스택 깊이. 읽을 때도 `jfr print --stack-depth 400` 을 준다(기본 5 면 단계 분류가 전부 "기타") |
| `-Dfurnace.tickstats=true` (`-Pbench.tickstats=false` 로 끔) | `Regionizer.STATS` 가 `static final` 이라 JVM 시작 때 켜야 한다. 꺼져 있으면 `RegionTickBench` 의 단계별 시간(phases)이 전부 0 으로 찍혔다 |
| `furnace.bench=true`, `furnace.bench.outDir`, `furnace.bench.commit` | 벤치 표시·JSON 위치·기준 커밋 |

`tickstats` 는 단계 사이 `nanoTime` 몇 번을 더 부른다(틱당 한두 µs). 켠 채 재는 것이 기본이고, 끈 값과 비교하려면 `-Pbench.tickstats=false`.

## JSON 출력
`build/bench/<벤치>[-<변형>].json`. 도우미 `org.domi.furnace.server.bench.BenchReport`. 공통 칸: `commit`, `bench`, `variant`, `scene`, `seed`, `jvm{version,vm,cpus,maxHeapBytes,os,args}`. 나머지는 벤치가 넣는다: `tick_mean_ms`·`tick_p50_ms`·`tick_p95_ms`·`tick_max_ms`, `allocBytesPerTick`, `phase_*_ms`, `hash` 등(단위는 키 끝).
지금 JSON 을 내는 벤치: `RegionTickBench`, `PlayerWalkTickBench`, `MultiDimensionTickBench`, `EntityPerfBench`, `SceneLibraryBench`(장면마다 `SceneLibrary-<이름>.json`). 나머지 벤치는 아직 `printf` 줄만 낸다(새 벤치와 고치는 벤치부터 `BenchReport` 로).

벤치 JVM 에는 JaCoCo 에이전트를 붙이지 않고(`-Pcoverage` 와 무관) G1 을 명시한다. `allocBytesPerTick` 은 결정적 값이 아니다: 걷는 장면에서 같은 커밋 연속 4회가 825K~1014K(±15%)였다. 게이트로 쓰려면 T-005 에서 예열·반복 규칙을 먼저 잰다.

**절대 시간으로 CI 를 막지 않는다**(`docs/ci.md`, O15 4.2절). 같은 커밋의 같은 벤치가 ±7~15% 흔들린다. 게이트는 해시·틱당 할당 같은 결정적 값만 후보다(T-005 에서 측정 먼저).

## `RegionTickBench` 의 바뀐 점
- 기본이 **실서버 모양 이벤트 입구**다: 플러그인 이벤트 처리기가 0개여도 `hasSubscribers` 확인을 한다(`GameEvents.NONE` 이면 건너뛰어 레드스톤 장면이 약 5% 싸게 나왔다 — O08 반론 B). 옛 길로 재려면 `-Dfurnace.bench.realEvents=false`. **이전 숫자와 직접 비교하지 말 것.**
- 속성(`scene`, `nospawn`, `runtick` 등)을 시작 때 한 번만 읽는다. 틱·게임규칙 질의마다 `System.getProperty` 를 부르던 비용(O07 이 지적한 `isRaining` 2.5%)이 사라진다.
- 틱당 region 스레드 할당 바이트(`allocBytesPerTick`)를 잰다.
- `tickstats` 가 꺼져 있으면 경고를 찍는다.

## `ManyPlayersTickBench` 와 전후 견주기 (`tools/bench/ab.py`)
진짜 접속자 수백 명의 region 틱을 잰다. 플레이어 틱 길을 고치는 PR 이 접속자를 느리게 하는지 볼 때 쓴다(`docs/compat/plugin-made-player-2026-12-23.md` 7장).
```
python3 tools/bench/ab.py <바꾸기 전 나무> <바꾼 나무> --bench ManyPlayersTickBench --rounds 3 -D furnace.bench.players=300,500
```
- 장면 `furnace.bench.layout`: `crowd`(모두 한 region, 서로 보인다 — 패킷이 사람 수의 제곱), `spread`(10명씩 1024 블록 간격 — region 이 여럿이고 청크 틱이 대부분).
- 값은 region 스레드의 CPU 시간·할당과 `tickstats` 의 플레이어 처리·보임 단계다. 소켓 쓰기는 들지 않는다. 플레이어 길만 보려면 `phasePlayer_*` 를 본다.
- 차례는 A B B A 이고 실행마다 새 JVM 이다. 두 자리에 같은 나무를 주면 흔들림을 잰다. **B/A 의 차이가 '흔들림' 보다 작으면 아무 말도 할 수 없다** — 바퀴 수를 늘린다.
- `-D furnace.bench.driven=1` 은 월드 밖의 플러그인 플레이어를 그만큼 만든다(`DrivenPlayer` 가 실린 상태 — 설계 7장의 C).

## 공용 장면 라이브러리 (T-003)
장면 라이브러리(`docs/testing/scenes.md`)의 벤치 모드는 `SceneLibraryBench`(`--tests '*SceneLibraryBench*'`). `NoiseIdentityBench`·`PristineHashBench` 는 `src/bench` 로 옮겼다: `NoiseIdentityBench` 의 장면 부분(`configs`·`positions`·`hashColumn`·`hashRouter`·`record`)은 시험 소스 `world/gen/NoiseIdentityScene` 로 떼었고(평소 시험 `SceneLibraryTest` 의 `noise-quick` 이 쓴다), 타이밍·`main`·전체 판 금 파일 비교(`identityHash`)만 남았다. 옛 `NoiseIdentityGoldenTest` 는 `noise-quick` 으로 합쳤다.

## 아직 옮기지 않은 것
- `-Dfurnace.bench=true` 로 시험 클래스 안에서 도는 비교 벤치(`PaletteWireParityTest`·`AnvilBulkDecodeParityTest`·`ChunkSnapshotCompactCopyTest`·`RegionDeflateOutsideLockTest`·`EnterPlayAsyncLoadTest`·`ClimateYGateParityTest`)는 정합 시험과 한 클래스라 그대로 둔다(`bench` 작업이 아니라 `test` 에서 `-Dfurnace.bench=true` 를 줘야 돈다).
- 벤치 JSON 나머지 9개, `tools/bench/` JFR 도우미 스크립트 이관, `bench.yml`(야간·수동)은 T-005 와 후속.
