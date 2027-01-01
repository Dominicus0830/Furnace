#!/usr/bin/env bash
# CraftLegacy 표 다시 뽑기: tools/compat/legacy-tables/run.sh [판]
# 필요한 것: tools/vanilla-data 가 받아 둔 paper-server-mojmap.jar·libs·paper-api (캐시), Paper 서버가 쓰는 라이브러리는 gradle 캐시에서 찾는다.
set -euo pipefail
cd "$(dirname "$0")/../../.."
v=${1:-1.21.1}
cache=$HOME/.cache/furnace-vanilla-extract/$v
cp="$cache/work/paper-server-mojmap.jar:$(ls "$cache"/paper-api-"$v"-*.jar | head -1):$(find "$cache/work/libs" -name '*.jar' | tr '\n' ':')"
cp="$cp$(find "${GRADLE_USER_HOME:-$HOME/.gradle}/caches/modules-2" -name '*.jar' ! -name '*sources*' \
  \( -path '*net.kyori*' -o -path '*net.md-5*' -o -path '*org.yaml*' -o -path '*org.ow2*' -o -path '*org.jetbrains*' -o -path '*commons-lang*' -o -path '*org.xerial*' -o -path '*co.aikar*' -o -path '*org.spongepowered*' -o -path '*io.leangen*' -o -path '*io.papermc*' -o -path '*net.sf*' -o -path '*org.slf4j*' \) | tr '\n' ':')"
out=furnace-compat-paper/src/main/resources/furnace-compat-legacy
tmp=$(mktemp -d)
javac -d "$tmp" tools/compat/legacy-tables/ExtractLegacy.java
(cd "$tmp" && java -cp "$tmp:$cp" ExtractLegacy "$OLDPWD/$out")
rm -rf "$tmp"
wc -l "$out"/*legacy*.tsv
