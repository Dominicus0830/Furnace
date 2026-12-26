#!/usr/bin/env bash
# T-227: 서명표 세 개(바닐라·paper-api·Mojang 이름 Paper 서버)를 개발자 캐시(~/.cache/furnace-vanilla-extract/<판>/)에 만든다.
# 표는 커밋·배포하지 않는다(Mojang 대응표 조건). Paper 서버 jar 는 첫 기동과 같은 공개 빌드로 만들고(paper-server-jar.sh),
# PaperMC 에 닿지 않으면 그 칸만 "Paper 표 없음"으로 건너뛴다. 사용법: tools/compat/sig-tables.sh [판=이 가지의 판, gradle/minecraft.properties]
set -euo pipefail
MC="${1:-$(sed -n 's/^mc.version=//p' "$(dirname "$0")/../../gradle/minecraft.properties")}"
cd "$(dirname "$0")/../.."
G=(./gradlew -q)
"${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table
"${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigPaperApi=true
# T-263: 연결 추론·몸통 복사가 바닐라와 Paper 몸통을 견주도록 캐시에 한 벌(커밋·배포 안 함). 표도 이 한 벌로 만든다
PS="${FURNACE_VANILLA_CACHE:-$HOME/.cache/furnace-vanilla-extract}/$MC/work/paper-server-mojmap.jar"
if tools/cloud/paper-server-jar.sh "$MC" "$PS"; then
  "${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=plain-craft -PsigJar="$PS"   # 1.20.4 까지의 v1_20_R1 폴더를 접미사 없는 이름으로(prepare-shim-env.sh 와 같은 표가 되게)
  "${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=sig-table -PsigJar="$PS" -PsigName=paper-server -PsigPrefix=net/minecraft/,com/mojang/,org/bukkit/,io/papermc/,com/destroystokyo/,ca/spottedleaf/,alternate/current/
  # T-262: Paper 서버 jar 의 채움 표 — 껍데기는 바닐라·Paper 두 표에서 줄이 같은 것만 채운다(Paper 가 바꾼 클래스를 바닐라 값으로 채우지 않게)
  "${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table -PsigJar="$PS" -PsigName=paper -PsigPrefix=net/minecraft/,com/mojang/
else
  rm -f "$PS" "$(dirname "$PS")"/../{sig-table-paper-server,fill-table-paper}.tsv.gz   # 옛 표로 관문이 통과하지 않게
  echo "[서명표] Paper 서버 jar 를 못 구함(Paper 저장소에 안 닿음) — Paper 표 없음, 바닐라·paper-api 표만 만들었다"
fi
# T-262: 채움 표 — 바닐라 jar 의 값만으로 정해지는 껍데기 멤버(단순 생성자·읽기·정적 리터럴·열거형 상수 인자·레코드 기본 메서드). 캐시에만 둔다.
"${G[@]}" -PskipOracle=true :vanilla-extract:run -Pmc="$MC" -Pmode=fill-table
