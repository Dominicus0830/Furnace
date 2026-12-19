# 러너 대조 관문 (도미니코 서버의 furnace-runner 컨테이너)

CI 보다 빠르게, 서명표가 이미 있는 러너에서 PR 을 대조한다. 독립 검토 대신 이 관문을 통과하면 병합한다(도미니코 결정, 2026-12-05).

## 스레드가 쓰는 법
PR 에 라벨을 붙인다(브랜치는 이 저장소 안의 것만 — 포크 PR 은 돌지 않는다). 새 커밋을 올리면 같은 라벨로 다시 돈다.

| 라벨 | 하는 일 |
|---|---|
| `runner-verify` | (모든 모드 끝에 메서드 SHIM 진행률 한 줄 — `proof/ShimMethodCount.java`) 컴파일 → 전체 껍데기 생성(`-PrequireFullShells`) → `shimLockCheck`·`signatureGate`·`fullShellsTest`·fatJar → 바뀐 모듈 시험 → (호환 계층이 바뀌면) 표본 100개 `nmsShimAudit`(Mojang 이름만·Spigot 포함) |
| `runner-generate` | 위 + `shimLock` 다시 쓰기 + `inferLinks`(G1~G4)·짝 카드. 생성으로 바뀐 파일은 PR 브랜치에 `furnace-runner` 이름으로 커밋·푸시. 먼저 Craft 진짜 몸통 표(`craft-live-api-methods`)를 다시 쓰고(늘기만 허용, 줄면 실패) 서명 기준선의 낡은 줄을 지운다 — 늘고 줄어든 목록은 댓글에 |
| `runner-autoproof` | 이식 줄(`.ports`)만 바꾼 PR 전용. 위 대조 + `port-check.sh` + **같은꼴 증명**(새 줄마다 Paper 1.21.1 몸통과 서버 몸통의 명령 흐름을 대응표로 견줌). 모든 단계 통과·모든 줄 증명이면 **자동 병합**, 아니면 증명 못 한 줄과 이유를 댓글로 남기고 보류. `.ports` 밖 파일(손 코드·금 파일)이 섞이면 자동 병합 제외 |
| `runner-links` | 위 대조 + `inferLinks` 숫자 요약 + 짝 카드(표본 감사 .tsv 를 `-PcardCalls` 로) |

결과는 PR 댓글(단계별 통과/실패·시간·실패 로그 요약·지원율)과 커밋 상태 `runner-verify` 로 남는다. 손으로 걸 때는 Actions 탭의 `runner-verify` → Run workflow(PR 번호나 브랜치, 모드).

- 러너가 올린 생성 커밋은 GITHUB_TOKEN 으로 올라가 **일반 CI 를 다시 돌리지 않는다**. 병합 전에 CI 가 필요하면 빈 커밋을 하나 더 올린다.
- 이름 든 결과(연결 후보·G4 목록·감사 보고서)는 PR 에 올리지 않고 러너의 `/work/gate/logs/<PR>-<커밋>/` 에만 둔다.

## 러너 설치 (한 번)
1. 러너 스크립트: `mkdir -p /work/gate && cp tools/runner/*.sh /work/gate/ && chmod +x /work/gate/*.sh`, 저장소 사본 `git clone https://github.com/Dominicus0830/Furnace.git /work/gate/repo`,
   Spigot 대응표 `/work/gate/spigot/{server.txt,bukkit-1.21.1-cl.csrg}`, 표본 `python3 -I tools/compat/fetch-sample-plugins.py /work/gate/sample 100 1.21.1`.
2. Actions 러너: `/work/gate/actions-runner` 에 actions/runner 리눅스 판을 푼다. 컨테이너에 libicu 가 없어 `.env` 에 `DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1`.
3. 등록(저장소 관리자): GitHub → Settings → Actions → Runners → New self-hosted runner 에서 토큰을 받아
   `docker exec -it furnace-runner bash /work/gate/register.sh <토큰>`(토큰 글자만). `config.sh` 는 libicu 를 무조건 검사해 멈추므로 register.sh 는 그것을 거치지 않고 `Runner.Listener configure` 를 invariant 모드로 직접 부른다.
   컨테이너를 다시 띄운 뒤에는 `docker exec furnace-runner bash /work/gate/start-runner.sh`.
4. **공개 저장소 보안:** Settings → Actions → General → "Fork pull request workflows from outside collaborators" 를
   **Require approval for all outside collaborators** 로. 포크 PR 이 워크플로를 바꿔 이 러너에서 코드를 돌리는 것을 막는다.
- 러너가 GitHub 에 등록되기 전이나 손으로 줄 세울 때: `tools/runner/poll.sh`(라벨 훑기 + `/work/gate/queue/*.req` 파일 대기열, 토큰은 `/work/gate/.token`).
- 짝 카드는 러너 `/work/gate/cards/<날짜>-<PR>-<커밋>/`(최신은 `cards/latest`)에만 둔다. Mojang 이름이 들어가므로 PR 댓글에는 개수만 싣는다.

