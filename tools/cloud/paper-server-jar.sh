#!/usr/bin/env bash
# Mojang 이름 Paper 서버 jar(라이브러리 클래스까지 합친 것)를 만든다. 첫 기동(RuntimeShells)이 받는 것과 같은 빌드를 쓴다
# — 개발 번들은 마지막 공개 빌드 뒤의 커밋일 수 있어(1.21.4 가 그렇다) 그것으로 만든 표는 배포한 서버가 만드는 껍데기와 어긋난다.
# 받을 빌드는 tools/ci/version-values.tsv 의 paperclipSha256 이 정한다(받은 파일의 해시도 확인). 만든 jar 는 커밋·배포하지 않는다.
# 사용: tools/cloud/paper-server-jar.sh <판> <만들 jar>      환경 변수: PREP_DIR(작업 폴더, 기본 /tmp/pc-<판>)
set -euo pipefail
MC=$1; OUT=$2
cd "$(dirname "$0")/../.."
PREP=${PREP_DIR:-/tmp/pc-$MC}   # 판마다 따로 — 같은 폴더를 쓰면 앞 판의 jar 가 다음 판의 표가 된다
SHA=$(awk -F'\t' -v v="$MC" '$1==v{print $NF}' tools/ci/version-values.tsv)
[ -n "$SHA" ] || { echo "[Paper jar] version-values.tsv 에 $MC 줄이 없다"; exit 1; }
sha() { sha256sum "$1" | cut -d' ' -f1; }
mkdir -p "$PREP" "$(dirname "$OUT")"
if ! [ -s "$PREP/paperclip.jar" ] || [ "$(sha "$PREP/paperclip.jar")" != "$SHA" ]; then
  url=$(curl -fsS --retry 3 "https://fill.papermc.io/v3/projects/paper/versions/$MC/builds" | python3 -I -c '
import json, sys
for b in json.load(sys.stdin):
    # 1.20.4 까지는 Mojang 이름 jar 가 server:mojang 에 따로 있다(server:default 는 Spigot 이름)
    d = next((d for d in b["downloads"].values() if d["checksums"]["sha256"] == sys.argv[1]), None)
    if d:
        print(d["url"]); break
else: sys.exit("[Paper jar] 이 해시의 공개 빌드가 없다: " + sys.argv[1])' "$SHA")
  curl -fsSL --retry 3 "$url" -o "$PREP/paperclip.jar"
  [ "$(sha "$PREP/paperclip.jar")" = "$SHA" ] || { echo "[Paper jar] 받은 파일의 해시가 다르다"; exit 1; }
fi
rm -rf "$PREP/x" "$PREP/v"; mkdir -p "$PREP/x" "$PREP/v"
(cd "$PREP/x" && unzip -q -o ../paperclip.jar 'META-INF/*')
# download-context 한 줄: <sha256>\t<바닐라 jar URL>\t<경로>
read -r vsha vurl _ < "$PREP/x/META-INF/download-context" || [ -n "$vurl" ]   # 끝에 줄바꿈이 없다
if ! [ -s "$PREP/vanilla.jar" ] || [ "$(sha "$PREP/vanilla.jar")" != "$vsha" ]; then
  curl -fsSL --retry 3 "$vurl" -o "$PREP/vanilla.jar"
  [ "$(sha "$PREP/vanilla.jar")" = "$vsha" ] || { echo "[Paper jar] 받은 바닐라 jar 의 해시가 다르다"; exit 1; }
fi
patch=$(ls "$PREP"/x/META-INF/versions/*/server-"$MC".jar.patch 2>/dev/null | head -1)
[ -n "$patch" ] || { echo "[Paper jar] paperclip 에 server-$MC.jar.patch 가 없다"; exit 1; }
# 바닐라 jar 는 번들러다 — 안쪽 서버 jar 가 패치의 원본이다
(cd "$PREP/v" && unzip -q -o ../vanilla.jar "META-INF/versions/*/server-$MC.jar")
python3 -I tools/cloud/bspatch.py "$(ls "$PREP"/v/META-INF/versions/*/server-"$MC".jar | head -1)" "$patch" "$PREP/ps.jar"
python3 -I tools/cloud/merge-server-libs.py "$PREP/ps.jar" "$PREP/x/META-INF/libraries"
cp "$PREP/ps.jar" "$OUT"
echo "[Paper jar] $MC → $OUT"
