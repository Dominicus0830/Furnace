#!/usr/bin/env bash
# 클라우드 스레드 준비 스크립트(작업 방식 평가 2026-12-19 수리 6): shim 작업에 필요한 로컬 캐시를 한 번에 만든다.
#   1) 그 판의 마지막 Paper 공개 빌드(1.21.1 은 133)를 받고 paperclip 패치를 풀어 Mojang 이름 서버 jar(ps.jar)를 만든다.
#   2) 서명표 3종(바닐라·paper-api·Paper 서버)과 채움표 2종을 ~/.cache/furnace-vanilla-extract/<판>/ 에 만든다.
#   3) ps.jar 를 같은 캐시의 work/paper-server-mojmap.jar 로 복사한다(inferLinks·몸통 복사가 읽는다).
# 이미 만들어져 있으면 건너뛴다(처음 약 4분, 그 뒤 몇 초). 캐시는 커밋하지 않는다(Mojang 대응표 조건).
# 사용: tools/cloud/prepare-shim-env.sh [판=이 가지의 판, gradle/minecraft.properties]      환경 변수: PREP_DIR(작업 폴더, 기본 /tmp/pc — 그 아래 판마다 폴더를 따로 쓴다), GRADLE_INIT(미러 init 스크립트 경로, 선택)
# 26.x 도 된다: 필요한 Java 25 는 tools/cloud/jdk.sh 가 받는다.
# 클라우드 환경 설정 스크립트에서 부르려면: 저장소를 받은 뒤 `bash tools/cloud/prepare-shim-env.sh`(실패해도 세션은 계속 쓸 수 있게 종료 코드만 알린다).
set -euo pipefail
MC="${1:-$(sed -n 's/^mc.version=//p' "$(dirname "$0")/../../gradle/minecraft.properties")}"
cd "$(dirname "$0")/../.."
REPO=$(pwd)
PREP=${PREP_DIR:-/tmp/pc}/$MC   # 판마다 따로 — 같은 폴더를 쓰면 앞 판의 ps.jar 가 다음 판의 표가 된다
CACHE=${FURNACE_VANILLA_CACHE:-$HOME/.cache/furnace-vanilla-extract}/$MC
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:--Dfile.encoding=UTF-8}"
mkdir -p "$PREP" "$CACHE/work"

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

# 1) Paper jar → paperclip 패치 풀기
PS="$PREP/ps.jar"
if [ ! -s "$PS" ]; then
  url=$(curl -fsS "https://fill.papermc.io/v3/projects/paper/versions/$MC/builds/latest" | python3 -I -c 'import json,sys;print(json.load(sys.stdin)["downloads"]["server:default"]["url"])')
  curl -fsSL "$url" -o "$PREP/paperclip.jar"
  rm -rf "$PREP/x"; mkdir -p "$PREP/x"; (cd "$PREP/x" && unzip -q -o ../paperclip.jar 'META-INF/*')
  # download-context 한 줄: <sha256>\t<바닐라 jar URL>\t<경로>
  vurl=$(awk -F'\t' 'NR==1{print $2}' "$PREP/x/META-INF/download-context")
  curl -fsSL "$vurl" -o "$PREP/vanilla.jar"
  patch=$(ls "$PREP"/x/META-INF/versions/*/server-"$MC".jar.patch 2>/dev/null | head -1)
  [ -n "$patch" ] || { echo "[준비] paperclip 에 server-$MC.jar.patch 가 없다"; exit 1; }
  # 바닐라 jar 는 번들러다 — 안쪽 서버 jar 가 패치의 원본이다
  rm -rf "$PREP/v"; mkdir -p "$PREP/v"; (cd "$PREP/v" && unzip -q -o ../vanilla.jar "META-INF/versions/*/server-$MC.jar")
  inner=$(ls "$PREP"/v/META-INF/versions/*/server-"$MC".jar | head -1)
  python3 -I tools/cloud/bspatch.py "$inner" "$patch" "$PS"
  echo "[준비] ps.jar sha256 $(sha256sum "$PS" | cut -c1-8)…(1.21.1 빌드 133 은 020b6831)"
fi

is_mc "$PS" || { echo "[준비] $PS 가 $MC 의 jar 가 아니다 — 지우고 다시 돌린다"; exit 1; }

# 2) 서명표·채움표 — Paper 표는 paperweight 가 아니라 위에서 만든 jar 로 직접(오라클 없이)
G=(./gradlew -q -PskipOracle=true)
[ -n "${GRADLE_INIT:-}" ] && G+=(-I "$GRADLE_INIT")
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table
# 채움표는 서버 클래스를 실제로 부르므로 그 판의 Java 가 필요하다(26.x 는 25)
NEED=$(python3 -I -c 'import json,sys; print(json.load(open(sys.argv[1]))["javaVersion"]["majorVersion"])' "$CACHE/version.json")
if [ "$NEED" -gt 21 ]; then
  G+=("-PjavaHome=$(tools/cloud/jdk.sh "$NEED")")
fi
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigPaperApi=true
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigJar="$PS" -PsigName=paper-server -PsigPrefix=net/minecraft/,com/mojang/,org/bukkit/,io/papermc/,com/destroystokyo/,ca/spottedleaf/,alternate/current/
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table -PsigJar="$PS" -PsigName=paper -PsigPrefix=net/minecraft/,com/mojang/
"${G[@]}" :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table
# 3) 몸통 복사·연결 추론이 읽는 Mojang 이름 Paper 서버 jar
cp "$PS" "$CACHE/work/paper-server-mojmap.jar"
echo "[준비] 끝 — 이제 shimLock·fullShellsJar·fullShellsTest 를 바로 돌릴 수 있다. 캐시: $CACHE"