## 같은꼴 증명 (안 E, 2026-12-05 도미니코 결정)
- 도구: `tools/runner/proof/PortProof.java`(ASM), 새 줄 고르기 `proof/new-lines.py`. 러너에는 `/work/gate/proof/` 로 복사한다.
- 기준 몸통은 Paper 1.21.1(Mojang 이름, `/sigcache/1.21.1/work/paper-server-mojmap.jar`) — Furnace 는 Paper 와 관측이 같아야 한다.
- 같다고 보는 것: 명령 수·순서, 상수, 분기 목표, 지역 변수 칸(일대일), 형식 글자만 다른 load/store/return(BlockState↔int 같은 다리 형식 때문).
  부름은 (1) `java/*` 는 똑같이, (2) 다른 이식 줄이 있는 멤버는 그 줄의 서버 메서드로(그 줄이 같은 PR 의 새 줄이면 그 줄도 증명돼야 함), (3) 다리 형식(Level 류 → BlockLevel, BlockPos → Pos, RandomSource) 위 같은 이름 부름.
  필드는 짝지은 클래스 사이 같은 이름. 그 밖(invokedynamic, 대응 없는 부름 등)은 전부 "증명 못 함".
- 가정: 다리 형식의 같은 이름 메서드는 같은 일을 한다. 자동 병합 커밋은 GITHUB_TOKEN 으로 들어가 기준 브랜치 CI 를 다시 돌리지 않는다.
- 기존 345줄에 돌린 결과(2026-12-05): 115줄 증명(블록 18, 엔티티 핵심 80여, 레벨 11 등).

## 러너 여러 대
- `register-extra.sh <토큰> [개수=2]` 가 2·3번 러너를 같은 컨테이너에 더한다. 러너마다 `.env` 의 `GATE_SLOT` 으로 작업 사본(`repo`, `repo-2`, `repo-3`)과 잠금을 나눈다. Gradle 홈·빌드 캐시는 함께 쓴다.
- 서버 시험은 CI 와 같은 영향 표(V-08)로 고른다(표를 못 받으면 전체).

## 병합 열차 (2026-12-16)
- PR 에 `runner-train` 라벨을 붙인다(그 PR 에는 `runner-verify` 를 붙이지 않는다). 러너가 줄 선 PR 을 번호 순으로 임시 브랜치(`runner-train/<시각>`)에 합치고,
  Craft 진짜 몸통 표·서명 기준선·shim 잠금을 한 번만 다시 만든 뒤 관문(verify)을 한 번 돈다. 통과하면 기준 브랜치에 올리고(PR 은 GitHub 가 병합됨으로 표시), PR 마다 댓글·라벨 떼기.
- 실패하면 묶음을 반으로 나눠 다시 돌려, 혼자서도 실패하는 PR 만 빼고 댓글로 결과를 붙인다. 손 파일이 충돌하는 PR 은 그 열차에서 빼고 알린다(생성 파일 충돌은 다시 만들어 푼다).
- 줄이 남아 있으면 바퀴 사이에 쉬지 않고(20초) 바로 다음 바퀴를 돌고, 줄이 비면 5분마다 본다(러너 한 대를 쓴다). 스레드는 생성 파일을 손으로 맞추지 않는다. (12-19 수리: 예전엔 바퀴마다 15분을 무조건 쉬었다.)
- 손 파일 충돌로 뺀 PR 은 **같은 커밋이면 다시 태우지도 댓글을 또 달지도 않는다**(`state/train-skip.txt`). 새 커밋을 올리면 다시 탄다.
- 환경 탓 실패(힙 부족·단계 제한시간·네트워크)로 보이면 PR 을 빼지 않고 같은 묶음을 한 번 더 돈다.
- 공용 덧붙이기 파일(`CraftEventFactory`·`InternalsImpl`·`Internals`·`NmsServerFields`)은 열차 저장소에서만 `merge=union`(`tools/runner/train-attributes` → `.git/info/attributes`). 합친 결과는 컴파일·대조가 검사한다.
- 바퀴마다 `logs/train/laps.tsv` 에 한 줄(시각·열차·PR·결과·메서드 SHIM 숫자)이 남고, 병합 댓글에도 진행률 줄이 붙는다.
- 열차 라벨 PR 은 PR 단독 CI 를 건너뛴다(`ci.yml` changes 작업) — 열차가 합친 결과를 전체 대조하고, 기준 브랜치 push 는 항상 전체 CI 를 돈다.
- 러너가 올린 커밋은 GITHUB_TOKEN 이라 기준 브랜치 CI 를 다시 돌리지 않는다.

## 자동 정리(12-19)
시험이 `/tmp` 에 임시 폴더 9천여 개를 남겨 inode 가 100% 가 되고, 남은 gradle·JVM 으로 메모리·프로세스 한도가 차서 열차가 1분 안에 죽던 일의 재발 방지.
- 시험 JVM 의 `java.io.tmpdir` 는 `build/test-tmp/<작업>` 으로 가고 시험 뒤 지워진다(루트 `build.gradle.kts`).
- `runner-train`·`runner-verify` 는 작업 맨 앞과 끝(`always`)에 `tools/runner/cleanup.sh` 를 돌린다(러너의 `/work/gate/repo` 에서 기준 브랜치 것을 읽어 실행하므로 따로 설치할 것 없음). 한 시간 넘은 `/tmp` 시험 폴더를 지우고, 부모가 1번인 90분 넘은 gradle java 를 죽인다.
- `gate.sh`·`train.sh` 의 gradle 은 `--no-daemon`, 힙 2g.
- **러너 스레드 몫(설계):** 컨테이너 안 cron 으로 `*/30 * * * * /work/gate/cleanup.sh 60 90`(작업이 안 도는 때도 정리), `df -i /tmp` 가 90% 넘으면 나이 0 으로 한 번 더, 시작 스크립트(`start-runner.sh`)에서도 한 번 돌리기. 컨테이너에 `--pids-limit`·`--memory` 가 있으면 한도 도달 전에 경고를 남기게 `docker stats` 점검.
