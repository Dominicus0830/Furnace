#!/usr/bin/env bash
# 이식 줄(.ports·links) 1분 확인(A3). 생성 + 그 줄에 걸리는 시험만 한 번의 gradle 로 돌린다.
#   1) furnace-api: PortSpec 검사(생성기 거절)·PortBridges
#   2) furnace-server: 서버 PortImpl 생성·소유 검사 시험(org.domi.furnace.server.port.*)
#   3) furnace-compat-paper: 생성된 호환 스텁·연결 줄·PortBridge* 시험
# 줄 하나 넣을 때마다 이것을 돌리고, 전체 CI 는 묶음 PR 끝에 한 번만 기다린다(CLAUDE.md).
# 정답기(바닐라 대조)까지 보려면 서명표가 있는 곳(러너)에서 VDIFF="클래스,…" 를 준다.
# 사용: tools/ci/port-check.sh [추가 gradle 인자…]
set -euo pipefail
cd "$(dirname "$0")/../.."
args=(-PskipOracle=true --console=plain
  :furnace-api:test --tests 'org.domi.furnace.portgen.*' --tests 'org.domi.furnace.api.internal.port.*'
  :furnace-server:test --tests 'org.domi.furnace.server.port.*'
  :furnace-compat-paper:test --tests 'org.domi.furnace.compat.nms.port.*' --tests 'org.domi.furnace.compat.shimgen.LinkG4PortsTest')
if [ -n "${VDIFF:-}" ]; then
  args+=(:furnace-compat-paper:vanillaDiffTest "-PvdiffClasses=$VDIFF")
fi
start=$(date +%s)
./gradlew "${args[@]}" "$@"
echo "port-check 통과: $(( $(date +%s) - start ))초"
