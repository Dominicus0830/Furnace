---
name: lean-run
description: 빌드·시험·대조·진행률·로그 확인처럼 기계적인 일을 할 때 토큰을 아끼는 절차. 로그를 읽거나 시험을 돌리기 전에 쓴다.
---

# 토큰 아끼는 실행 절차 (Furnace)

1. **시작**: `docs/handoff/START.md` 만 읽는다. 큰 문서는 `grep -n` 또는 `Read` 의 offset/limit 로 필요한 절만.
2. **로그**: gradle·시험 로그는 항상 파일로 받고(`... > /tmp/x.log 2>&1`) `tools/ci/log-summary.sh /tmp/x.log` 로 줄여 읽는다. 통째 출력·`tail -200` 금지.
3. **시험**: 바꾼 영역만 `--tests`. 실패하면 실패한 것만 다시. 마지막 통과 뒤 파일이 안 바뀌었으면 다시 돌리지 않는다. 전체 시험은 CI·러너에 맡긴다.
4. **러너 대조**: PR 에 `runner-verify`(또는 generate/links/autoproof) 라벨. 결과 댓글의 요약(통과/실패, 지원율, 메서드 SHIM 진행률 한 줄)만 읽는다. 상세 로그는 러너 `/work/gate/logs/<PR>-<커밋>/`.
5. **사용자 결정 목록**: `tools/user-todo-index.sh 20`, 로드맵은 `python3 tools/ci/roadmap-index.py`.
6. **코드 위치**: `graphify query/path/explain` 먼저, 파일 훑기는 나중.
7. **독립 호출은 한 번에 병렬로**, 스레드는 짧게 — 긴 스레드는 매 턴 전체 맥락을 다시 읽는다.
