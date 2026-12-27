# 최적화·기능 개선 TASK 목록 (1차 2026-11-12, 2차 O13 2026-11-13)

`docs/audit/optimization-review-plan.md` 의 검토 프로세스(D1 보고서 → D2 반론 → D3 답변 → D4 판정)를 거친 결과다. 기준 커밋은 `07dec3da` 이다. 근거 보고서는 프로젝트 공유 폴더 `furnace/reviews/opt-review/` 에 있다(`O00`~`O15`, 반론 `wave1-rebuttal-core.md`·`wave1-rebuttal-sim.md`·`wave1-rebuttal-api.md`, 각 보고서 끝의 "답변" 절).

코디네이터는 이 표대로 구현 스레드를 연다. 구현 PR 은 기존 규칙대로 독립 검토 → CI `test` → 병합 순서를 따른다. O13(호환·NMS·패킷)은 2차로 따로 검토해 6장에 덧붙였다(2026-11-13, 기준 커밋 `14767c19`). 2차 판정으로 바뀐 1차 행(T-013·016·033·035·040·041·042·059)은 그 자리에서 고쳤다.

## 0. 읽는 법

- **우선순위**: P0 = 이득이 크거나 정확성·안정성 문제이고 위험이 낮음, 지금 연다. P1 = 다음 차례. P2 = 이득은 있으나 급하지 않음. M = 측정 먼저(측정 TASK 결과로 구현 여부를 다시 판정). H = 보류(결정·선행 대기).
- **증명**: 성능 TASK 는 "결과 동일 증명법"이 있어야 한다. 대부분 `T-001 IdentityKit` 위에서 증명하므로, 증명 의존 TASK 는 T-001 병합 뒤에 시작한다(표의 "의존" 칸).
- **모델**: 1순위 규칙(설계·성능·복잡한 서버 로직 = Opus high, 일반 구현 = Sonnet medium~high, 문서·단순 = Haiku low).
- **상태**: `진행` = 이미 구현 스레드가 열림, `병합` = 끝남.
- 판정 기호: 채택 / 수정 채택(반론·답변으로 범위나 숫자가 바뀜) / 측정 먼저 / 보류 / 기각.

## 1. 판정 요약

- 보고서 15개, 제안 약 190개. 반론 3개, 원 검토자 답변, 2라운드 1건(채팅 실행기).
- 반론과 답변으로 **숫자가 내려간 것**: 플레이어 배열(O05-01) −60% → 약 −30%, 장식 레인 다이어트(O04-02) −35~50% → 실측 −13~18%, 청크 압축 레벨(O03-05)은 청크 풀이 포화될 때만 이득.
- **전제가 틀려 고친 것**: 채팅 이벤트는 netty 루프가 아니라 전역 스레드에서 발화한다(O12-03). 실제 `.mca` 는 다시 압축하면 64~74% 로 줄어든다(O14-13 크기 전제 철회). region 구역 shift 4→2(r1)는 띠가 64블록이 되어 피뢰침 POI(128) 때문에 결과 동일이 깨진다(O01-01, s2r1 철회).
- **측정으로 확인한 것**: 무작위 틱 마스크 −17%, 주민 산책 창 −60%, 유체 −60%(반론 B 교대 A/B). 이벤트 구독 확인 비용은 벤치가 `GameEvents.NONE` 을 써서 안 보였을 뿐, 처리기 0개에서도 레드스톤 장면 약 5% 다.
- **원인을 확정한 것**: 처음 접속 때 재직렬화 폭주(O00-05)는 버려진 본문의 98.8% 가 이웃 청크의 빛 가장자리 밀기 때문이다. 청크당 직렬화 3.6번, 풀 작업의 63% 가 낡아 버려진다.
- **기각**: O05-X1 방송 패킷 한 번 인코딩 공유(측정상 더 느림), Deflater/Inflater 재사용(이득 0), O07-11 변경 방송 비트맵(레드스톤·유체 A/B 이득 없음), O08-12 호퍼 쉬기, O10 측정 기각 가설 7개, O14-23 오프라인 키 받기 생략(채팅 세션 결과가 바뀔 수 있어 로그만 줄임).

## 2. 이미 열린 정확성·안정성 작업 (검토 중 발견, TASK 목록 전에 시작)

