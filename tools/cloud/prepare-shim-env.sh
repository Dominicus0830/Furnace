#!/usr/bin/env bash
# 클라우드 스레드 준비 스크립트(작업 방식 평가 2026-12-19 수리 6): shim 작업에 필요한 로컬 캐시를 한 번에 만든다.
#   1) 바닐라·paper-api 서명표를 ~/.cache/furnace-vanilla-extract/<판>/ 에 만든다.
#   2) 첫 기동과 같은 Paper 빌드로 Mojang 이름 서버 jar 를 만들어 캐시의 work/paper-server-mojmap.jar 에 둔다(paper-server-jar.sh).
#   3) 그 jar 의 Paper 서버 서명표와 채움표 2종을 만든다.
# 이미 만들어져 있으면 건너뛴다(처음 약 4분, 그 뒤 몇 초). 캐시는 커밋하지 않는다(Mojang 대응표 조건).
# 사용: tools/cloud/prepare-shim-env.sh [판=이 가지의 판, gradle/minecraft.properties]      환경 변수: PREP_DIR(paper-server-jar.sh 의 작업 폴더, 기본 /tmp/pc-<판>), GRADLE_INIT(미러 init 스크립트 경로, 선택)
# 26.x 도 된다: 필요한 Java 25 는 tools/cloud/jdk.sh 가 받는다.
# 클라우드 환경 설정 스크립트에서 부르려면: 저장소를 받은 뒤 `bash tools/cloud/prepare-shim-env.sh`(실패해도 세션은 계속 쓸 수 있게 종료 코드만 알린다).
set -euo pipefail
MC="${1:-$(sed -n 's/^mc.version=//p' "$(dirname "$0")/../../gradle/minecraft.properties")}"
cd "$(dirname "$0")/../.."
CACHE=${FURNACE_VANILLA_CACHE:-$HOME/.cache/furnace-vanilla-extract}/$MC
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:--Dfile.encoding=UTF-8}"
mkdir -p "$CACHE/work"

# jar 안의 version.json 이 이 판인지(다른 판의 jar 로 만든 표는 조용히 틀린다)
is_mc() { unzip -p "$1" version.json 2>/dev/null | python3 -I -c 'import json,sys;sys.exit(json.load(sys.stdin)["id"]!=sys.argv[1])' "$MC" 2>/dev/null; }
if [ -s "$CACHE/work/paper-server-mojmap.jar" ] && ! is_mc "$CACHE/work/paper-server-mojmap.jar"; then
  echo "[준비] 캐시의 Paper 서버 jar 가 $MC 것이 아니다 — 그 jar 로 만든 표를 지우고 다시 만든다"
  rm -f "$CACHE/work/paper-server-mojmap.jar" "$CACHE/sig-table-paper-server.tsv.gz" "$CACHE/fill-table-paper.tsv.gz"
fi

# 이미 다 있으면 끝
if [ -s "$CACHE/sig-table.tsv.gz" ] && [ -s "$CACHE/sig-table-paper-server.tsv.gz" ] && [ -s "$CACHE/work/paper-server-mojmap.jar" ]; then
  echo "[준비] 서명표·Paper 서버 jar 가 이미 있다($CACHE) — 건너뜀"; exit 0
fi

G=(./gradlew -q -PskipOracle=true)
[ -n "${GRADLE_INIT:-}" ] && G+=(-I "$GRADLE_INIT")

# 1) 바닐라·paper-api 서명표. 반드시 먼저 — 추출 도구(Preparer)는 처음 준비할 때 work 폴더를 비우고 다시 만들어, 먼저 둔 Paper jar 는 지워진다
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table
# 채움표는 서버 클래스를 실제로 부르므로 그 판의 Java 가 필요하다(26.x 는 25)
NEED=$(python3 -I -c 'import json,sys; print(json.load(open(sys.argv[1]))["javaVersion"]["majorVersion"])' "$CACHE/version.json")
if [ "$NEED" -gt 21 ]; then
  G+=("-PjavaHome=$(tools/cloud/jdk.sh "$NEED")")
fi
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigPaperApi=true

# 2) 첫 기동이 받는 것과 같은 Paper 빌드의 Mojang 이름 서버 jar
PS="$CACHE/work/paper-server-mojmap.jar"
tools/cloud/paper-server-jar.sh "$MC" "$PS"
is_mc "$PS" || { echo "[준비] $PS 가 $MC 의 jar 가 아니다 — 지우고 다시 돌린다"; rm -f "$PS"; exit 1; }

# 3) Paper 서명표·채움표 — paperweight 가 아니라 위에서 만든 jar 로 직접(오라클 없이)
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigJar="$PS" -PsigName=paper-server -PsigPrefix=net/minecraft/,com/mojang/,org/bukkit/,io/papermc/,com/destroystokyo/,ca/spottedleaf/,alternate/current/
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table -PsigJar="$PS" -PsigName=paper -PsigPrefix=net/minecraft/,com/mojang/
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table
echo "[준비] 끝 — 이제 shimLock·fullShellsJar·fullShellsTest 를 바로 돌릴 수 있다. 캐시: $CACHE"
