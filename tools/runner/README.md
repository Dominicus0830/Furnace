# 러너 대조 관문 (도미니코 서버의 furnace-runner 컨테이너)

CI 보다 빠르게, 서명표가 이미 있는 러너에서 PR 을 대조한다. 독립 검토 대신 이 관문을 통과하면 병합한다(도미니코 결정, 2026-12-05).

## 스레드가 쓰는 법
PR 에 라벨을 붙인다(브랜치는 이 저장소 안의 것만 — 포크 PR 은 돌지 않는다). 새 커밋을 올리면 같은 라벨로 다시 돈다.

| 라벨 | 하는 일 |
|---|---|
| `runner-verify` | 컴파일 → 전체 껍데기 생성(`-PrequireFullShells`) → `shimLockCheck`·`signatureGate`·`fullShellsTest`·fatJar → 바뀐 모듈 시험 → (호환 계층이 바뀌면) 표본 100개 `nmsShimAudit`(Mojang 이름만·Spigot 포함) |
| `runner-generate` | 위 + `shimLock` 다시 쓰기 + `inferLinks`(G1~G4)·짝 카드. 생성으로 바뀐 파일은 PR 브랜치에 `furnace-runner` 이름으로 커밋·푸시 |
| `runner-links` | 위 대조 + `inferLinks` 숫자 요약 + 짝 카드(표본 감사 .tsv 를 `-PcardCalls` 로) |

결과는 PR 댓글(단계별 통과/실패·시간·실패 로그 요약·지원율)과 커밋 상태 `runner-verify` 로 남는다. 손으로 걸 때는 Actions 탭의 `runner-verify` → Run workflow(PR 번호나 브랜치, 모드).

- 러너가 올린 생성 커밋은 GITHUB_TOKEN 으로 올라가 **일반 CI 를 다시 돌리지 않는다**. 병합 전에 CI 가 필요하면 빈 커밋을 하나 더 올린다.
- 이름 든 결과(연결 후보·G4 목록·감사 보고서)는 PR 에 올리지 않고 러너의 `/work/gate/logs/<PR>-<커밋>/` 에만 둔다.

## 러너 설치 (한 번)
1. 러너 스크립트: `mkdir -p /work/gate && cp tools/runner/gate.sh /work/gate/ && chmod +x /work/gate/gate.sh`, 저장소 사본 `git clone https://github.com/Dominicus0830/Furnace.git /work/gate/repo`,
   Spigot 대응표 `/work/gate/spigot/{server.txt,bukkit-1.21.1-cl.csrg}`, 표본 `python3 -I tools/compat/fetch-sample-plugins.py /work/gate/sample 100 1.21.1`.
2. Actions 러너: `/work/gate/actions-runner` 에 actions/runner 리눅스 판을 푼다. 컨테이너에 libicu 가 없어 `.env` 에 `DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1`.
3. 등록(저장소 관리자): GitHub → Settings → Actions → Runners → New self-hosted runner 에서 토큰을 받아
   `docker exec -it furnace-runner bash /work/Furnace/tools/runner/register.sh <토큰>`.
4. **공개 저장소 보안:** Settings → Actions → General → "Fork pull request workflows from outside collaborators" 를
   **Require approval for all outside collaborators** 로. 포크 PR 이 워크플로를 바꿔 이 러너에서 코드를 돌리는 것을 막는다.
- 러너가 GitHub 에 등록되기 전이나 손으로 줄 세울 때: `tools/runner/poll.sh`(라벨 훑기 + `/work/gate/queue/*.req` 파일 대기열, 토큰은 `/work/gate/.token`).
- 짝 카드는 러너 `/work/gate/cards/<날짜>-<PR>-<커밋>/`(최신은 `cards/latest`)에만 둔다. Mojang 이름이 들어가므로 PR 댓글에는 개수만 싣는다.
