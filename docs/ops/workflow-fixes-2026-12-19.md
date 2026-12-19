# 작업 방식 수리 8개 (2026-12-19, 도미니코 승인 "수리 8개는 ㄱ")

근거: Fable 의 "shim 작업 방식 제3자 평가(2026-12-19)" 제안 1~8. 느려진 주원인은 방식보다 남은 일의 성격이지만, 63시간 중 21시간 병합 0·열차 한 바퀴 뒤 무조건 15분 쉬기·손 파일 충돌 87번 같은 새는 곳이 실측됐다.

| # | 수리 | 어디 | 상태 |
|---|---|---|---|
| 1 | 열차 줄이 남아 있으면 쉬지 않기(15분 → 20초) | `tools/runner/train.sh` loop | 저장소 반영. **러너 사본 교체 필요** |
| 2 | 덧붙이기 파일 자동 합치기: `*.spec` 은 `.gitattributes` union, Java 공용 4파일은 열차 저장소 전용 union | `.gitattributes`, `tools/runner/train-attributes`, `train.sh` | 저장소 반영. 러너에 `train-attributes` 복사 필요 |
| 3 | 환경 탓 실패는 PR 을 빼지 않고 한 번 재시도, 충돌 댓글은 같은 커밋당 한 번 | `train.sh`(`INFRA` 패턴·`train-skip.txt`) | 저장소 반영. 러너 사본 교체 필요 |
| 4 | 바퀴마다 shim 숫자 기록 | `train.sh`(`laps.tsv`, 병합 댓글에 진행률 줄) | 저장소 반영. 러너 사본 교체 필요 |
| 5 | 열차 라벨 PR 은 단독 CI 건너뜀 | `.github/workflows/ci.yml` changes 작업 | 저장소 반영 |
| 6 | 준비된 클라우드 환경 | `tools/cloud/prepare-shim-env.sh`(+`bspatch.py`) | 스크립트 반영(jar 만들기까지 시험, sha 020b6831 일치). 환경 설정 스크립트에 걸기는 도미니코/코디네이터 몫 |
| 7 | 코디네이터 한 시간 자동 점검 | `tools/coordinator/hourly-check.sh` | 스크립트 반영(실서버 읽기 시험). 정기 실행 등록은 코디네이터 몫 |
| 8 | 갈래 노트 하나 4KB 이하 | 아래 틀 | 규칙 반영 |

## 러너에서 바꿀 것(러너 스레드용 — /work/gate 는 실행 중 덮어쓰기 금지)
1. 별도 사본에서 시험한 뒤 열차가 한 바퀴 끝나는 틈에 교체: `train.sh`, `train-attributes` 를 `/work/gate/` 로 복사(`cp tools/runner/train.sh tools/runner/train-attributes /work/gate/`). 열차 루프는 `bash "$0" once` 로 매 바퀴 스크립트를 새로 읽으므로 바퀴 사이에 바꾸면 안전하다(실행 중인 `loop` 부모는 옛 `sleep 900` 을 들고 있으니 루프를 한 번 다시 걸어야 한다: `gh workflow run runner-train.yml --ref claude/quirky-wright-lra834`).
2. 시험: `TRAIN_DRY=1 TRAIN_PRS="<PR 번호>" /work/gate/train.sh once` 로 합치기까지만(조건부 union 속성 파일이 열차 저장소 `.git/info/attributes` 에 생겼는지 확인).
3. 확인할 것: `logs/train/laps.tsv` 에 줄이 생기는지, `state/train-skip.txt` 가 만들어지는지.
4. `gate.sh` 결과 파일에 실패 원인 글자(OutOfMemoryError·단계 제한시간)가 들어가야 `INFRA` 재시도가 작동한다. 안 들어 있으면 `INFRA` 가 헛돌 뿐 해는 없다 — 러너 스레드가 확인.
5. 선택(수리 3 보강): 단독 실패 가운데 "필드 짝 증명" 4건은 PR 잘못인지 환경 탓인지 아직 모른다. 러너 로그로 구분되면 `INFRA` 에 더한다.

## 열차 union 규칙의 한계(알고 쓸 것)
- union 은 같은 자리에 둘 다 덧붙인 줄을 모두 남길 뿐 뜻을 모른다. 같은 멤버가 두 번 들어가거나 `.spec` 의 클래스 머리 없이 줄만 이어 붙으면 생성기·컴파일이 잡고, 그 열차는 실패해 반으로 나뉜다.
- 근본책은 `CraftEventFactory` 를 영역별 조각 파일로 쪼개 같은 자리에 덧붙일 일을 없애는 것이다(별도 작업).

## 수리 7: 한 시간 점검 등록용 지시문(코디네이터)
정기 작업(매시 정각)으로 걸 때 쓸 글: "`tools/coordinator/hourly-check.sh` 를 돌려 판정 줄을 읽는다. 🔴 이면 즉시 러너 스레드·멈춘 스레드를 깨우고 도미니코에게 쉬운 말로 알린다. 🟡 이면 list_threads 로 병합·멈춤을 확인한다. 🟢 이면 말하지 않는다. 병합이 있었으면 던짐 숫자(`logs/train/laps.tsv` 마지막 줄)를 한 줄로 보고." 스크립트는 읽기 전용이다.

## 수리 8: 갈래 노트 틀(4KB 이하)
갈래(영역) 하나에는 프로젝트 메모 문서를 **하나**만 둔다. 새 부(部)가 생기면 새 문서를 만들지 말고 같은 문서를 덮어 고친다. 넘치면 오래된 줄부터 지우고 PR 번호만 남긴다. 틀:
```
---
name: furnace-<갈래>
description: <갈래> 지금 상태·다음 뿌리·함정(한 줄)
---
- 상태(날짜): 던짐 숫자, 열린 PR
- 다음 뿌리 3개(큰 순)와 막힌 까닭
- 함정 5줄 이하(재현 명령 포함)
- 준비 순서: `tools/cloud/prepare-shim-env.sh` 한 줄(따로 적지 않는다)
```
스레드 시작 때 읽을 것: 그 갈래 문서 하나 + 이 문서. 4KB 확인: `wc -c <문서>`.
