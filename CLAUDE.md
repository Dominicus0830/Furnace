# Furnace 작업 규칙

Furnace 는 처음부터 새로 쓰는 멀티스레드 Minecraft 1.21.1 서버(Java 21 / Gradle)다. 목표는 바닐라/Paper 와 관측 결과가 똑같으면서 더 빠른 서버다.

## 시작할 때
1. `docs/handoff/START.md`(4KB 요약판)만 먼저 읽는다. 큰 문서(옛·새 인수인계서, `context-notes.md` 342KB, `graphify-out/`, `docs/user-todo.md`)는 **통째로 읽지 않는다.** START.md 의 표대로 필요한 절만 줄 범위로 읽거나 `grep -n` 으로 찾는다(통째 읽기는 세션마다 십수만 토큰을 낭비한다).
2. 다음 작업은 지시받은 것을 따른다. 현황은 `git log`·열린 PR·`docs/user-todo/entries/` 최근 파일에서 본다(문서에 박힌 현황은 낡는다). 접속 시험은 오프라인 서버 + mineflayer 봇(`tools/bot-test/README.md`, 결과 `docs/feature-parity/bot-connection-test-*.md`).
3. `LLM-Wiki/` 는 개발 지식 베이스다. `wiki/Furnace/` 에 과거 작업 기록이 있다. 찾는 주제가 있을 때만 grep.

