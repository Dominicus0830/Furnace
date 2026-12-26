#!/usr/bin/env bash
# NmsFaweSurfaceTest 의 정답표(material-oracle·block-state-properties)를 Paper 서버 jar 에서 다시 잰다.
# repo.papermc.io 에 닿아야 한다(paperweight). 판은 gradle/minecraft.properties 를 따른다.
set -euo pipefail
root=$(cd "$(dirname "$0")/../../.." && pwd)
mc=$(sed -n 's/^mc.resourceTag=//p' "$root/gradle/minecraft.properties")
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
cat > "$work/cp.gradle" <<'G'
allprojects { p -> if (p.name == 'worldgen-oracle') p.tasks.register('printOracleClasspath') {
    doLast { println 'CP=' + p.configurations.compileClasspath.asPath } } }
G
cp_line=$(cd "$root" && ./gradlew -q ${GRADLE_ARGS:-} -I "$work/cp.gradle" :worldgen-oracle:printOracleClasspath | sed -n 's/^CP=//p')
javac -d "$work/classes" -cp "$cp_line" "$root/tools/compat/paper-oracle/PaperBlockOracle.java"
out="$root/furnace-compat-paper/src/test/resources/n2b/$mc"
(cd "$work" && java -cp "classes:$cp_line" PaperBlockOracle "$work/material.tsv" "$out/block-state-properties.tsv")
gzip -n -9 -c "$work/material.tsv" > "$out/material-oracle.tsv.gz"
