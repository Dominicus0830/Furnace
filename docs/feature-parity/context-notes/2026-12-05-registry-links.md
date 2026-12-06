# 2026-12-05 레지스트리 연결 — Paper 정적 초기화의 등록을 shim 레지스트리에 잇기

## 무엇
- 몸통 복사(BodyCopies)가 막던 "클래스 초기화에서 게임 레지스트리에 등록"(Registry.register*)을 바닐라 부트스트랩처럼 받는다.
  - `Registry.register*`(손 shim 정적 메서드) → `NmsRegistryWrites`: 스택에 바닐라 클래스(net.minecraft·com.mojang)의 `<clinit>` 이 있거나
    레지스트리 부트스트랩을 돌리는 중이면 shim 레지스트리에 넣고, 그 밖(플러그인이 서버가 뜬 뒤 부르는 등록)은 바닐라·Paper 처럼
    `Registry is already frozen` 오류.
  - 서버 값으로 만든 손 레지스트리(블록·아이템·소리·효과·속성·입자 …): 같은 이름의 **서버 값**을 돌려준다(Paper 가 새로 만든 값은 버림).
    데이터 컴포넌트 종류는 뺐다 — 서버에 안 이어진 종류(Raw)는 Paper 가 만든 코덱 있는 종류와 값 형식이 달라 실행 때 거절한다.
  - 서버에 값이 없는 레지스트리(기억 종류·발전 과제 조건·구조물 조각 종류·전리품 함수 …): Paper `BuiltInRegistries` 조각이 손 돕개
    `registerSimple`·`registerDefaulted` 로 `NmsBootstrapRegistry` 를 만든다. 번호는 **바닐라 번호**(`registries/builtin-1.21.1.txt`,
    reports/registries.json 의 protocol_id — 이번에 내장 레지스트리 전부로 늘림)라 조각 하나가 빠져도 뒤 번호가 밀리지 않는다.
    바닐라 목록에 없는 이름·겹친 이름은 거절. 처음 읽을 때 부트스트랩 람다(`registry -> X.FIRST`)로 값 클래스 초기화를 일으킨다.
- 생성기 규칙(BodyCopies): 등록하는 몸통이 읽는 `BuiltInRegistries` 필드가 모두 껍데기 필드(위 부트스트랩 레지스트리)이거나 서버 값에 잇는
  손 레지스트리(`CONNECTED_REGISTRIES`)면 허용. 레지스트리를 인자로 받는 몸통은 `static bootstrap(Registry)` 안에서만 허용. shim 에 몸통이
  있는 메서드(손·채움·연결)는 Paper 몸통을 따라가 보지 않는다(실행 때 도는 것은 shim 몸통). 부트스트랩 람다의 GETSTATIC 은 값 의존이 아니다.
- 빌드 폴더 보고 `build/full-shells/body-copies-removed.tsv`: 멤버마다 빠진 까닭(커밋 안 함).

## 함정
- **레지스트리 객체가 값보다 먼저 있어야 한다.** 손 레지스트리가 `BuiltInRegistries.<clinit>` 안에서 값을 만들면(블록 표·효과 객체 …) 값 클래스의
  초기화 조각이 아직 비어 있는 `BuiltInRegistries` 필드를 읽어 정적 값이 비었다(MobEffect.CODEC·Attribute.CODEC·FluidState·입자 코덱 등 21개 클래스,
  원래 있던 문제). `NmsMappedRegistry.fillOnFirstRead/fillUntil` 로 값을 처음 읽을 때 만든다. 서로 읽으며 채우는 둘(주민 종류·직업)은 잠금을 같이 쓴다.
- 클래스 초기화 도중(같은 스레드)에 레지스트리를 읽으면 JVM 이 초기화를 곧바로 돌려주므로 "다 읽음"으로 적지 않는다 — `NmsBootstrapRegistry.beforeRead`.
- 람다 값의 클래스 이름은 숨은 클래스 번호가 붙어 로더마다 다르다(정답기에서 번호를 뗌).

## 확인
- `RegistryOracleTest`(fullShellsTest): 바닐라 부트스트랩 레지스트리와 번호·이름·값 클래스를 견줌 — 완전 일치 26, 있는 이름은 모두 일치(일부 빠짐) 23, 다름 0.
  플러그인 자리 등록은 frozen 오류.
- 몸통 복사: 메서드 13,599 → 14,306, 정적 값 4,584 → 5,305, 람다 3,202 → 3,693(같은 캐시, 클라우드).
- 남은 것: 데이터 컴포넌트 종류(약 220 — 코덱으로 서버 컴포넌트를 읽는 다리 필요), `bootstrap(Registry)` 안 값 하나라도 죽으면 그 레지스트리 전체
  (밀도 함수·표면 규칙·명령 인자 등 12개 필드), Stat 계층 차이로 통계 종류, 끼워 넣는 손잡이(createIntrusiveHolder)로 게임 이벤트.