## 규칙 (요약, 상세는 인수인계 문서 3장)
- 사용자에게는 한국어로 말한다. 커밋 메시지와 코드 주석도 한국어, 간결하게.
- 커밋 전에는 바꾼 영역의 시험만 `--tests` 로 돌린다(예: `ORG_GRADLE_PROJECT_skipOracle=true ./gradlew --offline :furnace-compat-paper:test --tests '<클래스>'`). 전체 시험·샘플 컴파일·fatJar·바닐라 관문은 CI 가 돈다(`docs/ci.md`). 백그라운드로 돌리고 로그를 기다린다(로그는 통째로 출력하지 말고 `tools/ci/log-summary.sh <로그>` 로 결과·실패만 본다). gradle 은 동시에 두 개 돌리지 않는다.
- **이식 줄(.ports·links) 1분 확인(2026-12-05):** 줄을 넣거나 고칠 때마다 `tools/ci/port-check.sh` 를 돈다(생성 + 포트 관련 시험만, 캐시 따뜻하면 약 20초). 전체 `:furnace-server:test`·CI 는 묶음 PR(80~150줄) 끝에 한 번만. 서명표가 있는 러너에서는 `VDIFF="클래스,…" tools/ci/port-check.sh` 로 그 줄의 정답기까지. Gradle 빌드 캐시가 켜져 있어(`gradle.properties`) 컴파일·생성은 입력이 같으면 건너뛴다. **시험 결과는 캐시하지 않는다**(시험이 선언 안 된 파일을 읽어 거짓 통과가 될 수 있음, `-PcacheTests` 로만 켬). 구성 캐시는 build.gradle.kts 6곳이 호환 안 돼 끈 상태다.
- 작업 브랜치는 세션에 지정된 브랜치만 쓴다. 커밋·푸시·PR 생성·병합은 도미니코가 미리 허락했다(2026-11-27). 푸시 출력은 숨기지 않고 그대로 보여 준다.
- **PR 묶기(2026-12-05):** 이식·연결 줄·shim 채우기 PR 은 한 번에 코드 80~150줄(또는 1~2시간 분량)을 모아 하나로 낸다. 15~30줄짜리 PR 을 줄줄이 내지 않는다(PR 마다 CI 가 러너 9대로 약 12분 돈다). CI 를 기다리는 동안 같은 브랜치에 다음 묶음을 쓰지 말고 다음 브랜치에서 쓰거나 끝날 때 한 번 확인한다(기다리기만 하는 턴을 만들지 않는다). 예외: 다른 스레드가 기다리는 수정, 기준 브랜치를 깨뜨린 것을 고치는 수정.
- 병렬 워커로 일할 때는 인수인계서 6장을 따른다: 워커는 격리 worktree 에서 일하고 푸시하지 않으며, 독립 검토는 읽기 전용(`git show`/`git diff`)으로 하고, 병합은 하나씩 `git branch --show-current` 로 브랜치를 확인한 뒤 컴파일과 전체 시험을 거친다.
- 포팅은 직접 한다(포팅 서브에이전트 금지). 바닐라 코드는 난수 호출 순서까지 그대로 이식한다.
- Mojang 바닐라 데이터·디컴파일 소스는 커밋하지 않는다. Mojang/papermc 호스트 접근을 우회하지 않는다.
- 커밋 메시지·코드·PR 에 모델 ID 를 넣지 않는다.
- **콘솔 메시지(2026-11-16):** 운영자가 콘솔에서 보는 `log.info/warn/error` 문장은 한글·영어를 코드에 직접 적지 않고 `furnace-lang/{en,ko}.properties` 에 키를 넣어 `Lang.t("키", 인자…)` 로 쓴다(호환 계층은 `CompatLang.t` + `furnace-compat-lang/`; 바닐라·Paper 와 같은 문구·예외 메시지·DEBUG 는 영어로 코드에 둔다). 안 옮긴 파일은 `lang-migration-pending.txt` 에 있고 옮기면 줄을 지운다. 상세·예외 전부: `docs/ops/console-lang.md`.
- **태그·버전(2026-12-23):** 병합 묶음·마일스톤에는 깃 태그를 단다(`base/<MC>/<UTC 날짜>-<N>`, `ms/<MC>/<슬러그>`). 공개 빌드 이름은 `<MC>-ember.<번호>`·`<MC>-smelt.<번호>`·`<MC>-<번호>`(안정)이고, `<MC>` 태그는 다음 마크 버전으로 넘어갈 때 찍는다. 공개 빌드·`<MC>` 태그는 도미니코의 판단 때만. 규칙은 `docs/ops/version-tags.md`, 릴리스 순서는 `docs/ops/release.md`(SHIM 100% 전에는 릴리스하지 않는다). 태그는 옮기거나 지우지 않는다.
- **짝 카드(2026-12-05):** G4 짝 하나마다 바닐라·서버 요약·차이·필요한 틀·플러그인 호출 수·판정을 모은 카드가 있다. 이식 줄을 쓰기 전에 javap 를 열지 말고 해당 클래스 카드(`cards/<영역>/<클래스>.md`, 러너가 공유 폴더에 올림)를 먼저 읽는다. 판정 **바로 씀**→`.ports` 줄, **서버 먼저 고침**→서버 고침, **틀 기다림**→건드리지 않음. 카드는 읽을 곳만 알려 주고 채택은 정답기가 한다. 만들기·읽기: `docs/ops/pair-cards.md`.
- **문서 충돌 방지(2026-11-07):** 사용자 확인·결정 항목은 `docs/user-todo.md` 를 고치지 말고 `docs/user-todo/entries/<날짜>-<묶음 id>.md` 새 파일로, 바닐라 대조·함정 기록은 `docs/feature-parity/context-notes.md` 끝에 붙이지 말고 `docs/feature-parity/context-notes/<날짜>-<묶음 id>.md` 새 파일로 쓴다(`README.md` 참고). 새 절을 같은 파일 같은 자리에 붙이면 PR 마다 병합 충돌이 난다.
- **이식 다리 충돌 방지(2026-12-05):** 새 kind·검사 설명은 `furnace-compat-paper/src/shimspec/ports-<판>/README.md` 에 절을 붙이지 말고 `ports-<판>/kinds/<kind>.md` 새 파일로(README 는 목록 한 줄만), 새 kind 의 생성기 시험은 `PortSpecTest` 에 붙이지 말고 같은 패키지의 `PortSpec<Kind>Test` 새 클래스로(패키지 전용 도우미를 쓰므로 같은 패키지) 쓴다. 생성기 몸통(`PortSpec`·`PortGen`·서버 `PortKinds`·`PortGuards`·호환 `Peers`)은 틀(kind) 스레드 하나가 고치고, 영역 스레드는 필요한 틀을 그 스레드에 요청한다(같은 날 여러 스레드가 이 파일들을 고쳐 PR 4~5개 중 1개가 기준 브랜치를 다시 합쳤다). `.ports`·손 `.links` 는 `.gitattributes` 의 `merge=union` 으로 양쪽 줄을 남겨 합친다 — GitHub 가 충돌이라고 해도 `git merge` 로 기준 브랜치를 합치면 저절로 풀리고, 겹친 줄은 생성기가 "duplicate line" 으로 잡는다.

## graphify (코드 구조 지도)
- **코드 위치·연결 관계는 파일을 뒤지기 전에 먼저 `graphify query "<질문>"`, `graphify path "A" "B"`, `graphify explain "X"`** 로 묻는다(`graph.html`·`GRAPH_REPORT.md` 는 읽지 않는다). 포팅할 코드의 내용은 지도가 아니라 **직접 읽는다.**
- 갱신은 로드맵 단계 하나 같은 매우 큰 작업을 끝냈을 때만(커밋마다·hook 금지). 절차: `docs/ops/graphify.md`.

@AGENTS.md
