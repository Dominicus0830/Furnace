#!/usr/bin/env bash
# 부르면 예외가 나는 서버 내부 메서드를 다시 센다(껍데기 생성 포함, 캐시가 따뜻하면 약 15초).
#   tools/compat/throwing/run.sh [이름 앞부분]      예: run.sh org/bukkit/craftbukkit/block/
# 결과: build/throwing/throwing.tsv(바닐라 이름이 있음 — 커밋·공유 금지), throwing-public.tsv(바닐라 이름을 가린 것)
# 필요한 것: Paper 서명표(tools/compat/sig-tables.sh). gradle 추가 인자는 GRADLE_ARGS 로.
set -euo pipefail
cd "$(dirname "$0")/../../.."
here=tools/compat/throwing
module=furnace-compat-paper
out=build/throwing
mkdir -p "$out"
# shellcheck disable=SC2086
./gradlew ${GRADLE_ARGS:-} -PskipOracle=true --console=plain -q -PbodyCopiesAllReasons=true ":$module:fullShellsJar" ":$module:jar" > "$out/gradle.log" 2>&1 \
  || { grep -E 'error:|IllegalState|What went' -A3 "$out/gradle.log" | cut -c1-400 | head -30; exit 1; }
asm=$(find "${GRADLE_USER_HOME:-$HOME/.gradle}" -name 'asm-9*.jar' ! -name '*sources*' | sort | tail -1)
java -Dstdout.encoding=UTF-8 -cp "$asm" "$here/ThrowingMethods.java" "$module/build/full-shells/furnace-compat-shells.jar" "$module"/build/libs/furnace-compat-paper*.jar > "$out/list.tsv"
python3 -X utf8 "$here/report.py" "$out/list.tsv" "$module/build/full-shells/body-copies-removed.tsv" "$out" --only "${1:-}"