| ID | 내용 | 출처 | 모델 | 상태 |
|---|---|---|---|---|
| F1 | 시야 모양을 바닐라 원형(+1 테두리)으로. vd16 1089 → 1021청크 | O03 C1 | Opus high | 진행 |
| F2 | region 명령 1틱 지연으로 #tick 함수가 초당 6.7회 → 20회 (도미니코 승인 방식, O11 7절, 반론 C 위험 3개) | O11-01 | Opus high | 진행 |
| F3 | 엔티티 충돌에 보트·셜커 등 엔티티 모양과 월드 보더 모양 넣기(noCollision·오르기 경로 포함) | O05 C1 | Opus high | 진행 |
| F4 | 속성 계산 순서, `B.isTag` /reload, 정적 난수 스레드 안전(createFor 위에서), LookAtPlayerGoal 조건, `Activity.hashCode` 두뇌 순서 | O05 C2·C4, O06 C2·C3, 반론 B C-B1 | Sonnet high | 진행 |
| F5 | 블록 모양이 바뀌면 몹 길 다시 찾기 + 공간 색인 | O06 C1 + P-O06-06 | Opus high | 진행 |
| F6 | `spawnChunkRadius` 게임 규칙을 읽어 플레이어 없는 스폰 청크 장치 돌리기 | O08 | Sonnet high | 진행 |
| F7 | `/save-all` 이 전역 스레드를 막지 않게(RCON `save-all flush` 완료 순서 시험 필수) | O14-10 | Opus high | 진행 |
| H1 | Bukkit 이벤트 다리 6종(BlockPlace 등) 잇기 + NOT_FIRED 낡음 방지 시험 | O12 H1 | Sonnet high | 진행 |
| T-O15-01 | RandomSource 주인 열쇠 씨앗 이음매 | O15, O05 C3 | Sonnet high | 병합(#272) |
| F9 | PR #230(A16-01): 플레이어 아닌 엔티티 `getLocation`·`getHealth`·`isValid` 가 감싸개 만든 시점 값(O13 C1). 충돌 풀림(11-13) → 병합만 남음 | O13 C1, 반론 2차 | — | 병합 대기 |
| F8 | **C-L1** region 합치기·나누기(`ChunkLevel.absorb`·`splitTo`)가 처리 전 빛 검사 집합과 방송 전 `lightChanges` 를 옮기지 않음. 재현: 합친 뒤 발광석 칸 블록빛 0(바닐라 15), 빛 갱신 패킷 6개 사라짐, 나눈 뒤 14. 고침: `absorb` 는 검사 집합을 순서대로 이어 붙이고 `lightChanges` 를 OR, `splitTo` 는 청크 기준으로 나눔. 시험: 세 경우 + 실제 Regionizer 합치기 경로 하나 | O07 빛 풀 설계 5장(`O07MergeLightProbe`) | Sonnet high | 시작 대기 |

## 3. TASK 표

### 3.1 공용 기반 (먼저)

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-001 | P0 | 기반 | IdentityKit: 차분 도우미(시드 로그·변이 점검), SceneHash 금 파일 비교, 결정성 자기 점검, PacketTape, 옛 구현 오라클 수명 규칙. 장면마다 새 JVM 또는 되감기(정적 id·난수) | O15 T-O15-02, #272 노트 | 성능 TASK 대부분의 증명 수단. 금 파일 갱신 = 독립 검토 승인 + PR 사유(도미니코 승인) | M | Opus high | — | 시험 소스만 (진행) |
| T-002 | P0 | 기반 | bench 소스셋·JSON 출력·속성 이름 통일, 벤치 기본을 실서버 모양 이벤트 입구로(`GameEvents.NONE` 이면 구독 확인 비용이 안 보임 — X1 호퍼 수치도 해당), JFR `DebugNonSafepoints`·stackdepth 고정, `RegionTickBench` phases 0 고치기(`-Dfurnace.tickstats`), `ChunkGenBenchmark` CI 게이트(CI 약 14.7초 절약) | O15 T-O15-03, O00, O08 JFR 지적 | 측정 신뢰도 | S~M | Sonnet high | — | build.gradle, 벤치 |
| T-003 | P1 | 기반 | 공용 장면 라이브러리(엔티티·유체·폭발·피스톤·몹 AI·월드젠 장식 포함 해시 `SharedPipelineBench`, 빛 장면 셋 `O07LightProbe` crater24·roof48·lamps400) | O15 T-O15-04, O05-14, O04-18, O06-15 | 증명 장면 | M | Sonnet high | T-001 | 시험 소스 |
| T-004 | P1 | 기반 | region-section-shift 2·3 시험 가능하게(지금 시험 World 는 16·4만) + `TestServers.core` 워커 수 | O15 T-O15-06, region-stall-check | O01-01 결정 전 필요 | S | Sonnet medium | — | 시험 도우미 |
| T-005 | P2 | 기반 | `bench.yml` 수동 실행(workflow_dispatch), 성능 게이트는 결정적 계수(해시·틱당 할당량)만. 할당량 안정성 측정 먼저 | O15 T-O15-09, 결정 C2 | 회귀 방지 | S | Sonnet medium | T-002 | .github |

### 3.2 코어 런타임 (O00~O05)

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-010 | P0 | OPT | `biomeZoomSeed` 를 매번 SHA-256 하지 말고 (seed, hasSeed, zoomSeed) 불변 묶음을 setter 에서 계산 | O00-01, 반론 A 9.1 | 32명 새 땅 할당 24% 제거. 자명 동일 + 단위 시험 | S | Sonnet high | — | ServerCore, World |
| T-011 | P0 | STR | 재직렬화 폭주: 이웃 빛 가장자리가 본문 캐시를 비우지 않게. ① 미리 직렬화를 이웃 4개 빛 붙인 뒤로 미루기 먼저, ② 블록/빛 부분 캐시 분리는 그 뒤 측정 | O00-05(계수 확정), 반론 A 9.3 | 8명 첫 접속 TPS 11.3 → 회복, 직렬화 3.6회/청크 → 약 1. 증명: 봇이 받은 청크 해시 = 서버 청크 해시 | M | Opus high | T-001 | World, ChunkColumn, ChunkLevel |
| T-012 | P0 | STR | 빛 묶음: 빛 층 게으른 할당·균일 층 공유(O07-05, O02-02 흡수) → 디스크 청크 저장 빛 읽기(O02-01, `attachPrecomputed` 가장자리 밀기 유지) → `pushEdge` 균일 구역 건너뛰기(O07-06) | O07-05·06, O02-01·02, O00-07, 반론 A 3.1, O02 답변 | 청크 빛 메모리 −96%(실서버 약 0.9GB+), 디스크 로드 CPU −45%, G1 최장 정지 원인 후보. 증명: 빛 SHA-1 같음(이웃 내림·편집·다시 올림, "저장 뒤 이웃이 올라와 번졌는데 다시 저장 안 된 청크" 장면) | L | Opus high | T-001 | light/, ChunkLight, anvil |
| | | | **위험(보고 필수)**: 가장자리 밀기를 유지하면, 가장자리가 어긋난 채 저장된 월드(가져온 월드 등)에서 바닐라가 디스크 빛을 그대로 쓰는 경우 Furnace 는 이음매를 더 밝게 고칠 수 있다. 바닐라 1.21.1 이 이웃 적재 때 가장자리를 전파하는지 원문으로 먼저 확인하고, 다르면 바닐라 쪽으로 맞추거나 도미니코에게 보고한다. 빛 장면에서 `markLightChanged`·청크 조회가 빛 시간의 약 75%(O07 답변) — 박싱 제거를 이 TASK 에 포함 | | | | | | | | |
| T-013 | P1 | STR | 송신 경로: 플레이어별 MPSC 큐 + 한 버퍼 인코딩, 큐에 Runnable 입구를 둬 ConnectionHandler 이벤트 루프 작업 26곳을 같은 순서로 | O03-01·02, 반론 A·C 3.3, O03 답변 | 50명×엔티티 200 서버 루프 CPU −69%, 나가는 바이트 동일(PacketTape) | M | Opus high | T-001, ProtocolLib 순서 계약 = `wave2-rebuttal-compat.md` 2장 A~D 를 수용 기준으로(넣는 입구가 `deferInsideListener` 를 큐보다 먼저 봄, 탭·다리는 루프에서 패킷 단위, `Nested` 는 큐 원소로, 넣을 때 인코딩하지 않음). 증명 PacketTape 5장면(안 바꿈·바꿈·리스너 안 보내기·묶음·취소 후 묶음 + 뒤따르는 메타데이터). 측정에 ProtocolLib 변형(T-075) | ConnectionHandler, Player |
| T-014 | P1 | STR | **(읽기 지연은 끝, 12-23: 다른 청크의 밀린 저장을 앞지름. 저장 256개 뒤 읽기 가운데 9~24ms)** 저장 IO: 인코딩·압축 레인 밖(05 → 03) → 청크 단위 쓰기 대기(Paper RegionFileIOThread 식, 04) | O02-03·04·05, O02 답변 순서 | .mca 저장 256개 뒤 읽기 300~404ms → 112~131ms | M~L | Opus high | T-001 | world/storage, anvil |
| T-015 | P1 | OPT | 팔레트 바로 쓰기 도우미: 전송 직렬화(O00-06) + 저장 펼치기 제거(O02-07) | O00-06, O02-07, 반론 A 9.1 | 저장 86~144µs·391KB/청크, 전송 팔레트 unpack 할당 37%. 증명: 바이트 동일 | M | Sonnet high | T-001 | ChunkSection 직렬화 |
| T-016 | P1 | OPT | 플레이어 목록을 차원별 배열로(바닐라처럼 도착 순 append, 리스폰 순서 확인) + 전체 접속자 도착 순 배열(Bukkit `getOnlinePlayers()` 순서가 지금 CHM 해시 순 = 정확성 C5, Paper 는 접속 순. T-074 가 이 배열을 씀) → 청크 격자 플레이어 색인(O05-02) | O05-01·02, O00-03, 반론 A K2 | 실서버 꼴 약 −30%, 격자까지 가야 나머지. 바닐라 순서로 정확성 K2 함께 해결 | M | Opus high | T-001 | World |
| T-017 | P1 | OPT | 추적기 `playerMoved` 후보 줄이기 | O05-03 | E2000×P32 틱당 1.5~5ms. 상태 변화 집합 동일 증명 | M | Opus high | T-001 | entity/view |
| T-018 | P1 | STR | 충돌 수집 재작성(섹션 단위·공기 섹션·cave_air·모양 할당 제거, 모양 목록 순서 보존) | O05-07, O00-10 소 3000 장면 | 충돌 몫 −50% 가설(몹 틱 −8%). 옛/새 수집기 무작위 대조 | L | Opus high | F3, T-001 | ChunkLevel, Entity |
| T-019 | P1 | OPT | **(`ownerOf` 끝, 12-23: 구역 표 `LongTable`)** 작은 안전 묶음 A(스케줄러·청크): 곧 될 머리 당겨 꺼내기(O01-03, 스케줄러 CPU −21%), `ownerOf` 이중 조회·박싱·해시 겹침(O01-05②, O00-15), O02-05·06·13·14, O03-03(암호 인코더 배열)·06(직렬화 버퍼 −25%)·13 | 반론 A 7장 T1 | 각 S. 증명 각 항목 | S×여럿 | Sonnet high (O01-05 는 Opus high) | — | sched, world, net |
| T-020 | P1 | OPT | 작은 안전 묶음 B(월드젠·엔티티): 장식 레인 다이어트(O04-02·03, 실측 −13~18%), 엔드 불필요 단계(O04-06·07, −26% 해시 동일), O04-08, O05-05·09(문자열 태그 조회 상수화)·10·12 | 반론 A T1, O04 답변 | NoiseIdentityBench·SharedPipelineBench 해시 | S×여럿 | Sonnet high | — | world/gen, entity |
| T-021 | P1 | OPT | 월드젠 M: 구조물 높이·바닥 열을 기둥 단위로(O04-04), 기후 R-트리 부분 거리 캐시(O04-05), 그 뒤 O04-12 | O04-04·05·12 | 오버월드 CPU 7.3%·9.4%, 네더 13.9%(DebugNonSafepoints 로 낮춘 지분). 해시 | M | Opus high | — | world/gen |
| T-022 | P1 | ADD | 워치독 조기 경고(Paper early-warning, **기본 켬 — 도미니코 확정**) + O01-09 가장 큰 region 몫 | O01-08·09 | 운영 | S | Sonnet medium | — | ServerWatchdog |
| T-023 | P1 | OPT | 기동: AppCDS 자동 보관(start.sh·start.bat·문서, −23~25%), RSA 키·HttpClient 지연(O14-02), `BiomeFeatureData.load`·`BlockRegistry.load` 이진 사본·지연(O14-04 재측정 순위), 생성기 만들기 병렬(O04-19) | O14-01·02·04, O04-19, 반론 C 5.1 | 다시 켜기 3.4초 → 2.6초 안팎 | M | Sonnet high | — | start.sh, ServerCore |
| T-024 | **P1**(2차 B2 올림) | OPT | **(끝, 12-23: 물어본 자리만 그때 계산 — 배경 계산·고리 파일이 필요 없어짐)** 요새 고리: 월드를 열자마자 배경 계산(O04-17) + 다시 켠 월드용 고리 파일(O00-08, 키 = 시드·생성기·데이터 팩 해시). 2차 조건: 계산을 `computeIfAbsent` 안에서 하지 않기, 파일 없는 다시 켜기는 Done 뒤 시작 | O04-17, O00-08, 반론 A 9.5, 2차 B2 4장 | 새 월드 기동 CPU 57% 가 고리. 2차 시제품: 새 월드 Done 8.1 → 5.6초, 무조건 배경 계산하면 다시 켜기 2.4 → 3.1초 회귀. 결과 동일(같은 계산) | M | Opus high | — | world/gen 구조물 |
| T-025 | P2 | FIX+ | 설정 키: zlib 레벨(기본 6 유지, O02-09), 청크 프레임 압축 레벨 키 공개(기본 6, O03-05), 역압 최대값 기준(O02-06 측정 먼저) | O02-06·09, O03-05 | 운영자 선택 | S | Sonnet medium | — | config |

### 3.3 측정 TASK (결과로 다시 판정)

| T-ID | 우선 | 무엇을 재나 | 근거 | 모델 | 다시 판정할 것 |
|---|---|---|---|---|---|
| M-01 | M | region 구역 s4r1·s3r1·s2r2 실측: 봇 32명 흩어짐 MSPT·합치기/나누기 횟수·`splitLocked` 잠금 시간, 8코어 장면 포함 | O01-01, 반론 A 1.1, **도미니코: 실측 뒤 결정** | Opus high | 결정 1 |
| M-02 | **끝남(2차 B2)** → T-110·T-111 | CPU 예산·스레드 지도: 생성이 region 틱을 굶김(32명 생성 77 → 43청크/초, 가장 느린 TPS 16~17), 리눅스 스레드 우선순위 무시, 두 차원 동시 | O00-04, 반론 A 3.6, O04-01·09·10 | Opus high | 적응 제한 설계, 생성 스레드 기본값(결정 8), 장식 레인 병렬화(O04-01) |
| M-03 | M | 힙 지배자 트리(`[I` 1.84GB 의 주인), 스냅샷 수명 | O00-07, 반론 A 9.4 | Sonnet high | T-012 다음 메모리 TASK |
| M-04 | M | 직렬화 결과 캐시: 기준·"전송 직전 큐 비우기"·대안 B(쉬는 region drain 차례) 3방 A/B | O03-07, O03 답변 | Opus high | 소유 규칙 예외 여부 |
| M-05 | M | 청크 풀 포화 장면에서 압축 레벨 4 대 6, libdeflate | O03-05, 결정 3·4 | Sonnet high | 결정 3·4 |
| M-06 | M | 퇴출 훑기(O01-06 + O02-12 하나로), O02-08·15, O03-04·08·09·14, O04-10·11·13, O05-04·06·08·11·13 | 반론 A T8 | Sonnet high | 각 항목 |
| M-07 | M | region POI 읽기 반경 목록 문서화(K3) + 안 올라온 청크 POI(K1, 바닐라 `getOrLoad` 가 디스크를 읽음 — O01 이 확인) → P-O01-11 차원 단위 POI 읽기 색인(L, 정확성 수정) 설계 | 반론 A K1·K3, O01 답변 | Opus high | P-O01-11 구현 |

### 3.4 API·운영·내용 (O09~O12, O14)

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-030 | P0 | OPT | `inventory_changed` 트리거: 슬롯 변경 한 번에 세기 한 번 + 아이템 id 색인 | O10-01, 반론 C 3.5 | 370µs → 약 1µs. 옛 매처와 차분 시험 | S~M | Sonnet high | — | ConnectionHandler.fireInventoryChanged (T-033 보다 먼저) |
| T-031 | P0 | FIX+ | 로그 롤오버 gzip 을 잠금 밖·비동기로 | O14-12 | 100MB 1.4초 동안 모든 로깅 스레드 멈춤 제거 | S | Sonnet medium | — | LatestLogAppender |
| T-032 | P1 | OPT | Bukkit 이벤트 다리 전역 잠금 제거(다리 칸) + 게으른 이벤트 내용 도우미(O12-07·O08-07 공통) | O12-01, 반론 C 3.6 | 다리 이벤트 처리량 1M/s 상한 제거 | S+M | Sonnet high | H1 | EventBridge (O13 파일) |
| T-033 | P1 | OPT | 이벤트 구독 시 칸 전체 변환: ① 패치 변환 캐시(먼저) ② 지연 스냅샷(T-032 도우미 뒤). 수용 기준에 어댑터 포함: `InventoryResultMappings.container()` 의 즉시 `snap.contents()` 복사를 없애고 스냅샷 참조를 쥐어 칸별로 읽기, 시험 "처리기가 `getItem(3)` 만 읽으면 다른 칸은 변환 0"(O13 6-2·P-O13-09(c)) | O09-01, O09 답변 | 54칸 스냅샷 23.5µs → 1/20~1/200(가설, A/B) | S+M | Sonnet high | T-030, T-032 | 메뉴·이벤트 |
| T-034 | P1 | STR | 서버 접속 이벤트(AsyncPlayerPreLogin·Configure)를 플러그인 비동기 실행기에서 분리 + 실행기 기본값(결정 D1) | O12-02 | 가상 스레드 pinning 452ms → 1ms | M | Opus high | — | plugin |
| T-035 | P1 | STR | 채팅: 연결별 순서 사슬 하나(chat·chat_command·chat_command_signed·chat_session_update 4패킷). 채팅은 사슬에서, 명령은 전역에 넘기고 전역 람다 반환까지 `whenComplete` 로 기다림(join 금지), 큐 상한, 세션 갱신 중간 시험 | O12-03, O11-07, 반론 C 3.3 2라운드 합의, 결정 D2 | 플러그인 블로킹 채팅 처리기가 전역(시간·명령·RCON·#tick)을 막지 않음 | M | Opus high | T-034, T-013 의 순서 계약. `tap.inbound` 는 루프에서 도착 순으로, 사슬에 넘기기 전에(ProtocolLib 받는 리스너 2b-3 이 Paper 처럼 보게, `wave2-rebuttal-compat.md` 2장 D) | ConnectionHandler:476·536·641-688 |
| T-036 | P1 | FIX+ | 백업 zip 의 지역 파일 압축 옵션(`backup.compression`, 기본은 결정 D3: STORED 면 CPU −99%·크기 +40~55%, parallel 선택지) | O14-13 + O02-11, 반론 A·C 3.4 | 400MB 11.6초 → 0.69초(STORED) | S | Sonnet medium | — | maintenance/backup |
| T-037 | P1 | OPT | 플러그인 레시피 등록 일괄 + 방송 합치기 | O10-03 | 등록마다 1.3ms·2.3MB + 108KB 전원 재전송 제거 | S | Sonnet high | — | recipe |
| T-038 | P1 | ADD | 컨테이너 API: 블록·엔티티 컨테이너 접근(O09-17) → 임의 메뉴 모양 창 열기·`createInventory` 확장·openMerchant(O09-11, 결정 D16) | O09-11·17 | /invsee·가상 모루·작업대 플러그인 | M→L | Sonnet high → Opus high | 결정 D16 | furnace-api, menu |
| T-039 | P1 | OPT | 명령 후속(F2 뒤): `execute as/at @e` 리전 단위 묶기(O11-02), 선택자 색인·무관 리전 방문 제거(O11-03·04, 측정 먼저) | O11-02~04, 도미니코 O11 결정 | 엔티티 100개 100ms | M | Opus high | F2 | command/exec |
| T-040a | **P0** | FIX+ | 리스너 통째 탈락 막기 + 보호 이벤트: ① `registerEvents` 가 `NoClassDefFoundError` 로 실패할 때만 ASM 으로 리스너 바이트를 읽어 매개변수 클래스가 풀리는 `@EventHandler` 만 `MethodHandles.privateLookupIn` 으로 등록(정상 경로 그대로), 빠진 처리기 이름·없는 클래스를 경고에(A-2) ② 보호 6종 Bukkit 클래스·다리: `EntityExplode`, `BlockPistonExtend/Retract`, `BlockSpread`, `BlockForm`, `ProjectileHit` + `EntityChangeBlock` 발화 지점 확인 | P-O13-06·07, C3·C4, 반론 2차 0장 1·2번 | 어댑터 Bukkit 이벤트 클래스가 92개뿐이라 하나만 없어도 같은 리스너의 `BlockBreak`·`PlayerInteract` 처리기까지 사라짐. 보호 플러그인이 폭발·피스톤 그리핑을 못 막음. 증명: 없는 클래스 + 있는 클래스 한 리스너 시험, 이벤트마다 취소·필드 반영 시험(H1 틀) | S~M | Sonnet high | #306(T-032) 병합 직후(같은 파일 충돌만) | EventBridge, Mappings, SimplePluginManager |
| T-040b | P1 | ADD | 많이 쓰는 이벤트 클래스·다리: 순서는 jar 훑기 결과(T-079 A-1). 서버가 이미 발화하는 약 20종(`PlayerPickupItem`·`PlayerItemConsume`·`EntityTarget`·`ServerListPing`·`PlayerAdvancementDone`·`PlayerSwapHandItems`·`PlayerFish`·포털·침대·탈것·길들이기·번식·`PlayerEditBook`·탑승 등) 먼저, 아이템 손상·화로·거래·전리품·BlockDropItem 처럼 발화 지점이 없는 것은 O09 쪽 TASK 와 함께(결정 D17) | O09-12, O10-A2·A4, O12, P-O13-06, 반론 C 3.9 | 호환 | M×여럿 | Sonnet high | T-040a | 발화 지점, Mappings |
| T-040c | P2 | ADD | 없는 Paper 이벤트 껍데기 클래스(처리기 목록만, `NOT_FIRED`): 플러그인 본문이 `instanceof`·`new`·`getHandlerList()` 로 직접 쓰는 경우용. 대상은 A-1 보고로 실제 쓰인 것부터. API 이름·서명만 쓰고 코드는 옮기지 않음 | P-O13-07, 반론 2차 6장 D3 | 호환 | M | Sonnet high | T-040a, T-079 | compat 이벤트 |
| T-041a | P2 | ADD | Bukkit 레시피 API 클래스·등록·조회(Shaped·Shapeless·Cooking 4종·Stonecutting·Smithing 2종·`RecipeChoice.MaterialChoice`), 변환 한 점 `Compat.recipe`, `Server.addRecipe` 는 묶음 등록(T-037) 위에서. 한 인자 `addRecipe` 의 재전송 여부는 1.21.1 Paper 로 확인(최신 main 은 안 보냄) | O10-A1, O13 6-3, 반론 2차 3장 | 호환 | M | Sonnet high | T-037 | compat (org.bukkit.inventory) |
| T-041b | P2 | ADD | `RecipeChoice.ExactChoice` 를 Paper 와 같은 한계로(결정 D18) | O10-A1 | 호환 | M | Sonnet high | T-041a, 결정 D18 | compat |
| T-042 | P2 | OPT | 클래스로더 이름 색인(다른 플러그인 jar 찾을 때 CNFE 만들기 제거, 60~90µs → 0.05µs), `PluginTasks.guard` 구간을 프로파일러 꺼짐 때 생략, `PluginClassLoader.findOwn` 의 `synchronized jar()` 잠금 줄이기(P-O13-10(c), 병렬 클래스 적재 장면을 측정에 추가) | O12-05·04 | 플러그인 60개 서버 | S×2 | Sonnet high / medium | — | plugin/library |
| T-043 | P2 | OPT | `PlayerAdvancements` 공유 표·비트집합·지연 진행(저장 파일 키 순서 재현 조건) | O10-02 | 플레이어당 647KB·접속 1.16ms. 시제품 측정 먼저 | M | Opus high | M | advancement |
| T-044 | P2 | FIX+ | 운영 묶음: 비동기 로그(`discardingThreshold=0`·`neverBlock=false`·halt 때 비우기), 메트릭·단계 지표(O00-13·O01-09·O03-12·O14-16 하나로), 진단 명령 묶음(반론 C 3.7), OOM 동작(결정 D13), 바닐라 데이터 없을 때(결정 D14), 설정 다시 읽기(결정 D15) | O14-11·16·17·18·22, 반론 C 3.7 | 운영 | M | Sonnet medium | — | config, metrics |
| T-045 | P2 | ADD | Spigot 설정 `advancements.disabled`·`*.disable-saving`(기본 꺼짐, 결정 D19) | O10-A5 | 호환 | S | Sonnet medium | 결정 D19 | config |
| T-046 | P2 | OPT | 데이터 팩 적재: EntityPredicate 정적 플래그를 문맥 객체로 옮긴 뒤 전리품·발전 과제 병렬 파싱 | O11-06, O10 답변 | `/reload`·기동. KillCredit 결과 동일 | M | Sonnet high | — | loot, advancement |
| T-047 | P3 | OPT | 콘솔 명령 틱당 하나만 처리 → 바닐라처럼 큐가 빌 때까지(바닐라 `handleConsoleInputs` 확인 먼저) | O00-14 | 정확성 가능성 | S | Sonnet medium | — | ServerCore |
| M-10 | M | — | 측정: O14-05 데이터 팩 적재(도미니코 PC, Mojang 403), O14-09·14, O10-02 시제품, O12-06/O08-07 레드스톤 이벤트 A/B, 점수판 SetScore 합치기(결정 D20) | 반론 C 7장 | — | — | Sonnet medium~high | — | — |

### 3.5 월드 시뮬레이션 (O06~O08)

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-050 | P0 | OPT | 유체 퍼짐 칸 기억을 평면 배열로(+ 면 가림 빠른 경로·상태 쌍 기억 O07-02, 바닐라 `OCCLUSION_CACHE` 모양) | O07-01·02, 반론 B 2장 | 유체 장면 −60~63%(두 번 실측). 씨앗 고정 `O07FluidDiffProbe` 를 옛 구현 대조 시험으로 | S | Sonnet high | — | FluidTicker |
| T-051 | P0 | OPT | 주민 산책 마을 섹션 찾기를 창 하나로(창 안 마을 중심 좌표만 모아 체비셰프 최솟값) | O06-01, 반론 B 1장 | region 틱 −60%(POI 없는 최악 장면, 마을 장면은 다시 잼). 옛 함수를 오라클로 무작위 POI 대조 | S | Sonnet high | — | entity/ai 산책 |
| T-052 | P1 | OPT | 스폰 바이옴 줄: T-010 → 자기 region 청크로 바이옴 번호 바로(O00-02 = O06-04) → `BiomeSpawns` 번호 표(O06-03). 남는 동시 맵 몫은 T-019 `ownerOf` | O00-02, O06-03·04, 반론 B 4장 10번 | 32명 새 땅 서버 CPU 21~22% 가 자연 스폰. 바이옴 번호 전수 대조(확대 지터 경계 포함), 표 전수 | M | Sonnet high | T-010 | entity/spawn, ServerCore |
| T-053 | P1 | OPT | 무작위 틱 구역 비트마스크(무효화는 구역 쓰기 메서드에, 공유 구역이면 켠 쪽, `-ea` 에서 틱마다 다시 계산해 단언) | O07-04, 반론 B 2장 | 빈 장면 region 틱 −17%(상한 시제품 실측) | M | Opus high | T-001 | ChunkSection, ChunkColumn |
| T-054 | P1 | OPT | 이벤트 구독 확인을 필드 읽기로(등록·해제·핫 리로드 때만 다시 굽기). 처리기가 0개여도 레드스톤 장면 약 5%(p95 약 11%) | O12-06, O00-09, 반론 B 0장 2번 | 증명: 등록 바뀜 직후 첫 이벤트부터 처리기 호출 시험 | S | Sonnet high | — | EventBusImpl (T-032 보다 먼저) |
| T-055 | P1 | STR | 예약 틱 줄: 원시 (칸,종류) 집합(O08-02①, −9.6%) → 청크별 컨테이너(O07-07, 바닐라 `LevelChunkTicks` 모양, `parked` 흉내 제거). 청크가 없을 때 예약은 바닐라처럼 버리는지 시험으로 고정(단 적재 중 청크의 저장된 예약은 버리지 않게, 기준을 바닐라 청크 적재 단계와 맞춤. 버릴 때도 바닐라 `createTick` 처럼 `subTickCount` 는 올려 순서 번호가 밀리지 않게) | O08-02①, O07-07, 반론 B 4장 2번 | 실행 순서 대조 시험(A07 하네스)을 첫 PR 에서. 예약 2만이면 청크당 0.8ms → 수 µs | M | Opus high | T-001 | BlockTicks (한 스레드가 차례로) |
| T-056 | P1 | OPT | 상태 표 묶음: 유체·`canHoldFluid` 표(O07-03), `isAir` 표, 레드스톤 동작 정적 표(O08-01①, 클래스 초기화 순환 시험), `facing` 표(O08-02②), O08-05 상수, 직업 블록 비트셋(O06-11), 면 모양 번호(O07-08). 태그 `/reload` 무효화 훅 공용 | 반론 B 4장 6번 | 모든 상태 전수 = 옛 함수. 레드스톤 −6.8% 등 | M | Sonnet high | — | 흩어짐 — 짧게 한 번에 |
| T-057 | P1 | OPT | 레드스톤 가루 순서 계산 무할당(O08-01②) + `NO_SIGNAL` 레벨 필드(O08-04, BlockLevel 구현 목록 점검) + 횃불 과열 칸별 개수 | O08-01②·04·05 | 가루 6000개 장면 −7%, 순서 대조 20만 좌표 | S | Sonnet high | — | redstone |
| T-058 | P2 | STR | 길찾기 표를 원시 배열로(바닐라 fastutil 과 같은 모양) | O06-05 | 길 하나 −42%, 경로 200개 서명 같음. 틱 몫 1~2% 라 추격 장면에서 커지면 올림 | M | Sonnet high | T-003 | pathfinding |
| T-059 | P2 | FIX+ | 게임 비용 진단(몹 AI·예약 틱·레드스톤 폭주·Spark 대체): 계수기·표 하나, 꺼짐이면 비용 0. + 느린 Bukkit 처리기·`RegionBorrow` 오래 쥠 경고(P-O13-15): 기본은 이벤트 한 번(처리기 묶음) 단위로 재고 처리기 단위는 프로파일러 켬 또는 문턱을 넘은 뒤에만(T-032 뒤 처리기 호출 109~129ns 라 처리기마다 `nanoTime` 두 번은 +20~30%), 빌림 경고는 O01 워치독 조기 경고 장치에 | O06-16, O07-14, O08-08, O14-19, 반론 B 4장 7번 | 운영 | M | Sonnet high | — | metrics (T-044 와 조율) |
| T-060 | P2 | OPT | 작은 묶음: 시선 기억 박싱(O06-09), POI 범위 질의 ①②(O06-12, ③은 술어 호출 기록 대조 뒤), 빛 검사 집합 박싱·`markLightChanged` 박싱(O07-11 → T-012 에. 11-13 교대 A/B: 빛 청크 캐시+중복 제거 시제품이 `lamps400` −8%·흔들림 안이라 성능 근거는 없음, 할당·정리 이유로만), 게임 규칙 틱당 한 번 읽기(O07-11) | 반론 B | 각 S | S | Sonnet medium | — | 흩어짐 |
| T-061 | P2 | ADD | Paper 호퍼 설정 중 `hopper.disable-move-event`(처리기 있을 때 이벤트 생략, 결과는 바닐라 같음)만. 나머지 둘은 타이밍이 바뀌어 보류 | O08-09, O09 옵션 표, 결정 D-6 | 호퍼 팜 + 플러그인 | S | Sonnet medium | 결정 D24 | hopper, config |
| T-062 | P2 | ADD | 길찾기를 월드 보더 밖으로 안 하게 옵션(기본 꺼짐) | O06-17, 결정 D-2 | 보더 서버 | S | Sonnet medium | 결정 D22 | pathfinding |
| T-063 | P2 | ADD | 폭발 가림 비율 기억(Paper `optimize-explosions` 식) 옵션, 기본 꺼짐 — **도미니코 진행 결정(O07)**. 결과 같은 폭발 칸 기억(O07-09)과 같은 폭발 벤치로 | O07-10 | 옵션 켤 때만 결과가 달라질 수 있음(같은 틱 연쇄 폭발) — 문서에 적음 | M | Opus high | T-003 폭발 벤치 | explosion |
| T-064 | P2 | STR | 빛 계산 풀 분리 = **안 C(바닐라 방식: 보이는 사본 + 따로 도는 빛 작업)를 옵션, 기본 꺼짐**으로. region 은 빛 검사·청크 빛 켜기를 작업 줄에 넣고, 빛 작업은 쓰기용 구역 사본에 계산해 region 스레드에 게시. 해결할 문제 P1~P11(설계 4장): P1 빛 작업의 블록 상태 경쟁 읽기 = 팔레트·값 배열을 한 불변 객체로 바꿔 끼우는 저장소가 전제, P2 구역 쓰기 시 복사, P7 저장은 밀린 빛을 기다린 뒤, P9 `setVirtualLight` 는 그 자리 계산 유지, P10 시험은 옵션 끔 | O07-12, 도미니코 결정, `O07-light-pool-design.md` | 빛 40ms 장치(`lamps400`)에서 region 틱 약 1ms. 증명: 옵션 끔 = 지금과 바이트 같음(전체 시험 + 빛 장면 해시), 옵션 켬 = 빛을 끝까지 기다린 뒤 값이 끔과 같음, region 틱 교대 A/B. **바닐라와 다른 점(보고됨)**: 켜면 빛 보이는 시점이 과부하 때 1~2틱 늦어짐(바닐라 과부하와 같은 성질), 저장은 밀린 빛을 기다려 바닐라의 옛 빛 굳음 결함은 따르지 않음 | L | Opus high | F8, T-015·O02 의 `ChunkSection` 저장소 정리(P1) | light/, ChunkSection, ChunkLevel |
| M-20 | M | — | 측정: 마을 중심 region 틱 기억(O06-02 대안, 01 뒤 3% 넘게 남을 때만 색인), GoalSelector 비트(O06-07), 두뇌 고정 비용(O06-08, C-B1 뒤 바닐라 순서 복사), 지역 상한(O06-10, T-016 뒤), 폭발 칸 기억(O07-09, 폭발 벤치), 신호 질의 `Pos`(O08-03), Alternate Current 시제품(O08-06, 결정 D23) | 반론 B | — | — | Sonnet high (AC 시제품은 Opus high) | T-003 | — |
| M-21 | M | — | 확인: `skyDarken` 을 부를 때마다 전역 `volatile dayTime` 으로 계산 — 바닐라는 틱 머리에 한 번. 맞으면 정확성·성능 둘 다 | O07 5장, 반론 B 2장 | — | S | Sonnet high | — | O01 파일 |
| M-22 | M | 측정: 스폰 청크 A/B(게임 규칙 `spawnChunkRadius` 0 대 2, 유휴 5분 + 1명 새 땅 걷기, JFR 스폰 구역 몫) — 1명 장면 CPU 1.3 → 2.2코어 원인 가르기. 유휴 0.3ms/틱이라 코드 후보 없음, 몫 2% 미만이면 닫는다 | R0 노트북, `docs/audit/opt-candidates-serpool-spawnchunk-2026-11-20.md` 3장 ② | Sonnet high | — |

정확성 C-B1(`Activity.hashCode` 를 바닐라처럼 `name.hashCode()`, 두뇌 활동 순회 순서 고정)은 F4 정합 묶음에 넣었다(진행).

기각: O07-11 변경 방송 비트맵(유체·레드스톤 두 장면 A/B 차이 없음), 빛 풀 안 A(한 묶음을 여러 스레드로 — 표시 구역 수가 달라질 수 있고 복잡도 최대)·안 B(풀에 맡기고 다음 접근 전 기다림 — 결과는 같지만 빛 50ms 넘는 장면에서 TPS 이득 없음)·안 D 빛 청크 캐시 시제품(교대 A/B −8% 흔들림 안), O08-12 호퍼 쉬기·피스톤 기억(깨움 조건 하나만 빠져도 타이밍이 바닐라와 다름 — O09-03b 깔때기 잠들기도 같은 기준으로 측정 먼저).

## 4. 여는 순서 (코디네이터용)

파일이 겹치지 않는 것끼리 병렬로 연다(도미니코 지시: 병렬 가능한 것은 병렬). 같은 파일 줄(예약 틱 `BlockTicks`, `ConnectionHandler`, 빛 패키지)은 한 스레드가 차례로 맡는다.

1. **지금 (증명 장치 없이 가능, 서로 파일 안 겹침)**: F8(빛 합치기·나누기 정확성), T-010, T-030, T-031, T-050, T-051, T-054, T-002, T-023 의 AppCDS 부분.
2. **T-001 IdentityKit 병합 뒤**: T-011, T-012, T-053, T-055, T-015, T-016, T-017, T-003.
3. **F3 충돌 병합 뒤**: T-018. **F2 #tick 병합 뒤**: T-039. **T-010 뒤**: T-052. **T-054 뒤**: T-032 → T-033. **F8 과 `ChunkSection` 저장소 정리 뒤**: T-064(빛 풀 옵션).
4. **결정 뒤**: T-034(D1)·T-035(D2)·T-036(D3)·T-038(D16)·T-040b(D17)·T-041b(D18)·T-045(D19)·T-061(D24)·T-062(D22).
5. **2차(O13) 순서**는 6.3 절.
6. 측정 TASK(M-01~M-21)는 계산·실행이 길어 코디네이터 판단으로 Fable 계산·실행 대기열(한 번에 하나)에 넘길 수 있다. 결과는 이 문서의 해당 행을 다시 판정한다.

## 5. 도미니코 결정

이미 정한 것:
- O11: 명령 region 홉 방식(F2), #tick 은 글로벌 틱이 함수 완료까지 기다림(5초 한도).
- O01 C1 region 구역 기본값 = 실측 뒤 결정(M-01). O01 C2 워치독 조기 경고 = 기본 켬.
- O15: 운영 코드 시험용 난수 이음매 허용, 금 파일 갱신 = 독립 검토 승인 + PR 사유, 야간 벤치는 수동 실행부터.
- O07: 폭발 가림 비율 기억은 Paper 식 옵션·기본 꺼짐으로 진행(T-063). 빛 계산 풀 분리는 보류하지 말고 해결 방법을 찾을 것(T-064). 결과물이 바닐라와 다르거나 문제가 생길 것 같으면 반드시 보고.

남은 결정은 `docs/user-todo/entries/2026-11-12-opt-review-wave1.md` 에 표로 정리했다.

## 6. 2차 — O13 호환 계층 (2026-11-13)

기준 커밋 `14767c19`(#267·#275·#277 병합 뒤). 보고서 `furnace/reviews/opt-review/O13-compat.md`, 반론 `wave2-rebuttal-compat.md`(재현물 `O13-repro/`, `wave2-rebuttal-compat-repro/`). 반론은 반대 0, 찬성 7, 수정 7이었고, 수정은 모두 코드·측정 근거가 있어 원 검토자 답변(D3) 없이 반론 쪽으로 판정했다.

### 6.1 판정 요약

- **가장 큰 것은 성능이 아니라 호환이다.** 어댑터의 Bukkit 이벤트 클래스가 92개뿐이다. 플러그인 리스너 클래스가 없는 클래스(`EntityExplodeEvent` 등)를 하나만 써도, Bukkit 등록 규칙상 그 리스너 클래스 전체가 등록되지 않는다. 그러면 같은 클래스의 `BlockBreakEvent`·`PlayerInteractEvent` 처리기까지 사라진다. 보호 플러그인이 폭발·피스톤을 못 막는 문제(C4)도 원인이 같다. → **T-040a (P0)**.
- **고친 것**:
  - P-O13-06 의 "다리 대응이 없다"는 "클래스 자체가 없다"로 고쳤다.
  - P-O13-05 는 새 배열 대신 T-016 의 도착 순 배열을 쓴다.
  - P-O13-10 은 상수 풀 파서 대신 한 번 훑기로 바꿨다. 판정 차이가 0이고 8~10배 빠르다.
  - P-O13-09(b) 의 동일성 판정은 제자리 수정을 놓치므로 변경 번호로 바꿨다.
  - P-O13-15 의 처리기마다 `nanoTime` 재기는 T-032 뒤에 +20~30% 라 묶음 단위로 바꿨다.
- **새 정확성 C5**: Bukkit `getOnlinePlayers()` 순서가 `ConcurrentHashMap<eid>` 값 순서다. Paper 는 접속 순이다. 1차 K2 와 원인이 같아 T-016 에서 함께 고친다.
- **1차 표 오기 정정**: 결정 번호가 반론 C 의 지역 번호로 남아 있었다. T-038 D8→D16, T-040 D9→D17, T-041 D10→D18, T-044 D5·6·7→D13·14·15, T-045 D11→D19, M-10 D12→D20 으로 고쳤다.
- **보류**:
  - 거울 재사용(P-O13-03(b), "끊긴 거울" 의미가 바뀜 — 정확성 판단으로 따로).
  - 서버 엔티티에 감싸개 칸 두기(P-O13-04(c), NMS 어댑터 모듈 경계 결정 때).
  - ASM 결과 디스크 캐시(P-O13-10(b), 한 번 훑기 뒤 다시 재서 기동 몫이 남을 때만).
- **기각**:
  - ProtocolLib 다리의 얕은 필드 비교(제자리 목록 수정을 놓침).
  - ASM 상수 풀 파서 안(판정이 달라져 증명이 늘고 이득은 비슷).
  - `handleFor` 를 서버 `World` 칸에 붙이기(이득이 `get` 한 번).
- **새 결정 없음.** 보고서의 D1(살아 있는 보기)은 A15-08 에서 이미 정해졌다. D5(#230)는 충돌이 풀려 병합만 남았다. D2·D4 는 보류로 충분하다. D3(껍데기 범위)은 T-040a 대체 길 + A-1 보고로 질문이 사라졌다. 남는 것은 1차 D17(추천 갱신)과 D18 이다.
- 실제 플러그인 부하:
  - LuckPerms 는 `PermissibleBase` 를 바꿔 끼워 어댑터 권한 경로를 안 지난다.
  - ProtocolLib 다리는 패킷당 53~115ns 로 작다. 다만 추적 엔티티 감싸개를 쥐어 T-073 문턱을 상시 넘긴다.
  - FAWE 는 편집 어댑터가 없어 기동·ASM 만 쟀다. 편집 부하는 E7 위에서 다시 잰다.

### 6.2 TASK 표

1차 행을 고친 것(T-013·016·033·035·040a~c·041a~b·042·059, F9)은 3장·2장의 해당 자리에 있다. 아래는 새 행이다.

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-070 | **P0** | OPT | `CompatInventory.mirror` 약한 참조 목록 폭주: `ReferenceQueue` 로 죽은 참조만 치우거나 "지난 정리 뒤 길이의 2배를 넘을 때만 정리"(분할 상환). 같은 칸 거울 재사용은 빼고 따로 판단 | P-O13-03, 반론 2차 0장 4번 | `getItemInMainHand()` 17~372µs(최악 장면, 실서버는 µs 대 가설) → 약 200ns. 증명: 같은 조작 열을 옛/새 구현에 주고 단계마다 인벤토리·거울 읽기 값 비교(IdentityKit `Differential`) + 기존 `CompatInventory` 시험 | S | Sonnet high | — | CompatInventory |
| T-071 | P1 | OPT | `PluginHost.handleFor` 빠른 길: `worldHandles.get` 먼저, `old.handle() == w` 면 바로 돌려주고 놓쳤을 때만 `compute` | P-O13-01 | 어댑터 호출 바닥 비용, 1→4스레드 처리량 17→2.8 M/s 역전 제거. 증명: 같은 월드 = 같은 핸들, 내리기·다시 만들기 = 새 핸들, 내리기와 조회 동시 반복 시험 | S | Sonnet high | T-042 등 O12 계열과 순서만 | PluginHost |
| T-072 | P1 | OPT | 상태 id 표: 서버 `ApiConvert.block` 불변 `BlockData` 를 상태 id 배열에(기동 때 또는 게으르게, 1.21.1 블록 레지스트리는 데이터 팩으로 안 바뀜), 어댑터 `Material` 표는 블록 번호별(약 1,000칸), Bukkit `BlockData` 는 상태별 불변 + `clone` 으로 내줌 | P-O13-02, 반론 2차 1장 | `Block.getType()` 632ns → 시제품 42.5ns. 증명: 모든 상태 전수 `표 == matchMaterial(...)`(시제품 차이 0) + 스레드 축(소유 region·다른 region·전역 빌림·비동기)에서 결과 종류(값/예외) 같음 | S~M | Sonnet high | #306(T-032) | ApiConvert, CompatBlock, CompatBlockData |
| T-073 | P1 | OPT | 엔티티·플레이어 감싸개 캐시 정리: 키를 아는 `WeakReference` + `ReferenceQueue`(또는 분할 상환 문턱) | P-O13-04(a·b) | 살아 있는 감싸개 2천/2만에서 놓침당 18/144µs → 상수. ProtocolLib 다리 `held` 가 큰 서버에서 문턱을 상시 넘김. 증명: 같은 엔티티 = 같은 Bukkit 객체, 사라진 뒤 회수, 스폰·제거 열 차분 시험 | S | Sonnet high | — | Compat |
| T-074 | P1 | OPT | `getOnlinePlayers()` 보기: T-016 의 전체 접속자 도착 순 배열을 읽고, Bukkit 감싸개 배열은 `rosterEpoch` 가 바뀔 때만 다시 만듦. `isDisconnected()` 거르기 유지(끊김은 `markDisconnected` 가 epoch 를 올림 — 캐시가 그에 기댐). 순회·분할자는 시작 때 배열 하나(C2) | P-O13-05, C2·C5, 반론 2차 0장 3번 | `size()` 704ns → 수 ns, 40명 stream 29.7µs·인덱스 순회 57~76µs(O(N²)) → 선형. 증명 기준은 **Paper 접속 순**과 살아 있는 보기 의미(보관한 참조가 새 접속자를 보여 줌). `for (i<size()) get(i)` 를 region 스레드에서 도는 경합은 남는 한계로 문서에 | S | Sonnet high | T-016 | CraftServer, PluginHost |
| T-075 | P1 | ADD | 호환 기준 장면: O00 기준선에 흔한 Bukkit 플러그인 모양 시험 플러그인 변형(`BlockPhysicsEvent`·`PlayerMoveEvent`·`InventoryMoveItemEvent` 처리기에서 `getType`·`getLocation`·`getItemInMainHand`, 틱마다 `getOnlinePlayers().stream()`, ProtocolLib 엔티티 패킷 리스너). O13 미니 벤치를 #289 벤치 기반으로. T-013 측정에 ProtocolLib 변형 | P-O13-14, 반론 2차 1장 | T-070~074·T-076 의 실서버 몫 측정(지금은 가설), 회귀 감시. 수동 실행(O15 결정) | M | Sonnet high | #289, T-002 | 벤치, furnace-test |
| T-076 | P2 | OPT | Bukkit 이벤트 내용 게으르게: (a) `BlockPhysicsEvent` 블록 데이터는 상태 id 만 잡고 첫 `getChangedBlockData()` 때 만듦 (b) 처리기마다 도는 아이템 변환은 어댑터 `ItemStack` 의 **변경 번호**(모든 변경 메서드가 올림)로 "(객체, 번호) 같으면 생략" — 동일성 판정은 제자리 수정을 놓쳐 기각, 대상은 깔때기(`InventoryMoveItem`)만 (c)는 T-033 에 | P-O13-09, 반론 2차 1장 | `BlockPhysics` 다리 비용 약 −50%(가설), 깔때기 처리기당 아이템 변환 제거. 증명: 반사로 `ItemStack` 의 모든 public 변경 메서드가 번호를 올리는지 전수 확인 + 차분 시험(안 고치면 안 되씀, 고치면 반영). 1.21.1 Bukkit `InventoryMoveItemEvent.getItem()` 이 사본인지 확인 한 줄 | M | Sonnet high | T-072, #306 | Mappings, InventoryResultMappings, ItemStack |
| T-077 | P2 | OPT | 채팅 레거시 렌더러를 받는 사람 무관으로(이벤트당 한 번 계산, Paper `viewerUnaware` 와 같음) + `Mappings.FORMAT_BASE` 를 #306 `EventSlot` 칸으로 | P-O13-08 | 받는 사람당 596ns → 이벤트당 한 번, 두 번째 전역 잠금 제거. 증명: 받는 사람마다 채팅 바이트 비교(PacketTape, 서식 바꾸는 시험 플러그인) | S | Sonnet high | #306, T-035 뒤(렌더 호출 스레드가 바뀜) | Mappings, 채팅 |
| T-078 | P2 | OPT | 어댑터 감싸개 "지금 값" 읽기를 할당 없이: 엔티티 종류 → `EntityType` 표, 월드는 T-071, 이름은 처음 한 번 | P-O13-13 | 호출당 20~80ns(가설). 주목적은 #230 위에서 비용을 늘리지 않기. 증명: `HeldEntityLiveStateTest` + 종류 표 전수 비교 | S | Sonnet high | F9(#230) | CraftEntity, CraftLivingEntity |
| T-079 | P2 | OPT+ADD | ASM 사전 거르기를 바늘 14개 한 번 훑기(첫 바이트 분기)로, `VERSIONED_INTERNAL` 바늘 제거(포함됨). 그 김에 **A-1**: 상수 풀의 `org/bukkit/`·`io/papermc/`·`com/destroystokyo/` 이름 중 어댑터에 없는 것을 플러그인마다 한 줄 경고 | P-O13-10(a), 반론 2차 4장 A-1·5장 | 클래스당 45~63µs → 6~7µs(JDK 15,405 클래스, 판정 차이 0), 플러그인 30개 기동 1~3초(가설). 증명: 실제 jar 8개 전체 클래스에서 옛/새 판정 같음. A-1 은 로그만 | S | Sonnet high | — | NmsClassTransformer |
| T-080 | P3 | OPT | Bukkit 처리기 실행기를 `LambdaMetafactory` 로(Furnace `@Subscribe` 공장 같이 씀), 비공개는 `MethodHandle` | P-O13-11 | 처리기 호출당 약 5ns. 증명: 예외 감싸기(`InvocationTargetException` → `EventException`)·비공개 메서드/클래스 시험. T-040a 대체 길과 같은 PR 이면 실행기 경로 하나 | S | Sonnet medium | T-040a | SimplePluginManager |
| T-081 | P3 | OPT | ProtocolLib 다리: 왕복이 정확한 종류는 "전" 변환 대신 원래 Furnace 패킷을 기준으로(표는 `SchemaPacketReverseTest` 에 묶음) | P-O13-12 | 패킷당 약 30ns. 증명: PacketTape(안 바꾸는/바꾸는 리스너) | S | Sonnet medium | ProtocolLib 2b-3·2b-4 | ProtocolLibBridge |

### 6.3 여는 순서

1. **지금**: T-070, T-040a(#306 병합 직후 — 같은 파일이라 충돌만 피함), F9 #230 병합. T-070 과 T-040a 는 파일이 달라 동시에 연다.
2. **#306 병합 뒤**: T-072 → T-076(a). **#230 뒤**: T-078.
3. **P1 묶음**: T-071, T-073, T-075 는 서로 파일이 안 겹쳐 병렬로 연다. **T-016 뒤**: T-074.
4. T-013 구현 스레드에는 `wave2-rebuttal-compat.md` 2장 A~D 를 그대로 수용 기준으로 넘긴다.
5. **P2~P3**: T-079, T-040b(T-079 의 A-1 결과 순), T-040c, T-077(T-035 뒤), T-080(T-040a 와 함께 가능), T-081(2b-3·2b-4 뒤).

## 7. 2차 CSP — B2 월드젠 확정분 (2026-11-14)

보고서: 공유 폴더 `furnace/reviews/opt-review-r2/B2-worldgen.md`(기준 `a242b1af`). 2차 전체 판정 절은 계획 스레드가 따로 붙인다 — 여기에는 도미니코가 확정한 D8 과 그에 딸린 TASK 만 적는다.

**D8 확정(2026-11-14, 도미니코 "Ok")**: 생성 스레드 기본값은 코어−1 유지, 스레드 수 줄이기(코어÷2)는 기각(32명 새 땅 받은 청크/초 −15%). T-111 바로 적용. T-110 은 B1 청크 파이프라인 판정과 같이 실측 A/B 뒤 적용. 차원 공유 생성 풀·`worldgen-threads` 키(P-O04-09)는 T-111 뒤.

| ID | 우선 | 관점 | 내용 | 출처 | 근거·증명 | 크기 | 모델 | 의존 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-111 | P0 | OPT(운영) | 리눅스 `start.sh`·`jvm.args.example`·운영 문서에 `-XX:ThreadPriorityPolicy=1`. 지금 코드의 `MIN_PRIORITY`(생성 풀·레인·gen-wait)가 리눅스에서 처음 효과를 낸다. 루트가 아니어도 낮추기는 된다(JVM 경고 한 줄 — 문서에 설명). **윈도에서는 효과 없음(윈도 JVM 은 원래 우선순위를 따름)을 문서에 명시**, `start.bat` 은 바꾸지 않는다 | 2차 B2 5장(M-02) | 32명 새 땅 가장 느린 TPS 최저 15.5~17 → 18.5(루트 아님), 오버+네더 동시 12~13 → 17. 받은 청크/초 −3~7%. 계산 불변이라 결과 동일 증명 불필요 | S | Sonnet medium | — | start.sh, jvm.args.example, docs |
| T-110 | P1(측정 뒤) | FIX+/OPT | 생성 요청 대기열을 거리 우선으로: `furnace-gen-wait` FIFO → 요청한 플레이어들과의 지금 거리 우선 큐(나이 가산), 시작 안 한 요청이 어느 시야(+2)에도 없으면 뒤로·취소. 미리 생성(P-O04-15)도 같은 큐 | 2차 B2 5.2, R0 F-R0-01 | 32명 새 땅 `gen.queue` 평균 4.4~6초 vs 생성 60ms. **B1 의 T-011 이웃 기다림 판정과 같이 A/B**(시야 채움·걷기 끝 위치·TPS) 뒤 적용. 블록 결과는 생성 순서 의존(바닐라와 같은 기준) | M | Opus high | B1 F-R0-01 판정, T-111 | AnvilWorldSource, FurnaceMain, Region |
| (P-O04-09) | P1(T-111 뒤) | STR | 생성 풀 차원 공유 + `worldgen-threads` 키(기본 코어−1) | O04-09, 2차 B2 3장 | 두 차원 동시 새 땅 B 기본 TPS 12 안팎. 공정성(차원별 대기 상한) A/B | M | Opus high | T-111 | ChunkPipeline, FurnaceMain |

## 8. 2차 CSP — B3 엔티티·몹 확정분 (2026-11-14)

보고서: 공유 폴더 `furnace/reviews/opt-review-r2/B3-entities-mobs.md`(기준 `a242b1af`). 2차 전체 판정 절은 계획 스레드가 따로 붙인다 — 여기에는 도미니코가 확정한 B3-1 과 그에 딸린 TASK 만 적는다.

**B3-1 확정(2026-11-14, 도미니코 "고쳐")**: 활성 범위(D11) 다음 Spigot·Paper 엔티티 손잡이는 **Paper 1.21.1 기본값과 같게** 둔다(끄는·바꾸는 설정 키는 둠). 기본값은 Paper 원문(`33ff3dff` `Paper-config-files.patch`)으로 확인했다.

| 손잡이 | 바닐라 | Spigot 기본 | Paper·Furnace 기본 | 바닐라와 |
|---|---|---|---|---|
| 아이템 합치기 반경 | 0.5(옆으로만) | 2.5 | 0.5 | 같음 |
| 경험치 구슬 합치기 반경 | 없음 | 3.0 | -1(끔) | 같음 |
| 몹끼리 밀기 상한 | 없음 | 8(추정) | 8 | **다름**(9마리 넘게 겹치면 미는 대상이 줄어듦) |
| 추적 거리 | 종류별 `clientTrackingRange`×16(플레이어 512, 몬스터 128, 동물·주민 160, 아이템 96) | 48/48/48/32 | 플레이어 128, 몬스터 96, 동물·주민·물 96, 기타 96, 디스플레이 128, 그 밖 64 | **다름**(보이는 거리만, 월드 상태는 같음) |

| ID | 우선 | 관점 | 내용 | 출처 | 근거·증명 | 크기 | 모델 | 의존 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-122 | P1(**구현 — PR, 2026-11-15**) | ADD | Spigot·Paper 엔티티 손잡이 4종을 위 표의 Paper 기본값으로: `merge-radius.item`·`merge-radius.exp`(spigot.yml 이름), `collisions.max-entity-collisions`(paper-world-defaults 이름), `entity-tracking-range.*`(Paper 의 물·주민=동물 범위, 드래곤 예외 포함). D11 과 같은 설정 클래스·`PaperConfigImport` 규칙·`config.preset=vanilla` 에서 바닐라 값. 바닐라와 다른 두 개(밀기 상한·추적 거리)는 PR 본문에 예외로 명시 | P-O05-17, 2차 B3-1 | 시험 JVM 기본은 바닐라 값(D11 의 `EntityActivationOffExtension` 방식)이라 기존 금 파일 그대로. 새 장면(몹 20마리 한 칸 밀기, 추적 거리 경계)으로 켬/끔 차이 금 파일. 합치기 둘은 기본값이 바닐라와 같음을 시험으로 고정. 측정: 밀기 1.6%·추적 3.8~4.1%(봇 16명 땅), 몹 농장 장면에서 다시 잼 | M | Sonnet high | D11(#326) | entity/, config/EntityActivationSettings 옆, PaperConfigImport |

## 9. 60명 동시 새 땅 탐험 (2026-11-14)

보고서: 공유 폴더 `furnace/reviews/w60-explore/W60-explore.md`(기준 `8af93120`, 시제품 diff `repro/`), 독립 검토 `W60-review.md`(같은 시제품 25판 재현, 9장 이견 해소). 클라우드 4코어·루트 아닌 사용자·위치 패킷 봇. 장면 L = 흩어진 60명(생성 처리량), 장면 R = 스폰에서 퍼지는 60명(region 하나, y200). 결정 W-1~W-4 는 `docs/user-todo/entries/archive/2026-11-14-w60-explore.md`. **W-2·W-3·W-4 확정(2026-11-14, 도미니코 "추천대로"): W-2 기본 꺼짐, W-3 만든다, W-4 굶김 없음. W-1 ① 바로 다음 틱·따라잡기 없음(설명 뒤 확정).**

**T-110(7장) 은 T-170 으로 대체한다.** 반론 X 의 "플레이어당 상한 낮추기"는 FIFO 위에 혼자 넣으면 60명에서 역효과(생성 27~33 → 12~23개/초)라 T-170 ③ 으로 흡수했다.

| ID | 우선 | 관점 | 내용 | 출처 | 근거·증명 | 크기 | 모델 | 의존 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-170 | P0 | FIX+/OPT | 생성 요청 대기열 재설계: ① 생성 요청은 그 차원 플레이어들과의 지금 체비셰프 거리 순(주기적으로 다시 잼), 같으면 넣은 순 ② 시야(+여유) 밖이 된 요청은 **시작 전이면 취소하고 플레이어 자리(`chunkPrefetches`) 반납**(원형·장식 중간 상태는 안 버림) ③ 작은 **전역 동시 생성 예산**(생성 스레드 × k, 4코어 8~24)으로 가장 가까운 것만 시작, 플레이어당 상한은 대기 목록에 올리는 수로만. 플레이어 없는 차원의 요청은 FIFO. 미리 생성(T-175)은 맨 뒤 | W60 2-1장, 검토 2장 | 장면 L: 지금 24~33 → 취소·반납 + 작은 상한 31~35개/초(3판), 원형/완성 5.5~6.6 → 3.6~4.3. 시제품 "취소 없음"(45~56)은 지나친 요청이 자리를 막은 사고 값이라 근거 아님(60명 중 약 30명 발밑 0). **통과 조건: 시작 못 한 채 시야 밖에 남은 요청(`batch.gqstale`) 0, 걷는 동안 발밑(링 0~2) 평균 0.05 미만인 사람 0명**, 32명·60명 lines + 1명 첫 시야(반론 X: 고정 상한 4 면 6 → 7.8초 — 나빠지지 않을 것). 측정 칸: 반납 시점 {즉시, 5초} × 예산 {플레이어당 16·4, 전역 8·16·24}. 블록 결과는 생성 순서 의존(1차·B2 기준과 같음) | M | Opus high | W-4 ① 확정 | AnvilWorldSource, FurnaceMain, Region, World |
| T-170a | P1 | OPT(지연) | 빛 미리 계산(`Region.loadChunk` 의 `thenApplyAsync(…, world.genPool())`)을 생성 대기 풀 밖(작은 전용 풀 또는 IO 해독 풀)으로 | W60 2장 `hop.genpool`, 검토 6장 2번 | 생성이 끝난 청크가 빛 계산 전에 14~20초 다시 줄 서는 것과, 디스크에서 읽은 청크가 남의 새 땅 생성 뒤에 서는 것을 없앤다. 처리량은 그대로(검토: 빛만 먼저 28개/초). 빛 결과는 스레드와 무관 — 증명 불필요. T-170 과 독립 | S | Sonnet medium | — | Region |
| T-171 | P0 | OPT(스케줄) | `Regionizer.afterTick` 재스케줄: 틱이 간격을 넘기면 `now + tick`(한 칸 쉼) 대신 `now`(바로 다음 틱), 따라잡기 없음(Folia 와 같음) — W-1 결정대로 | W60 3장, 검토 3장 | 장면 R TPS 평균 9.3~11.6 → 12.4~15.0, 땅 높이(y120) 7.78 → 11.09, 미리 만든 땅 13.6 → 17.2. 장면 L 손해 없음. 게임 계산 불변. 확인 장면: 워커 4개에 무거운 region 5개(60~80ms)+가벼운 region 1개 — 가벼운 region TPS ≥ 19.5·틱 간격 p99, `/tick sprint` 끝·병합 직후 분기 그대로 | S | Sonnet high | W-1 ① 확정 | Regionizer, 지표 문서 |
| T-172 | P2 | OPT(운영) | 생성 조절기: 가장 느린 region 1초 TPS < 19 면 동시 생성 수를 줄이고 회복하면 늘림. 설정 키, **기본 꺼짐(W-2 확정)** | W60 3장 R5thr | TPS 최저 4~6 → 9.8, 생성 −35%(1판). 8코어·반복 필요 | S | Sonnet medium | T-171 | GenPriorityExecutor(또는 T-170 큐) |
| T-173 | P1 | 측정 도구 | `w60.js`(lines/radial, 사람별 링 0~2 분포·이동 거리·되돌림, **땅 높이를 따라 나는 모드**) + `run1.sh`·`sum.py`(생성/초·원형/완성·`gen.queue`·`hop.genpool`·`batch.gqstale`)를 `tools/bot-test/chunkrate/` 로. B1 T-100 과 합침 | W60 8장, 검토 10장 | 다인원 새 땅 PR 의 공통 장면. `gen.queue` 는 시작한 요청만 잰다(생존자 편향)는 주석 포함. **구현됨(2026-11-14): `tools/bot-test/chunkrate/w60*.{js,py}` + `W60-README.md`, 클라우드에서 3·8명 시험** | S | Sonnet medium | — | tools/bot-test |
| T-175 | P1 | ADD(운영) | 미리 생성 명령(`/furnace pregen <반경 또는 월드경계>`, T-170 큐 맨 뒤, 진행률·중지·재개, 저장 역압 존중) + 운영 문서 "다인원 탐험 서버: 월드 경계 + 미리 생성" — P-O04-15(D9) 와 같은 것 | W60 3장 R4disk | 같은 길을 미리 만든 땅에서 CPU 278 → 136%, TPS 17.2(T-171 과 함께). 같은 생성기라 결과 동일 | M | Sonnet high | T-170(W-3 확정) | command/, world/ |
| T-176 | P2 | ADD(호환) | Spigot `mob-spawn-range`(기본 8 = 바닐라 128블록과 같음)를 설정 키로. 낮추면 Spigot 과 같고 바닐라와 다름(문서 명시) | W60 6장 | 땅 높이 장면에서 스폰 몫부터 잰 뒤 우선순위 확정(y200 장면은 몹이 덜 붙음) | S | Sonnet medium | T-173 땅 높이 장면 | config/, NaturalSpawner |
| T-177 | P2(측정 먼저) | OPT | `Region.collectTickingChunks` 의 로드 청크 × 플레이어 훑기(장면 R 약 8,000청크 × 60명)를 플레이어 쪽 17×17 칸 모으기로, 청크 순서는 지금과 같게 | 검토 6장 3번 | 같은 집합·같은 순서면 결과 동일. 몫은 아직 안 잼 — dontinline 프로파일 먼저 | S | Sonnet high | — | Region |
| T-141v | P2 | ADD(호환) | **구현됨(2026-12-27, 1.20.1 — `docs/api/view-distance.md`).** 플레이어별 거리를 서버 값보다 크게(Paper Moonrise: 그 플레이어 둘레만 load = 값+1 티켓·보내기) + 플레이어별 틱 거리(블록·엔티티 틱 범위를 min(서버 sim, 플레이어 tick)) — T-141 E4c 는 낮추기만 하고 넘는 값은 잘라 경고 | T-141 E4c(docs/api/view-distance.md) | Paper 와 같은 관측(FAWE 동적 렌더는 낮추기만 써서 이미 됨). 기본(플레이어 값 없음)은 결과·성능 불변이어야 함 — `ticketPlayerWithin`·`trackingDistance` 를 플레이어별 값으로 | M | Opus high | T-170 | Region, Player, ServerCore |

메모: 장면 R 의 region 스레드 구성비(자연 스폰 52%·`Regionizer.owns/ownerOf` 자기 시간 20%)는 y200 장면·인라인 미확인 값이라 T-019·자연 스폰 TASK 의 근거로 쓰지 않는다 — 땅 높이 장면과 `-XX:CompileCommand=dontinline` 판으로 다시 잰다.

## 10. 2차 CSP — B5 T-150 후속 (2026-11-14, PR #362 검토)

T-150(①+②)·T-151 은 PR #362 로 끝났다(명령 59종 0.1~17ms, `CommandSelectorStageTest`). 독립 검토(`furnace/reviews/t150-pr362.md`) R2·R3 을 후속으로 둔다.

| 번호 | 우선 | 종류 | 할 일 | 근거 | 수용 조건 | 크기 | 모델 | 선행 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-150a | P2(측정 먼저) | OPT | drain 재확인 비용 줄이기: `runDrainPass` 안에서 같은 스레드가 `drainWanted()` 동안 `runUrgentDrain()` 을 몇 번 더 돌린 뒤 내려놓기(예산·마감 그대로, 잠금·워커 넘김 없이 자기 홉을 이어 감). `drainWanted()` 의 `hasCommandTask()` O(inbox) 훑기를 표시 수(카운터)로(R3) | 검토 R2·R3: 소 200마리 `#tick` 3초에 drain 차례 65 → 79,278회(재-drain 15,031). 차례마다 잠금 2번·대기열 remove/add·`pool.wake` 는 문 예산(20ms)에 안 셈 | **먼저 측정**: T-170 60명 시험 또는 M-150 에서 워커 CPU·잠금 대기를 PR #362 전후로. 눈에 띄면 구현, 결과는 drain 시점만 바뀌므로 `CommandSelectorStageTest`·`CommandRegionDrainTest` 그대로 통과 | S | Sonnet high | M-150 | Regionizer, Region |

## 11. ProtocolLib 실측 점검 — NMS·패킷 구멍 (2026-11-14)

근거: `docs/feature-parity/compat-protocollib-audit-2026-11-14.md`(도미니코의 실제 ProtocolLib 5.4.0 jar 를 헤드리스 서버에 올려 61개 항목 실측, 재현물 `furnace/reviews/protocollib-audit/`). G 번호는 그 문서 2-2 절. 메타데이터 두 방향·NBT `TagTypes`·`CraftSound` 는 점검 PR 에서 고쳤다. 정답 기준은 Paper 1.21.1 에서 같은 ProtocolLib 호출이 내는 결과다(리스너가 보는 패킷 종류·값, 클라이언트에 닿는 바이트).

| T-ID | 우선 | 관점 | 내용 | 근거 | 기대 이득·증명 | 크기 | 모델 | 의존 | 겹치는 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-180 | **P0** | FIX(호환) | ProtocolLib 다리 2b-3: 실제 클라이언트가 보낸 play 패킷을 shim 으로 바꿔 `decoder` 뒤에서 흘리고(리스너가 그 종류를 들을 때만), 바뀐·취소된 결과를 Furnace 처리로 돌려준다. `receiveClientPacket` 이 서버 처리까지 가는지도 확인 | G1 | 반치트·채팅 필터가 처음으로 동작(지금 수신 리스너 0회). 증명: 듣지 않으면 변환 0회, 안 바꾸는 리스너면 처리 결과 바이트 동일(PacketTape), 바꾸면 반영·취소면 미처리 | L | Opus high | — | ProtocolLibBridge, VirtualChannel, ConnectionHandler |
| T-181 | **P0** | FIX(호환) | PLAYER_INFO 두 방향: shim 의 InnerClasses 순서를 바닐라처럼 `Entry` → `Action`(ProtocolLib 이 `getClasses()[1]` 로 동작 enum 을 찾음), `Entry.profile` 을 진짜 `GameProfile` 로, `player_info_update` 되돌리기, NMS `Player` 에 `GameProfile` 필드(→ `WrappedGameProfile.fromPlayer`·`WrappedServerPing`). authlib 은 이미 정한 대로 필요할 때 내려받기 | G2·G3 | 탭 목록·NPC·변장·핑 플러그인. 증명: 만든 PLAYER_INFO 가 클라이언트에 같은 바이트로 도착, Furnace 가 보낸 것에 리스너가 같은 값을 봄, `getClasses()` 순서 시험 | M | Opus high | — | shimgen, packet-shim-extras, SchemaPacketReverse |
| T-182 | **P0** | FIX(호환) | `level_chunk_with_light`·`light_update` 를 나가는 리스너에 보이게(되돌리기 + 리스너가 고친 청크 데이터를 다시 Furnace 패킷으로). 리스너가 없으면 비용 0 | G4 | Orebfuscator(MAP_CHUNK)가 동작. 증명: 안 바꾸는 리스너 → 청크 바이트 동일, 블록을 바꾸는 리스너 → 클라이언트가 바뀐 블록을 봄. 청크 패킷이 커서 변환 비용을 따로 잰다 | L | Opus xhigh | T-180 과 파일만 겹침 | TypedPacketBridge, 청크 직렬화 |
| T-183 | P1 | FIX(호환) | 핸드셰이크·상태·로그인 단계도 다리에 태우기(`ServerConnectionListener` 쪽 주입), `WrappedServerPing` 으로 MOTD·인원 바꾸기 | G5 | 서버 목록·로그인 보호 플러그인. 증명: 상태 핑 응답 JSON 이 리스너 변경을 반영, 리스너 없으면 그대로 | M | Opus high | T-181(GameProfile) | 접속 처리, VirtualChannel |
| T-184 | P1 | FIX(호환) | shimgen 이 지운 라이브러리 타입 살리기: fastutil `IntList`·`Int2ObjectMap`·`Object2IntMap`, DFU `Pair`, authlib `GameProfile` — 필드 형식을 바닐라와 같게(실행 때 해당 라이브러리는 필요할 때 내려받기) | G6, G2 | `ENTITY_DESTROY` 쓰기 등 지운 필드가 있는 모든 패킷. 증명: 스키마 202종의 필드 형식이 바닐라 jar 와 같은지 전수 비교 | M | Opus high | — | shimgen |
| T-185 | P1 | FIX(호환) | 팀·점수판: 빈 버퍼로 만든 `set_player_team` 의 `Optional<Parameters>` 를 바닐라 모양으로, `Team$CollisionRule`·`Team$Visibility`·`Objective`·`ScoreHolder` shim, `set_player_team`·`set_objective` 되돌리기 | G7, LibsDisguises | 이름표·충돌·사이드바 플러그인. 증명: 만든 팀 패킷이 클라이언트에 같은 바이트로 도착 | M | Sonnet high | — | scores shim, SchemaPacketReverse |
| T-186 | P1 | FIX(호환) | 입자: `ParticleType`·`ParticleOptions` shim, `level_particles` 두 방향, 메타데이터 particle·particles 종류 | G8 | 효과 플러그인. 증명: 입자 종류별 왕복 + 클라이언트 바이트 | M | Sonnet high | — | particles shim, EntityDataBridge |
| T-187 | P1 | FIX(호환) | 속성 레지스트리(`WrappedAttribute`)·`update_attributes` 되돌리기, `VillagerType`·`VillagerProfession`(→ `WrappedVillagerData`, 메타데이터 villager_data), 고양이·늑대·개구리·그림 변형 값 | G9·G10 | 변장·속성 플러그인. 증명: 값 종류별 왕복 | M | Sonnet high | — | 레지스트리 shim, EntityDataBridge |
| T-188 | P1 | FIX(호환) | NMS `Entity` 의 `SynchedEntityData` 필드(`getEntityWatcher`), `ChunkMap`·`ChunkMap$TrackedEntity`·`ServerEntity`(`getEntityTrackers`) | G11, LibsDisguises | 반치트·변장. 증명: 서버 엔티티의 감시자 값 = 클라이언트가 받은 메타데이터 | L | Opus high | T-122(엔티티 손잡이)와 순서 조율 | entity shim |
| T-189 | P1 | FIX(호환) | 나머지 Furnace 송신 종류 되돌리기: `player_chat`·`disguised_chat`·`delete_chat`·`boss_event`·`commands`·`custom_payload`·`open_screen`·`merchant_offers`·`map_item_data`·`explode`·`block_entity_data`·`login`·`respawn`·`recipe`·`update_recipes`·`update_tags`·`update_advancements`·`award_stats`·`server_links` + `deepClone` 실패 4종(`boss_event`·`interact`·`update_advancements`·`status_response`) — **`interact` 먼저**(T-180 뒤 받는 리스너에 실제로 와서 NPC 클릭·반치트가 `deepClone` 을 부른다, PR #389 검토 S1) | G4·G13 | 채팅(InteractiveChat)·보스바·GUI 플러그인. 증명: `SchemaPacketReverseTest` 표에서 종류가 빠짐 + 종류별 왕복 | L(종류별로 쪼갬) | Sonnet high | T-180 뒤 | SchemaPacketReverse, TypedPacketBridge |
| T-190 | P1 | ADD(호환) | 다른 플러그인 1.21.1 모듈의 없는 클래스: 발전 과제 6종·`DataComponentPatch`·`PlayerChatMessage`·`ChatDecorator`·`ComponentSerialization`·`Equipable`·`PlayerHeadItem`(InteractiveChat), `EntityDimensions`·`HumanoidArm`·`FeatureFlagSet`·`RegistryLayer`·`CraftRegistry`·`CraftNamespacedKey`·`CraftArt`·`CraftCat/Frog/Wolf`(LibsDisguises), `EmptyBlockGetter`·`BlockEntity`·`RegionFile`(Orebfuscator), 지도 `CraftMapView`·`CraftMapCursor`·`RenderData` | 감사 문서 4장 | 실제 jar 로 `NmsCompatReport` 멤버 단위 확인 뒤 범위 확정 | M~L | Sonnet high | — | nms shim |
| T-191 | P2 | FIX(호환) | NBT 입출력 `NbtIo`·`NbtAccounter`(→ `NbtBinarySerializer`·`NbtTextSerializer`), `MinecraftReflection` 이 못 찾는 나머지(`Stats`·`ServerStatus$Version/$Players`·`GsonHelper`·`NbtOps`·`Crypt`·`PlayerList` 모양) | G12·G14 | 증명: 바닐라와 같은 NBT 바이트(기존 Furnace NBT 코덱과 대조) | M | Sonnet medium | — | nbt shim |
| T-192 | P2 | FIX(운영) | 별명 시도 경고 정리 — **D1 확정(11-15): 기동 때 플러그인마다 요약 한 줄, 이름별 상세는 설정 키로 켬**(`docs/user-todo/entries/archive/2026-11-14-protocollib-audit.md`) | 감사 2-3 | 기동 로그 21줄(많이 쓰면 수백 줄) → 결정대로 | S | Sonnet medium | D1 | NmsLinker |
| T-193 | — | FIX(호환) | FAWE 가 접속·상호작용마다 부르던 Bukkit API: `Material.isLegacy()`, `Player.isSneaking()`, `org.bukkit.Effect` | 도미니코 기동 로그 | **병합(PR #364)** — 남은 FAWE API 목록은 T-141 스레드가 맡는다 | S | — | — | Bukkit API |
| T-194 | P2 | 측정 도구 | ProtocolLib Probe 를 수동 도구로(`tools/compat-probe/`, jar 경로를 인자로, 결과 표를 고치기 전·뒤 비교). jar 는 커밋하지 않음 | 감사 1장 | 위 TASK 의 회귀 확인. CI 에는 넣지 않음 | S | Sonnet medium | — | tools |
| T-195 | P1 | FIX(호환) | 메타데이터 값 종류 vector3·quaternion·optional_global_pos 두 방향(JOML 을 호환 로더에, 필요할 때 내려받기 — 바닐라 libraries.list 에 있음) | PR #367 검토 R4 | 디스플레이 엔티티 홀로그램(텍스트 디스플레이 scale·translation·회전)과 회복 나침반 위치 메타데이터가 리스너·플러그인 보내기에서 동작. 증명: 종류별 왕복 + 클라이언트 바이트 | M | Sonnet high | — | EntityDataBridge, EntityDataSerializers |
| T-196 | P1 | ADD(호환) | 다른 region·다른 차원으로의 엔티티 `teleport()`: API 는 지금처럼 동기처럼 보이게 두고(Paper 처럼 `true`/`false` 와 `teleportAsync` Future), 안에서 현재 소유 region 이 엔티티를 떼어 도착지를 소유한 region 스레드에 넘긴다(핸드오프). **도미니코 승인 11-15** | `docs/user-todo/entries/2026-11-08-movement.md` 결정 | 플러그인이 `/tp`·`/warp`·`teleport(otherWorldLocation)` 를 먼 곳으로 불러도 Paper 처럼 성공하고 `true`. 증명: 같은 region·다른 region·다른 차원·탈것·승객 조합에서 이동 뒤 엔티티 수·NBT·이벤트 순서가 Paper 규칙과 같고, 핸드오프 도중 청크 언로드·접속 종료·사망에도 엔티티 복제·소실 없음(경합 시험) | M~L | Opus high | T-141 | Entity, Region, CraftEntity |

여는 순서(D2 확정 11-15: P0 먼저, T-141 병행): T-180 과 T-181 을 먼저 병렬로(파일이 다름), T-184 는 T-181 과 shimgen 이 겹치므로 같은 스레드나 바로 뒤. T-182 는 T-180 뒤. T-193 은 PR #364 로 끝났다. 나머지 P1 은 파일이 안 겹치게 둘씩.

## 12. FAWE 통합·Paper 대조 — N2b-6 후속 (2026-11-16)

노트북 실측(`docs/feature-parity/compat-nms-n2b6-2026-11-16.md`)에서 FAWE 2.16.2 대표 편집 7가지가 Paper 와 블록·바이옴·하이트맵 0칸 차이로 끝났다. 남은 차이·구멍:

| 번호 | 우선 | 종류 | 할 일 | 근거 | 수용 조건 | 크기 | 모델 | 선행 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-197 | **P0** | FIX(호환) | (구현: 설계 `compat-nms-n2b5-relight-2026-11-16.md` — 일꾼이 3×3 을 새로 계산해 C 에만 끼우고 계산 중 3×3 검사 붙잡기) N2b-5 빛 다시 계산: `ThreadedLevelLightEngine#starlight$serverRelightChunks` 를 주인 region 에서 대기를 맞춘 뒤 Furnace 빛 엔진으로 그 청크들을 처음부터 다시 계산(하늘빛 원천 포함·가장자리), 바뀐 빛은 저장 표시·빛 갱신 패킷 대상. 지금은 콜백만 부르고 빛은 그대로(D2) | N2b-6 보고서 1·3장(편집 41청크 하늘빛 126,006칸 다름) | 같은 노트북 시나리오에서 편집한 청크의 빛이 Paper 와 같다(대조군의 엔진 차이는 T-202 로 뺀다) | L | Opus high | — | ThreadedLevelLightEngine, LevelLight, ChunkInternals |
| T-198 | **P0** | FIX(호환) | **PR 진행(11-16, `docs/feature-parity/compat-nms-t198-block-entities-2026-11-16.md` — 실제 FAWE 대조는 데스크탑 실측 남음)** — NMS 블록 엔티티 쓰기: `LevelChunk#removeBlockEntity`(다른 스레드 = 거울 일지 — N2b-4 4장 2), `Level#getBlockEntity`(없으면 블록에 맞게 만듦, 바닐라 IMMEDIATE), `BlockEntity#loadWithComponents`·`setChanged`, `Level#removeBlockEntity`. 지금은 블록 엔티티가 든 섹션을 FAWE 가 바꾸면 그 청크 편집이 실패한다 | N2b-6 보고서 5장 2 | 상자·스포너가 있는 곳 `//set`, 상자 `//copy`·`//paste`(내용물 포함)가 Paper 와 같은 region 결과 | M~L | Opus high | — | LevelChunk, BlockEntity, FurnaceChunkMirror, ChunkInternals |
| T-199 | — | FIX(호환) | **병합 예정(PR, 11-16)** — 옛 판 데이터 고치기: `DataFixers#getDataFixer` 가 판을 올리지 않는다 — FAWE 켤 때 `LegacyMapper` "Unknown block" 30줄, 옛 스케매틱이 안 올라감. Furnace 서버 datafix 로 블록 상태·아이템 이름 단계만이라도 | 보고서 5장 3 | 켤 때 오류 0줄, 1.12 스케매틱 붙여 넣기 결과가 Paper 와 같다 | M | Sonnet high | — | DataFixers, 서버 datafix |
| T-200 | — | FIX(호환) | **병합 예정(PR, 11-20)** — 아이템 구성 요소 코덱(`NbtOps` 의 `DynamicOps` 부분 포함, 나머지 T-191 은 남음): `DataComponentPatch.CODEC`(지금 오류 결과)·`ItemStack#getComponentsPatch`·`applyComponents`·`RegistryAccess.Frozen#createSerializationContext` — `NbtOps`(T-191)와 함께 | 보고서 5장 4 | FAWE `//wand`·브러시 아이템, 아이템 NBT 왕복이 Paper 와 같다 | M | Sonnet high | T-191 | DataComponentPatch, ItemStack, NbtOps |
| T-201 | P2 | 확인 | 콘솔 앞 `/`: Paper 콘솔은 떼지 않아 `/pos1`(= `//pos1`), Furnace 는 바닐라처럼 하나 뗀다. Paper 의 정확한 규칙 확인 뒤 Bukkit 명령에만 맞출지 | 보고서 3장 | 같은 콘솔 입력이 같은 명령으로 간다 | S | Sonnet medium | — | ConsoleInput, Commands |
| T-202 | P2 | 측정 | Paper 로 만든 월드를 Furnace 가 열 때 편집 안 한 청크의 빛 값 차이(블록빛 2,668칸·하늘빛 110칸, 대조군에도 있음) 원인 — Starlight 대 Furnace 엔진, 생성 때 가장자리 빛 | 보고서 3장 | 원인 분류와 고칠 것 TASK | S | Sonnet high | — | light |
| T-203 | P2 | ADD(호환) | **`//regen` 완료(11-17, 설계 `docs/feature-parity/compat-nms-t203-regen-design-2026-11-17.md` — 1·2단계 #486, 3단계 `//regen <바이옴>`·4단계 Paper 대조 #487(`compat-nms-t203-regen-paper-2026-11-17.md`). 보통 월드 공급자는 T-210)** — FAWE 나머지 기능의 NMS 표면: `//regen`(ServerLevel 상속 — 등급 C, 대체 경로 필요), `//forest`·`//feature`(Feature#place), 엔티티 복사(`Entity#save`·`load`·`EntityType#create`·`EntityLookup#addNewEntity`), `simulateItemUse`(가짜 플레이어), 그 길이 쓰는 `ServerLevel#destroyBlock`·`LevelChunk#setBiome(4)`·`ChunkPos#rangeClosed`(T-204 설계 1장에서 넘김). 시작 보고서의 없는 기호 목록으로 범위를 정한다 | 보고서 5장 6 | 기능별 Paper 대조 | L(기능별로 쪼갬) | Opus high | T-198 | nms shim |
| T-204 | P1 | ADD(호환) | **완료(11-17, 설계 `docs/feature-parity/compat-nms-t204-side-effects-design-2026-11-16.md` — 1단계 FullChunkStatus #468·2단계 NativeAccess 부수 효과 #472·3단계 예약 틱·놓기 상태 다리 #474·4단계 FAWE 실측 #477·#480(상속해도 되는 shim). 후속: //fixblocks 뒤 레드스톤 한 칸이 실행마다 갈림 — 원인 확정: FAWE 다중 스레드 편집 경쟁(데스크탑 실험에서 `queue.parallel-threads: 1` 이면 Paper·Furnace 모두 20번 중 갈림 0, 기본 16 이면 20번 중 6번). 겹친 첫 읽기 `CharBlocks` 기전은 미확정. Paper 가 더 자주 갈려(10번 중 5번, Furnace 1번) "Furnace 가 창을 넓힌다"는 근거는 데이터가 뒷받침하지 않는다. `context-notes/2026-11-17-t204-fawe-threads-confirm.md`)** — FAWE NativeAccess·부수 효과 묶음: `Level#blockUpdated/sendBlockUpdated/onBlockStateChange/updateNeighbourForOutputSignal`, `BlockState#onPlace/handleNeighborChanged/triggerEvent/updateNeighbourShapes/updateIndirectNeighbourShapes/canSurvive/…`, `Block#updateFromNeighbourShapes/getStateForPlacement`, `Fluid#getTickDelay`·`ServerLevel#scheduleTick`, `ServerChunkCache#blockChanged`, `FullChunkStatus`·`LevelChunk#getFullStatus`, `LevelChunk#setBlockState(4)`(`setBiome(4)`·`destroyBlock`·`rangeClosed` 는 T-203). 서버의 `Level#setBlock` 플래그 길을 쪼갠 호출로 잇고(주인 region 규칙, 다른 스레드는 거울 일지) `FullChunkStatus` 는 첫 작은 PR | `compat-real-plugin-gaps-2026-11-16.md` 2장 D | FAWE 부수 효과를 켠 편집(물·문·레드스톤 `//set`)과 한 칸 쓰기가 Paper 와 같은 틱 진행(유체 틱 예약·이웃 갱신) | L | Opus high | T-198 | NativeAccess, Level, BlockState, ChunkInternals |
| T-205 | P1 | ADD(호환) | **구현(2026-11-16, `compat-nms-t205-light-surface-2026-11-16.md`) — Paper 원문 대조 결과 getDataLayerData 는 사본·queueSectionData 는 Paper 처럼 무시(거울 일지 아님), 스냅샷 빛은 쓰기 시 복사.** FAWE 빛 표면 묶음 B: `ThreadedLevelLightEngine#checkBlock/getLayerListener`·`LevelLightEngine#checkBlock/queueSectionData`·`LayerLightEventListener#getDataLayerData/getLightValue`·`ServerLevel#getRawBrightness`. 다른 스레드 읽기는 공개 스냅샷에 빛 사본, `checkBlock` 은 주인에게 보내 검사 걸기(T-197 붙잡기 규칙), `queueSectionData` 는 Paper 처럼 무시(원래 정의의 "거울 일지 쓰기"는 바닐라 동작이라 따르지 않음) | `compat-real-plugin-gaps-2026-11-16.md` 2장 B, `compat-nms-n2b5-relight-2026-11-16.md` 8장 | FAWE `//removelighting`·`//getlighting`·`//setlight`, NativeAccess 한 칸 쓰기 뒤 빛이 Paper 와 같다 | M~L | Opus high | T-197 | LevelLightEngine, DataLayer, ChunkReadView, ChunkInternals |
| T-206 | P2 | PERF(호환) | 빛 다시 계산(T-197) 설치가 편집과 겹칠 때 느림: 얼린 뒤 블록이 바뀐 청크는 하늘빛 원천을 청크째 다시 센다(0.08~0.1 ms/청크) → 틱 예산 0.25 ms 안에 3청크쯤이라 1024청크가 14~17 s. 바뀐 섹션·열만 다시 세거나 일꾼 원천에 바뀐 칸만 고치기 | `compat-nms-n2b5-relight-2026-11-16.md` 6장 M1·M3, PR #439 검토 제안 1 | 같은 M3 장면(편집 + relight)에서 1024청크 ≤ 4 s, 원천·빛이 지금과 같다 | M | Opus high | T-197 | Relight, ChunkLevel.installRelight, SkyLightEngine |
| T-207 | P2 | PERF | 빛 다시 계산 타일 준비(100컬럼 얼리기·계산 세계 만들기, 약 0.5 ms)를 쪼개 틱 예산 안에 넣기 — 지금은 "첫 일은 늘 한다"로 준비 하나가 통째로 한 틱에 얹혀 relight 만 돌 때 p95 +0.7~1.1 ms(합격선 +1 ms 경계) | 같은 문서 6장 M3, PR #439 검토 제안 3 | relight 만 장면 p95 +0.5 ms 이하(끔·켬), 결과 같음 | M | Opus high | T-197 | Relight.prepare, RelightCompute |
| T-208 | P3 | FIX(시험) | 빛 다시 계산(T-197) 틱 예산의 hold 판정 다듬기 두 가지: ① 수동 시계에서 시험이 낸 틱(manualPass) 차례는 hold 가 아니라 예산이 걸려, 미룬 일이 다음 시험 틱까지 멈춘다 — 시험이 틱을 더 내지 않고 relight 끝만 기다리면 걸린다(지금 시험은 이 길을 안 탐). 수동 시계면 예산을 끄는 쪽이 단순. ② `Region.relightHeldRun` 은 `runTick` 에서만 정해져 drain 차례(`runUrgentDrain`)는 직전 값을 쓴다 — 예산 계산이 한 차례 어긋날 뿐 영향 없음, drain 차례에서도 맞게 정하기 | PR #439 d853e0aa6 검토 사소한 것 2건 | 수동 시계에서 시험 틱을 낸 뒤 relight 끝만 기다리는 시험이 통과, drain 차례 판정이 그 차례 기준 | S | Sonnet high | T-197 | Region.runTick/runUrgentDrain, Relight.overBudget |
| T-209 | P2 | PERF(호환) | **완료(11-17, 서버 섹션 저장소를 펼치지 않고 data 로 넘김·판이 그대로면 칸을 안 읽음 — FAWE 꼴 묶음 읽기 섹션당 51 µs → 1.9 µs. 근거 정정: 데스크탑 확정 실험에서 갈림은 FAWE 다중 스레드 몫이고 Paper 가 더 자주 갈려, 이 작업의 가치는 성능이다. `context-notes/2026-11-17-t209-first-section-read.md`, 벤치 `FirstDataReadBench`)** — 주인 아닌 스레드의 첫 섹션 읽기(NMS `PalettedContainer.data` 장벽 실체화)를 Paper 꼴 필드 읽기 수준으로 줄인다. 지금 약 140~200 µs(p90 약 500 µs) 대 Paper 꼴 약 5 µs — 같은 FAWE 에서 CharBlocks 겹친 첫 읽기 경쟁 창이 넓어 `//fixblocks` 결과가 Paper 보다 자주 갈리고(T-204 후속), FAWE 큰 편집 읽기도 느리다(섹션 1만 개에 약 1.4 s). 후보: `furnaceDataFromIds` 의 칸마다 `HashMap<Integer,Integer>` 박싱 조회를 원시 배열로, 공개 시점 미리 만들기(틱 비용·안 읽는 섹션 낭비를 재서 판단). 측정을 시험이나 도구로 남긴다 | `context-notes/2026-11-17-t204-redstone-flaky.md`, PR #484 검토 조건 2 | 같은 측정(서버가 막 바꾼 섹션, 주인 아닌 스레드의 첫 `data` 읽기)이 Paper 꼴에 가깝게 줄고, 그 시간으로 `tools/compat/fawe-paper/charblocks-race` 비율이 그만큼 내려간다. 결과(읽은 내용)는 그대로(`NmsMirrorTest`) | M | Opus high | T-204 | PalettedContainer, ChunkReadView |
| T-210 | P2 | ADD(호환) | **바이옴 공급자 월드 완료(11-17, 설계 `docs/feature-parity/compat-t210-biome-provider-worlds-2026-11-17.md`)** — Bukkit `WorldCreator#biomeProvider`·Furnace `WorldCreator.Builder#biomeProvider` 로 만드는 보통(저장되는) 월드: 노이즈 생성기(모든 환경)와 오버월드 높이 평지(기후 0, 바닐라 `FlatLevelSource(settings, 원천)`), level.dat `biome_provider` 표시와 다시 열기 규칙(자동 불러오기·`/worlds load` 는 공급자를 다시 줄 때까지 안 연다 — 결정 E1), `CraftWorld#getBiomeProvider`, 추가 FLAT 을 바닐라 평지 생성기·level.dat 설정으로(결정 E2), T-203 D3(평지 `//regen <바이옴>`). `ChunkGenerator` 다리는 T-217 | `compat-nms-t203-regen-design-2026-11-17.md` 2.4 | 공급자를 준 `createWorld` 의 청크 = Paper(CraftBukkit `CustomWorldChunkManager`) 결과, 재시작 뒤에도 같은 공급자로 열린다 | M | Opus high | T-203 | CraftServer, WorldManager, ProvidedBiomes |
| T-211 | P1 | ADD(호환) | **완료(11-17, 설계 `docs/feature-parity/compat-nms-t211-world-surface-2026-11-17.md`) — 1단계(나무·지형지물 배치: `ConfiguredFeature`/`PlacedFeature#place`, Paper 쓰기 기록 필드, `WorldGenLevel`·`BlockStateListPopulator`·`CraftBlockState`) 완료, 2단계(구조물: `Structure#generate`·`StructureStart`·`BoundingBox`·`getBiomeSource`·`randomState`·`structureManager`/`getStructureManager`, 설계 7장) 완료, 3단계(`getShade`·`getChunkIfLoadedImmediately`·`enabledFeatures`(`FeatureFlagSet`)·`getBiomeManager`(`BiomeManager`)·`getCurrentDifficultyAt`(`DifficultyInstance`)·`destroyBlock` 4인자·`Clearable` — 서버 `Clearables` 의 주크박스·독서대·장식 단지 빈칸도 고침, 설계 9장) 완료, 엔티티 멤버는 T-212, `BlockDestroyEvent` 는 T-224, 유체 읽기 원천은 T-220, 구조물 몹은 T-221, 노이즈 아닌 월드의 구조물은 T-223.** NMS shim 점검(`docs/feature-parity/compat-nms-shim-audit-2026-11-17.md`) 우선순위 1 — **FAWE 나머지 서버 월드 면**: `ServerLevel`·`Level` 의 `getBiomeManager`·`getChunkIfLoadedImmediately`·`captureBlockStates`/`captureTreeGeneration`/`capturedBlockStates`(Paper 필드)·`addFreshEntity(Entity, SpawnReason)`·`addFreshEntityWithPassengers`·`destroyBlock(4인자)`·`enabledFeatures`·`getCurrentDifficultyAt`·`getEntities`(`LevelEntityGetter`)·`getShade`·`structureManager`/`getStructureManager`·`getSharedSpawnPos`·`getTypeKey`·`paperConfig`, `Structure.generate`·`ConfiguredFeature.place`·`PlacedFeature.place`·`ChunkGenerator.getBiomeSource` — `//forest`·`//feature`·구조물 붙여 넣기. 멤버마다 Paper 원문 동작을 확인해 구현(값을 지어내지 않는다) | 점검 3장 A | FAWE 해당 기능이 Paper 와 같은 결과 | L | Opus high | T-203 | ServerLevel, Level |
| T-212 | P1 | ADD(호환) | **완료(11-20, 설명서 `docs/feature-parity/compat-nms-shim-fill-2026-11-20.md` — FAWE 2.16.2 대조 없는 심볼 35→8, 남은 8 은 FAWE 가 타지 않는 갈래(7장). 엔티티 저장·지우기·만들기·넣기 #514, 옛 도식 변환·아이템 이름 #520, 월드에 없는 가짜 플레이어 #525, 아이템 쓰기와 블록 놓기 이벤트 #526, 활·쇠뇌·삼지창 6.6. 낚싯대는 거절 유지, `PlayerReadyArrowEvent`·`EntityShootBowEvent` 는 T-242.)** NMS shim 점검 우선순위 2 — **엔티티 쓰기·가짜 플레이어(N4a)**: `Entity.absMoveTo`·`discard`·`load`·`save(CompoundTag)`·`setUUID`·Paper 필드 `generation`/`spawnReason`, `EntityType.create(Level)`·`canSummon`·`isEnabled`, `ServerPlayer` 상속 허용(`@NmsInheritable`)과 생성자 `(MinecraftServer, ServerLevel, GameProfile, ClientInformation)`·`gameMode`·`getAttribute`·`isInvisible`, `InteractionResult`·`InteractionResultHolder`·`ItemStack.useOn`·`BlockState.useItemOn` | 점검 3장 B | FAWE `//copy -e`·`//paste -e`·가짜 플레이어 도구가 Paper 와 같다 | L | Opus high | T-211 | Entity, ServerPlayer |
| T-213 | P2 | ADD(호환) | NMS shim 점검 우선순위 3 — **레지스트리·아이템 구성 요소 상수**: `BuiltInRegistries.ENTITY_TYPE`·`PARTICLE_TYPE`·`CHUNK_STATUS`·`DATA_COMPONENT_TYPE`, `Registries.ADVANCEMENT`·`LOOT_TABLE`·`RECIPE`, `Registry.getTags`, `DataComponents.CONTAINER`·`BUNDLE_CONTENTS`·`CONTAINER_LOOT`, `AdvancementHolder.id/toBukkit`·`RecipeHolder.id/toBukkitRecipe` — T-200 과 한 묶음으로 | 점검 3장 C | 같은 상수를 부르는 플러그인이 Paper 와 같은 값을 본다 | M | Sonnet high | T-200 | BuiltInRegistries, Registries |
| T-214 | P2 | ADD(호환) | NMS shim 점검 우선순위 4 — **지도 렌더러 표면(squaremap·dynmap 류)**: `WorldBorder.getCenterX/getCenterZ/getSize`(서버 다리 확장 필요), `MapItemSavedData` 필드·`Level.getMapData`, `BlockState.getMapColor`, `Biome.getSpecialEffects`·`BiomeSpecialEffects`·`getBaseTemperature`, `BiomeManager`(바이옴 흔들기 포함), `CropBlock`·`StemBlock`·`StainedGlassBlock`, `DimensionType.hasCeiling`·`getStorageFolder`·`LevelResource`·`MinecraftServer.getWorldPath`, `ServerChunkCache.getChunkFuture`·`ChunkHolder.getLatestChunk`·`ImposterProtoChunk`·`BelowZeroRetrogen`·`Heightmap.primeHeightmaps`, `CraftBlock.getNMS/getPosition/getCraftWorld` | 점검 3장 D | squaremap 1.21.1 판이 켜지고 타일이 Paper 와 같다 | L | Opus medium | — | WorldBorder, BiomeManager |
| T-215 | P3 | ADD(호환) | NMS shim 점검 우선순위 5 — **서버 객체·명령 표면(CommandAPI 류)**: `MinecraftServer.getCommands/getAdvancements/getRecipeManager/getFunctions/getWorldData/reloadableRegistries/getProfiler`, Brigadier `Commands`·`CommandSourceStack`·`commands.arguments.*`. 크다 — 쓰려는 플러그인이 보일 때 착수 | 점검 3장 E | 대상 플러그인 지정 뒤 정함 | XL | Opus high | — | Commands |
| T-216 | P1 | 도구 | **부분 완료(11-17)** — ① 완료: Paper 1.21.1 번역 jar 전수 대조를 도미니코 PC 에서 실행(`compat-nms-shim-audit-full-run-2026-11-17.md`, 날것 `-raw.md`). Paper 클래스 7139개 중 shim 946개, 서명 다름 570건, 없음 9881건, 표본 FAWE 77건. 남은 것: 서명 다름 18건(FAWE)은 서술자가 같아 도구 오탐 또는 상위 인터페이스 조회 문제로 보이며 원인 미확인(후속 확인). FriendlyByteBuf netty 반환 타입 81건 일괄 처리 후보. ② Spigot 이름 jar 9개(WorldEdit·TAB·dynmap 등)는 Spigot 대응표를 주고 다시 ③ 표본 jar 늘리기(이 PC 에 squaremap·CommandAPI·Geyser jar 없음) ④ "서명 다름 0" 시험으로 굳히기 | 점검 5장 | 서명 다름 목록이 비거나 사유가 적혀 있다(18건 사유 미확정, ②③④ 남음) | S | Sonnet high | — | NmsShimAudit |
| T-217 | P2 | ADD(호환) | **Bukkit 청크 생성기 월드 완료(11-17, 설계 `docs/feature-parity/compat-t217-chunk-generator-worlds-2026-11-17.md`)** — Bukkit `WorldCreator#generator`(`ChunkGenerator`) 다리: `CustomChunkGenerator` 처럼 `generateNoise/Surface/Bedrock/Caves`(`ChunkData`)·`shouldGenerate*`(Paper 씨앗)·옛 `generateChunkData`(섹션 교체·`BiomeGrid`)·`getBaseHeight`·`getDefaultBiomeProvider`·`getDefaultPopulators`·`getFixedSpawnLocation`, 모든 월드의 `getPopulators`(`LimitedRegion`). 서버: 훅 객체(`generationHooksObject`)·`DECORATION`·`MOBS` 단계·`GenerationChunk#setBiome`·`World#addChunkDecorator`, level.dat `generation_hooks_object` 표시와 다시 열기 규칙(T-210 E1 과 같다). 남은 것 T-218·T-219 | T-210 설계 1장 | `createWorld(generator)` 청크 = Paper 결과(바닐라 단계를 켠 생성기는 난수 순서까지) | L | Opus high | T-210 | CraftServer, WorldManager, GenHooks |
| T-218 | P3 | ADD(호환) | T-217 나머지 — 옛 `BlockPopulator#populate(World, Random, Chunk)`(새 청크가 처음 올라올 때, Paper `LevelChunk#loadCallback`)·`ChunkPopulateEvent`, `LimitedRegion` 의 엔티티(`spawnEntity`·`getEntities`·`createEntity`·`addEntity`)·블록 상태(`getBlockState`·`getTileEntities`·`setBlockState`)·`getFluidData`·`setBiome`·`getComputedBiome`·`generateTree`·`scheduleBlockUpdate`·`scheduleFluidUpdate`·`getMoonPhase`·`lineOfSightExists`·`hasCollisionsIn`(지금은 `UnsupportedFeature`), `RegionAccessor` 기능 플래그 몫, Bukkit `World` 가 `RegionAccessor` 를 넓히기(틱 전 `getFixedSpawnLocation` 에서 `getHighestBlockYAt` 시험 포함), WorldInitEvent 를 스폰 청크 만들기 전에(그 이벤트에서 더한 BlockPopulator 가 스폰 청크에도 돌게), 다른 시드 `//regen` 임시 월드의 생성기 시드, `ChunkGenerator#canSpawn` 기본 본문 | T-217 설계 3장 | 같은 BlockPopulator 가 Paper 와 같은 블록·엔티티를 남긴다 | M | Opus high | T-217 | BukkitChunkGenerators, LimitedRegion |
| T-219 | P3 | ADD(호환) | **기본 세 월드 생성기 플러그인 완료(11-17, 설계 `docs/feature-parity/compat-t219-default-world-generators-2026-11-17.md`)** — `furnace.properties` `world-generator.<차원>`·`world-biome-provider.<차원>`(= bukkit.yml `worlds.<이름>.generator`·`biome-provider`, 결정 G2 추천안). STARTUP 플러그인 뒤 형식 어댑터(`PluginFormat#defaultWorldGeneration`)에 묻고 아직 청크를 만들지 않은 디스크 생성기의 바탕을 바꾼다(`AnvilWorldSource#replaceBase`). 스폰·스폰 청크는 그 뒤(Paper 순서), Paper 설정 가져오기도 옮긴다 | T-217 설계 3장 | 설정한 기본 월드의 청크 = Paper 결과 | M | Opus high | T-217 | FurnaceMain, CraftServer |
| T-222 | P3 | ADD(호환) | **이름별 월드 생성기 설정 완료(11-17, 설계 `docs/feature-parity/compat-t222-named-world-generators-2026-11-17.md`)** — Paper `CraftServer#createWorld(WorldCreator)` 는 같은 이름·키 검사 뒤 생성기·공급자가 비면 각각 bukkit.yml `worlds.<이름>.generator`·`biome-provider`(`getGenerator(이름)`·`getBiomeProvider(이름)`)로 채운다(Paper 1.21.1 jar 바이트코드 대조). `furnace.properties` `world-generator.name.<월드 이름>`·`world-biome-provider.name.<월드 이름>` 을 더하고 Bukkit `createWorld`·`CraftServer#getGenerator/getBiomeProvider` 를 연결, Paper 설정 가져오기는 `worlds.<다른 이름>` 도 옮긴다 | T-219 설계 2.1·3장 | 같은 bukkit.yml 로 만든 추가 월드 = Paper 결과 | S | Sonnet high | T-219 | CraftServer, PaperConfigImport, WorldSettings |
| T-220 | P2 | FIX(호환) | 플러그인 레벨로 놓는 지형지물의 유체 읽기(T-211 설계 5장 1): Furnace 지형 생성 코드는 유체를 사본(이번 배치가 쓴 것 포함)의 블록에서 읽는다. 평범한 populator 는 Paper 도 같지만, FAWE populator 는 쓰기를 서버 레벨 기록으로 돌리고 유체는 `BlockStateListPopulator#getFluidState` → 실제 월드에서 읽어 이번에 쓴 칸의 유체를 모른다. 유체 읽기를 통로(플러그인 레벨의 `getFluidState`)로 묻게 해 원천을 Paper 와 같게 한다 | T-211 설계 5장 | 물가에서 `//forest`·`//feature` 결과 = Paper | M | Opus high | T-211 | FeatureWorldView, LiveFeatures |
| T-221 | P2 | ADD(호환) | **완료(11-20, 설계 11절 — 서버 월드젠·`/place`·플러그인 레벨 세 길 모두 바닐라 차례로 마무리, 피글린·익사체·이글루 주민 차이도 고침).** 플러그인이 부른 구조물 배치의 몹(T-211 설계 7.3): 바닐라는 구조물 몹(마을 주민·약탈자·피글린·마녀·고양이·엘더 가디언·저택 몹·익사체 등)을 `Mob#finalizeSpawn` 으로 마무리하며 레벨의 `getRandom()` 에서 뽑는다(FAWE 는 배치 난수와 같은 원천을 준다). 서버에 그 뽑기가 이식되지 않아 지금은 그 자리에서 `UnsupportedNmsCall` — 마을·약탈자 전초기지·보루 잔해·마녀 오두막·바다 유적·삼림 대저택·해저 유적(익사체 표시)이 해당. 몹 종류별 finalizeSpawn 난수 차례를 이식하고, 플러그인 레벨로 엔티티를 넘기는 길(NMS 엔티티 객체)을 만든다 | T-211 설계 7.3 | FAWE `//structure` 로 마을 등이 Paper 와 같은 블록·몹 | L | Opus high | T-211 | FeatureWorldView, TemplatePlacer, 구조물 조각 |
| T-223 | P3 | ADD(호환) | 노이즈 생성기가 없는 월드(평지·빈 월드·Bukkit 생성기 월드)의 플러그인 구조물 생성(T-211 설계 8장 (6), 검토 #497 권장): 지금은 `Structure#generate` 가 `UnsupportedNmsCall`. Paper 는 그 월드의 생성기·바이옴 원천으로 시작 자리를 찾아 `//structure` 가 된다. 구조물 엔진을 노이즈 생성기 밖(평지 높이·고정 바이옴·Bukkit 생성기 높이 질의)에서도 돌게 한다 | T-211 설계 8장 | 평지 월드 `//structure` 결과 = Paper | M | Opus high | T-211 | StructureEngine, FeatureInternalsImpl |
| T-224 | P3 | ADD(호환) | **완료(11-20, 노트 `docs/feature-parity/context-notes/2026-11-20-t224-block-destroy-event.md`) — 서버 `BlockDestroyEvent`(furnace-api)·호환 `com.destroystokyo.paper.event.block.BlockDestroyEvent`. 구독자가 있을 때만 Paper 순서(경험치 먼저), 없으면 바닐라 순서. 찾은 별개 구멍: 물 물약이 맞힌 칸의 불·모닥불·양초를 끄지 않는다(바닐라 `ThrownPotion#dowseFire`, 로드맵 번호 미배정).** Paper `BlockDestroyEvent`(T-211 설계 9.2): Paper 는 `Level#destroyBlock` 에서 듣는 쪽이 있으면 이 이벤트를 불러 취소·효과 블록·효과 끄기·떨굼·경험치를 바꾸게 한다. Furnace 서버는 블록 부수기(물·덩굴·명령·플러그인 `destroyBlock` 등 모든 길)에서 부르지 않는다. 서버 이벤트로 더하고 호환 계층이 Paper 이벤트로 옮긴다 — 경험치를 미리 뽑는 Paper 순서는 바닐라와 다르므로(설계 9.2) 듣는 쪽이 있을 때만 그 순서를 쓸지 정해야 한다 | T-211 설계 9.2 | 이벤트를 취소하면 블록이 그대로, 효과·떨굼·경험치 바꾸기가 Paper 와 같다 | M | Opus high | T-211 | ChunkLevel#destroyBlock, 이벤트 |
| T-226 | P2 | OPT | **측정 먼저(11-20 검토, `docs/audit/opt-candidates-serpool-spawnchunk-2026-11-20.md`)** — 본문 직렬화 풀(`ChunkWorkerPool`, FIFO)에서 미리 직렬화가 요청된 일 앞에 서는 것을 두 차선 큐(요청 우선, 승격·시간 상한)로. 1단계: `hop.serpool` 을 요청·미리로 나누고 큐 깊이 기록(chunktrace). 2단계는 요청 일 풀 대기가 100ms 넘거나 미리 일의 2배일 때만 | R0 노트북(B 풀 대기 277~753ms, A 68~142ms; 클라우드는 B 가 6초 → 0.1초로 좋아짐) | 붐빌 때 지금 보낼 청크 본문 대기만 줄어듦(처리량 불변). 증명: 직렬화 바이트 동일·청크 해시 동일 | S+M | Sonnet high | — | World, ChunkWorkerPool |

## 13. 넓은 호환·쉬운 버전업 구조 (2026-11-20)

설계 `docs/roadmap/broad-support-version-scaling-2026-11-20.md`, 결정 `docs/user-todo/entries/2026-11-20-shim-coverage-plan.md`(D1~D3, 11-20 추천대로 확정). 바닐라 서명표(빌드 때 개발자·CI 캐시에서만 생성, 커밋 안 함)로 shim 의 선언·상수를 생성하고 사람은 연결 명세와 판과 무관한 핵심 층만 쓴다. 1단계(T-227·227·232·233·237)는 결과 불변이라 바로 나란히.

| 번호 | 우선 | 종류 | 할 일 | 근거 | 수용 조건 | 크기 | 모델 | 선행 | 파일 |
|---|---|---|---|---|---|---|---|---|---|
| T-227 | P1 | 도구 | `vanilla-extract` 에 `sig-table` 도구: 이름 푼 바닐라 jar·Mojang 이름 Paper 서버 jar(paperweight userdev)·`paper-api` 에서 서명표(클래스 접근·상위·인터페이스, 멤버 이름·서술자·접근 — 바이트코드 몸통은 읽지 않음)를 캐시에만 | 설계 4.2, 시제품 `furnace/shim-coverage-plan-2026-11-20/` | 1.21.1·26.1 서명표 생성, Paper 표가 CI 에서 닿는지 기록, 저장소·jar 에 서명표 없음 | M | Sonnet high | V-05 | tools/vanilla-extract |
| T-228 | P1 | 도구·시험 | shim 서명 관문(CI light): 컴파일된 shim ↔ 서명표(이름·서술자·static·final·접근·상속·레코드/열거형, JVM 해석 규칙대로 상위 사슬). 의도한 차이만 이유와 함께 기준선 파일에. 같은 PR 에서 기준선을 채우고 실패 모드로 켬. T-216 정례화 흡수 | 설계 2.2(서술자 다름 185·상속 다름 297)·5.1 | 새 차이가 생기면 CI 실패, 기준선 줄마다 이유 | M | Sonnet high | T-227 | furnace-compat-paper 시험, .github |
| T-229 | P1 | STR(호환) | **1단계 완료(11-20, 기록 `docs/feature-parity/compat-shim-generator-2026-11-20.md`, 형식 `furnace-compat-paper/src/shimspec/README.md`) — 명세·잠금 파일·손 조각 → 생성, 구현 없는 추상 메서드 색인, 시범 이전(지형지물 8개, javap 다름 2곳(`TreeConfiguration` 구멍 메움·`NmsSymbols` 규칙) + 새 `ShimCtor` 목록화). 남은 것: 손 shim 패키지별 이전(T-232 와 함께)** shim 생성기 뼈대: 서명표 + 연결 명세 → 선언(상속·인터페이스·플래그)·위임 몸통·부분 클래스 합치기(패킷 `@@` 방식 일반화), `NmsSymbols` 의 "구현 없는 추상 메서드 = 없음" 판정과 빌드 때 만든 색인. 손 shim 은 패키지 단위로 옮기며 javap 전후 같음 증명 | 설계 4.3 | 옮긴 패키지 javap 같음(상속 구멍 메운 곳만 다름, 목록화), 생성 소스에 리플렉션·invokedynamic 없음 단언 | L | Opus high (+독립 검토 Sonnet high) | T-227·T-228 | furnace-compat-paper(shimgen, nms) |
| T-230 | P2 | ADD(호환) | 데이터 상수 클래스 생성(`Blocks`·`Items`·`EntityType`·`SoundEvents`·`Attributes`·`MobEffects`·`DataComponents`·`BuiltInRegistries`·`Registries` 키 …), `gen-nms-constants.py` 흡수. T-213 은 이 과제의 첫 소비자 | 설계 3장 ② | 표본이 부르는 상수 전부 Paper 와 같은 값·같은 객체 정체성 | M | Sonnet high | T-229 | shimgen |
| T-231 | P2 | ADD(호환) | **블록·아이템 완료(11-23, 기록 `docs/feature-parity/compat-shim-kinds-t231-2026-11-23.md` — 종류 표 + 상위 공통 연결 `@each`, 블록 클래스 241·아이템 86, 모든 블록·아이템 객체 클래스가 바닐라와 같음 시험). 엔티티 종류도 완료(11-23, T-232 와 같은 PR)** 블록·아이템·엔티티 종류 클래스 계층 생성(`Blocks.WHEAT instanceof CropBlock` 등, 선언 + 상위 클래스 공통 연결). "블록 → 바닐라 클래스 이름" 표는 vanilla-extract 가 추출해 커밋 | 설계 3장 ①② | 모든 블록·아이템·엔티티 종류의 `instanceof` 가 바닐라와 같음(차분 시험) | M | Sonnet high | T-229·T-230 | shimgen, 리소스 |
| T-232 | P1 | STR(호환) | **형식·소유 검사 생성 완료(11-20, T-229 와 같은 PR — 메서드 연결 줄은 손 몸통까지 검사 종류 필수, `read=owner`·`write` 는 생성 몸통이면 첫 줄에 소유 규칙 호출·손 몸통이면 빌드 시험이 첫 호출을 봄, 생성 시험이 다른 스레드 쓰기 던짐을 봄). **엔티티 사슬 이전 완료(11-23, 기록 `docs/feature-parity/compat-shim-entity-chain-t232-2026-11-23.md` — 엔티티 종류 표 129 + 상위 사슬 생성, 소유 규칙 `NmsEntityOwner`, 시운전 판정: 선언·위임은 명세, 길 고르기는 조각 + `@hand`). 남은 것: `ServerPlayer`·`ServerLevel`·`ItemStack`·`MinecraftServer` 이전** 연결 명세 형식(`src/shimspec/*.spec`) + 소유 스레드 검사 생성 + "다른 region 스레드에서 쓰기는 던진다" 생성 시험. 엔티티 사슬부터, 그다음 `ServerLevel`·`ItemStack`·`MinecraftServer` | 설계 4.3·7장 | 옮긴 사슬 javap·벤치 전후 같음, 메서드 연결 전부 검사 종류 명시(`read=owner`·`write` 는 생성 몸통 자동 삽입·손 몸통 빌드 시험), 쓰기 메서드에 `pure`·`read=any` 가 없는지 검토 | L | Opus high | T-229 | furnace-compat-paper |
| T-233 | P2 | 도구(호환) | 덫 사용 계측: (플러그인, 심볼)별 정적 참조·실행 덫 횟수, `furnace compat gaps` 표 내보내기(자동 전송 없음 — D2) | 설계 4.4 | 덫 아닌 경로 비용 0, 문구는 `CompatLang` | S~M | Sonnet medium | — | NmsTrap, NmsCompatReport, 명령 |
| T-234 | P2 | 도구 | 표본 플러그인 약 100개 정적 분석 순위 + `Class.forName` 감지 대상 목록, 정례 보고 `compat-gaps-ranking-<날짜>.md`. Spigot 이름 jar 는 대응표 있는 PC 에서 | 설계 4.4·5.4 | 표본이 부르는 심볼 중 지원 비율이 숫자로 나옴 | M | Sonnet medium | — | nmsShimAudit |
| T-235 | P2 | 시험 | **1a·1b·1c 1단계 완료(11-23, 기록 `docs/feature-parity/compat-vanilla-diff-t235-2026-11-23.md` — 값 클래스 12·NBT 18클래스 차이 0, 찾은 차이 9건 고침. 남은 것: Component·레지스트리 키·블록 상태·아이템, 코덱 퍼징 1d)** 차분 시험 틀: 이름 푼 바닐라 jar 를 격리 로더로 올려 값 클래스(`Mth`·`BlockPos`·`Vec3`·`AABB`·`Direction`·NBT·`Component` 직렬화·레지스트리 키)를 같은 입력으로 견줌. CI 별도 작업(캐시) | 설계 5.2, 시제품 200만 호출 차이 0 | 값 클래스 전부 고정 시드·경계값에서 차이 0 | M | Sonnet high | T-227 | furnace-compat-paper 시험 |
| T-236 | P2 | 도구 | 판 사이 표류 보고: 연결 명세 × 새 서명표 → 같음·서술자만·이름 바뀜 후보·사라짐, 남으면 빌드 실패. 버전업 U-07 이 씀 | 설계 4.5, 2.3 | 1.21.1→1.21.4 서명표로 시운전해 목록이 나옴 | S~M | Sonnet high | T-229 | shimgen |
| T-237 | P3 | 설계(호환) | 몹·연결 처리기 상속(Citizens 류) 설계 — D3 범위대로. 가짜 플레이어는 T-212 | 설계 3장 ⑤ | 설계 문서 + 독립 검토 | 설계 M / 구현 L | Opus xhigh(설계) | T-232, D3 | — |
| T-238 | P2 | 시험 | 바닐라 데이터 생성기 보고서(`packets.json`·`commands.json`·`registries.json`·`blocks.json`) ↔ Furnace 결과(명령 트리·레지스트리·패킷 번호·상태 번호) 대조 | 설계 5.3·9장 | 판마다 자동, 차이는 각각 FIX 과제 | M | Sonnet medium | V-05 | 서버 시험, vanilla-extract |
| T-239 | P2 | 시험 | 데이터 고치기 정답기: 바닐라 `--forceUpgrade` 로 올린 월드 ↔ Furnace 사슬(V-09)로 올린 월드 칸 단위 대조. 홉마다 U-06 증명 | 설계 9장 | 1.21.1 월드 → 다음 판에서 차이 0 | M | Sonnet high | V-09 | 시험 도구 |
| T-240 | P2 | 도구·시험 | Bukkit·Paper API 서명 관문(Furnace `org.bukkit` 재구현 ↔ `paper-api` 서명) + 새 열거형·레지스트리 키·이벤트 뼈대 생성 확대(`gen-bukkit-*.py` 입력을 서명표로). U-07a 를 맡음 | 설계 2.3(1.21.11 까지 98.9% 그대로)·9장 | 서명 차이 0 또는 기준선, 판 올릴 때 새 항목 목록 자동 | M | Sonnet high | T-227 | furnace-compat-paper, tools/compat |
| T-241 | P2 | PERF(호환) | 핫 경로 맞춤 설계 층(설계 4.6, 도미니코 제안 11-20): 생성 몸통에 측정 모드 계수기(`static final` 이라 꺼지면 비용 0)·"많이 불린 연결" 보고 → 기준(초당 1만 회·region 틱 1%·Paper 대비 20% 느림·할당) 맞는 경로만 맞춤 설계(첫 후보: 칸 블록 읽기·패킷 보내기·엔티티 위치·아이템 복사·레지스트리 조회). 일반 연결은 시험 기준으로 남김 | 설계 4.6 | 후보마다 벤치 이득 숫자 + 정답기 시험 같은 결과 + 독립 검토 | 계수기 S, 후보마다 M | 계수기 Sonnet high, 맞춤 설계 Opus high | T-232·T-233 | furnace-compat-paper |
| T-242 | P2 | FIX(호환) | 서버가 Paper 의 활 이벤트 둘을 내지 않는다(접속한 플레이어도): `PlayerReadyArrowEvent`(Paper `Player#getProjectile` 이 화살 후보마다 부르고, 취소하면 그 화살을 건너뜀)와 `EntityShootBowEvent`(활 놓기·쇠뇌 쏘기 — 취소·`setConsumeItem`·`getProjectile` 바꾸기). API 이벤트·서버 `RangedWeapons`(`projectile`·`bowRelease`·`shoot`)·호환 연결. 순서·취소 동작은 Paper 1.21.1 jar 대조로 | `compat-nms-shim-fill-2026-11-20.md` 6.6 | 두 이벤트가 Paper 와 같은 차례·취소 결과 | M | Sonnet high | — | RangedWeapons |
| T-243 | P3 | FIX(호환) | 가짜 플레이어(NMS 로 만든 월드에 없는 플레이어)가 쏜 투사체의 Bukkit `getShooter()` 가, 플러그인이 그 가짜를 놓아 거두어진 뒤에는 null 이다(호환 쪽 찾기 표가 약한 참조). Paper 는 투사체가 쏜 객체를 강하게 쥐어 계속 돌려준다. 서버 투사체가 쥔 쏜 쪽 객체를 다리로 바로 물어 그 핸들의 CraftPlayer 를 만들어 주게 한다(#527 검토) | `compat-nms-shim-fill-2026-11-20.md` 6.6 | 가짜를 놓은 뒤에도 `getShooter()` 가 같은 이름·UUID 의 CraftPlayer | S | Sonnet medium | — | CraftProjectile |
| T-244 | P2 | FEAT(호환) | **완료(11-20)** NMS shim 1번 묶음 — 패킷 버퍼 읽기·쓰기와 플러그인 메시지: `FriendlyByteBuf` 위임 반환형을 Paper 처럼 공변으로, 묶음·선택 값·번호·NBT·키·맞힌 블록·벡터 도우미, `Utf8String`·`CustomPacketPayload`(+`Type`)·`DiscardedPayload`, `connection.send(new ClientboundCustomPayloadPacket(new DiscardedPayload(...)))` 를 Furnace 플러그인 메시지로 | `compat-gaps-ranking-2026-11-20.md`(Axiom·VeinMiner·headpat·squaremap 이 함께 막힘), 설명서 `compat-nms-packet-buffer-2026-11-20.md` | 표본 감사에서 버퍼·플러그인 메시지 쪽 없는 심볼 0(행 224 → 182), 바이트·예외 문구가 Paper 바이트코드와 같음(`FriendlyByteBufHelpersTest`) | M | Opus medium | T-234 | FriendlyByteBuf, TypedPacketBridge, custom/* |
| T-245 | P2 | FEAT(호환) | **완료(11-20)** NMS shim 2번 묶음 — 접속자 목록(`MinecraftServer#getPlayerList`·`PlayerList`·`DedicatedPlayerList`), `isSameThread`(Paper `TickThread.isTickThread` 와 같은 뜻 — 결정 D2-1), `sendSystemMessage`, `Entity#getServer` | `compat-nms-batches-2-4-2026-11-20.md`(Axiom·VeinMiner) | 표본 감사에서 이 묶음 심볼 0, `NmsPlayerListTest` | S | Sonnet medium | T-244 | PlayerList, MinecraftServer |
| T-246 | P2 | FEAT(호환) | **완료(11-20)** NMS shim 3번 묶음 — 플레이어로 블록 부수기(`ServerPlayer#gameMode`·`ServerPlayerGameMode#destroyBlock`·`getGameModeForPlayer`, 다른 region 칸은 넘기고 true — 결정 D3-1), Paper `Block#getExpDrop`, 속성(`Attributes` 31개·`getAttribute`·`AttributeInstance`) | `compat-nms-batches-2-4-2026-11-20.md`(VeinMiner·squaremap) | 손으로 부술 때와 같은 결과(이벤트·드롭·도구·경험치), `getExpDrop` 가 Paper 값과 같음 | M | Opus medium | T-245 | ServerPlayerGameMode, BlockBreaking, attributes |
| T-247 | P2 | TOOL+FEAT(호환) | NMS 감사 "타는 길" 거르기(판 이름 패키지 `v1_21_R1_mojang`·`v766` 등은 1.21.1·프로토콜 767 에 맞는 것만 셈) + Orebfuscator 1.21.1 어댑터의 구멍 9개(`RegionFile` 등 — 서버 `world/anvil/RegionFile` 위에) | `compat-nms-batches-2-4-2026-11-20.md` 4번 | 거르기 뒤 Geyser 실제 구멍 0·Orebfuscator 9 → 0, 순위 표·지원 비율 다시 냄 | 도구 S, Orebfuscator M | 도구 Sonnet medium, RegionFile Opus medium | T-234 | NmsShimAudit, RegionFile |
| T-248 | P3 | FIX(호환) | 못 부수는 블록의 부수기 이벤트 대조: 크리에이티브 칼·삼지창·철퇴(`canAttackBlock`), 권한 없는 관리자 블록(명령 블록 등), 모험 모드 제한일 때 Paper `ServerPlayerGameMode#destroyBlock` 은 취소된 채로 `BlockBreakEvent` 를 부르는 것으로 보이나(PR #531 독립 검토), Furnace `BlockBreaking.destroyBlock` 은 부르지 않고 바로 거짓. 손으로 부수기·NMS `destroyBlock` 둘 다 해당(기존 차이) | PR #531 검토 참고 | Paper 1.21.1 jar 로 세 경우의 이벤트 호출·취소 상태·플러그인이 취소를 풀 때 결과를 확인하고 같게 맞추거나 차이를 user-todo 에 기록, 시험 추가 | S | Sonnet medium | — | BlockBreaking·Region |
| T-249 | P2 | TEST(호환) | **완료(11-23)** 어댑터 의존 방향 CI 검사 — 호환 주 코드는 서버를 안 쓰고, API 는 어댑터 이름을 안 쓰고, `api.internal` 은 허용 목록 서버 클래스만 쓴다. 목록은 줄어들기만(`docs/ops/adapter-boundary.md`). 다음 단계: 호환 항목 내부 이동·훅 통합 → 거울 동기화 훅 뒤로 → 손 shim 이전 | |
| T-250 | P2 | REFACTOR(호환) | **완료(11-23)** 어댑터 분리 2단계 — 호환 전용 공개 API `Furnace#compatOption` 을 다리 `Internals#compatOption` 으로(어댑터는 `CompatOptions.get`), 월드젠 통로 모드 분기를 `FeatureWorldView` 뜻 이름 메서드로 모으고 직접 묻는 곳은 템플릿 배치 엔진 둘만, 보내는 패킷의 가로채기·리스너 안 순서를 `net/PacketTaps` 한 곳으로, `ChunkSection#setVanillaCounts` 패키지 전용. `AdapterBoundaryStaticTest` 가 퍼짐을 막는다(`docs/ops/adapter-boundary.md`). 동작 변경 없음 | |
| T-251 | P2 | REFACTOR(호환) | **완료(11-23)** 어댑터 분리 3단계 — `ChunkColumn`·`Region` 이 NMS 청크 거울을 형 없이 들고 중립 훅 `world.ChunkMirrorOps`(다리 `ChunkInternalsImpl` 이 꽂음)로만 부른다. 맞춤 지점·차례 그대로, 허용 목록 12→10. 측정 `MirrorSyncBench`·`RegionTickBench` 전·후 잡음보다 큰 저하 없음(`docs/ops/adapter-boundary-step3-plan.md`). 3b: 읽기 보기 자료형 3줄은 감싸개 비용(읽기 6~14%) 때문에 이유와 함께 남김 | |
| T-252 | P2 | 도구·시험 | **완료(11-23)** 패킷 코덱 추출기(연구 5.3 안 3) — `vanilla-extract -Pmode=packet-layout` 이 바닐라 패킷 코덱 바이트코드(`StreamCodec.composite`·`Packet.codec` 쓰기 메서드)를 기호 실행해 와이어 모양을 뽑는다(1.21.1 패킷 202개 중 179개가 손 없이, 23개는 분기 등으로 손). 중립 잠금 `protocol-767.layout`(Mojang 이름 없음, 안쪽 값 코덱은 이름 지문)을 커밋하고, 손 스키마(`protocol-767.schema`)와 CI 에서 자동 대조(152개 일치, 스키마 오류 1건 고침), 잠금으로 쓴 무작위 본문을 서버 코덱(범용 + 손)이 같은 바이트로 되쓰는지 시험(103종), CI vanilla-gates 에서 jar 로 다시 뽑아 잠금과 견줌. `version-diff.py` 에 두 판 와이어 모양 차이(1.21.1→1.21.2: 바뀐 23·추가 12·삭제 3) 연결. 기록 `docs/feature-parity/compat-packet-layout-2026-11-23.md`. 다음: 새 판 스키마 뼈대 생성(자바 필드 타입까지), 안쪽 값 코덱(ItemStack·Component 등)과 손 23개 풀기 |
| T-260 | P1 | ADD(호환) | **1단계 완료(11-23)** 전체 껍데기: Paper 서버 서명표에서 호환 계층에 없는 클래스 전부(NMS·CraftBukkit 7,139 중 7,121, Paper 내부·API 빈칸 포함 7,198)의 모양·상속·상수·열거형 상수를 바이트코드로 바로 생성, 별도 jar 로 서버 파일에(도미니코 11-23 결정 A). 동작 없는 멤버는 같은 오류 + 덫 계측 | `docs/roadmap/full-shells-2026-11-23.md` | 전부 올리기·초기화 오류 0(CI vanilla-gates), 저장소엔 지문만 | L | Opus medium | T-227·T-229 | shimgen, NmsSymbols, 서버 build |
| T-261 | P1 | ADD(호환) | **완료(11-23, 설계 `full-shells-2026-11-23.md` 7.4절 — 손 shim 1,504개에 21,579 멤버 합침·인스턴스 필드 2,443 색인·손 열거형 몸통 4개·서명 관문 빠진 멤버 건수)** 이미 있는 클래스의 빠진 멤버(공개 23,085)를 껍데기 멤버로 합쳐 넣기, 인스턴스 필드는 색인만(살아 있는 객체 메모리), 손 열거형 상수를 바닐라처럼 상수별 몸통으로 | 설계 7.3 | 이미 있는 클래스의 서명이 Paper 와 같음(빠진 것 0 또는 이유 기준선) | M | Opus medium | T-260 | shimgen |
| T-262 | P1 | ADD(호환) | 기계 채우기 1: 레코드 성분·기본 메서드, 열거형 상수 값 표(정적 초기화에서 값만), 상수 보유 클래스(T-230 확대). 영역 스레드 공통 형식을 이 PR 이 정함 | 설계 7.1 | T-235 대조 차이 0, 자동 병합 흐름 첫 적용 | M | Sonnet medium | T-260·T-230 | shimgen |
| T-263 | P2 | 도구(호환) | 연결 자동 추론기(조사 2순위): 껍데기 멤버 ↔ Furnace 서버·API 후보 짝 → T-235 대조 통과분만 명세 줄로 | 설계 7.2, `faster-shim-and-version-up-research-2026-11-23.md` 5장 | 영역 하나에서 채택률·오채택 0 측정 | L | Opus high(설계)·Sonnet medium(구현) | T-235·T-262 | shimgen |
| T-264 | P2 | 설계(호환) | CraftBukkit 계층: Furnace `org.bukkit` 구현 객체가 `CraftX` 인스턴스가 되게(`instanceof CraftPlayer`) + `getHandle()` 다리, 그 뒤 Bukkit API 메서드 6,713개 위임 자동 | 설계 7.1·8장 영역 10 | 설계 문서 + 독립 검토 | 설계 M / 구현 L | Opus high(설계) | T-260 | furnace-compat-paper |
