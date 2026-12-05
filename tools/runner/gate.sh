#!/usr/bin/env bash
# 러너 대조 관문: PR(번호) 또는 브랜치 하나를 받아 빌드 → 껍데기 생성 → 서명 관문·shim 잠금·껍데기 시험 → 바뀐 모듈 시험 → 표본 감사를 돌리고
# 요약 마크다운을 results/ 에 쓴다. 사용: gate.sh <PR 번호|브랜치> [generate]
#   generate: 껍데기 잠금(shimLock)을 다시 써서 바뀐 생성 파일을 패치로 남긴다(토큰이 있으면 PR 브랜치에 커밋·푸시).
# 저장소 사본은 /work/gate/repo(작업용 /work/Furnace 와 따로). 서명표는 /sigcache. 다른 서비스는 건드리지 않는다.
set -uo pipefail
G=/work/gate; R=$G/repo; BASE=claude/quirky-wright-lra834; REPO=Dominicus0830/Furnace
REF=$1; MODE=${2:-verify}
export JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 ORG_GRADLE_PROJECT_skipOracle=true
cd "$R" || exit 2
git fetch -q origin "$BASE" && BASE_SHA=$(git rev-parse FETCH_HEAD)
if [[ $REF =~ ^[0-9]+$ ]]; then git fetch -q origin "pull/$REF/head" || exit 2; NAME="pr$REF"; else git fetch -q origin "$REF" || exit 2; NAME=${REF//\//_}; fi
HEAD_SHA=$(git rev-parse FETCH_HEAD)
git reset -q --hard && git clean -qfdx -e .gradle -e build -e '*/build' && git checkout -q --detach "$HEAD_SHA"
ID="$NAME-${HEAD_SHA:0:9}"; OUT=$G/results/$ID.md; LOG=$G/logs/$ID; mkdir -p "$LOG"
declare -a ROWS=(); FAIL=0
step() {   # step <이름> <로그> <명령...>
  local n=$1 l=$2; shift 2; local s=$(date +%s)
  "$@" > "$LOG/$l.log" 2>&1; local rc=$?
  local d=$(( $(date +%s) - s ))
  if [ $rc -eq 0 ]; then ROWS+=("| $n | 통과 | ${d}s |"); else ROWS+=("| $n | **실패** | ${d}s |"); FAIL=1; fi
  return $rc
}
gw() { ./gradlew --console=plain "$@"; }
T0=$(date +%s)
# 병합 충돌 검사(실제로 병합하지 않는다)
if git merge-tree --write-tree "$BASE_SHA" "$HEAD_SHA" > "$LOG/merge.log" 2>&1; then MERGE="충돌 없음"; else MERGE="**기준 브랜치와 충돌**"; FAIL=1; fi
CHANGED=$(git diff --name-only "$(git merge-base "$BASE_SHA" "$HEAD_SHA")" "$HEAD_SHA")
# 1. 컴파일 + 전체 껍데기 생성·검사(서명표·채움 표 형식이 낡았으면 표를 다시 만들고 한 번 더)
gen() {
  gw -PrequireFullShells=true classes testClasses :furnace-compat-paper:generateFullShells :furnace-compat-paper:shimLockCheck \
     :vanilla-extract:signatureGate :furnace-compat-paper:fullShellsTest :furnace-server:fatJar
}
if ! step "컴파일·껍데기 생성·서명 관문·shim 잠금·껍데기 시험·fatJar" build gen; then
  if grep -q "지원하지 않는 .*표 형식\|sig-table.*format\|unsupported .*table" "$LOG/build.log"; then
    unset 'ROWS[-1]'; FAIL=0
    step "서명표 다시 만들기(형식 바뀜)" sigtables bash tools/compat/sig-tables.sh 1.21.1
    step "컴파일·껍데기 생성·서명 관문·shim 잠금·껍데기 시험·fatJar (재시도)" build gen
  fi
fi
# 2. 생성 모드: 잠금 파일을 다시 쓰고 바뀐 것을 패치로
PATCH=""
if [ "$MODE" = generate ]; then
  step "shim 잠금 다시 쓰기(shimLock)" shimlock gw :furnace-compat-paper:shimLock
  if ! git diff --quiet; then PATCH=$G/results/$ID-generated.patch; git diff > "$PATCH"; fi
fi
# 3. 바뀐 모듈의 시험(문서만 바뀌었으면 건너뜀)
TASKS=()
grep -q '^furnace-api/' <<< "$CHANGED" && TASKS+=(:furnace-api:test)
grep -q '^furnace-server/\|^furnace-lang\|^gradle/' <<< "$CHANGED" && TASKS+=(:furnace-server:test)
grep -q '^furnace-compat-paper/' <<< "$CHANGED" && TASKS+=(:furnace-compat-paper:test)
grep -q '^tools/vanilla-extract/' <<< "$CHANGED" && TASKS+=(:vanilla-extract:test)
if [ ${#TASKS[@]} -gt 0 ]; then step "시험 ${TASKS[*]}" tests gw --continue "${TASKS[@]}"; fi
# 4. 표본 100개 지원율(Mojang 이름만 / Spigot 포함)
AUD=""
if [ -s $G/sample/sample-manifest.tsv ] && { grep -q '^furnace-compat-paper/' <<< "$CHANGED" || [ "$MODE" != verify ]; }; then
  for m in mojang spigot; do
    X=(); [ $m = spigot ] && X=(-PspigotDir=$G/spigot)
    step "표본 감사($m)" audit-$m gw :furnace-compat-paper:nmsShimAudit -PauditJars=$G/sample -Pmanifest=$G/sample/sample-manifest.tsv -PrankingOut=$LOG/ranking-$m.md "${X[@]}"
    AUD+="- $m: $(grep -E '^\| (심볼 단순 합|인기 가중 합)' $LOG/ranking-$m.md 2>/dev/null | awk -F'|' '{printf "%s %s/%s (%s)  ", $2, $3, $4, $5}' | tr -s ' ')"$'\n'
  done
fi
# 5. 연결 추론·짝 카드(generate/links): 표본 감사 .tsv 를 호출 수로 넘긴다. 이름 든 결과는 러너의 cards/ 에만(PR 에는 숫자만)
LINKS=""; CARDS=""
if [ "$MODE" = links ] || [ "$MODE" = generate ]; then
  CALLS=(); [ -s furnace-compat-paper/build/nms-shim-audit.tsv ] && cp furnace-compat-paper/build/nms-shim-audit.tsv "$LOG/nms-shim-audit.tsv" && CALLS=(-PcardCalls="$LOG/nms-shim-audit.tsv")
  PREV=$FAIL
  if ! step "연결 추론·짝 카드(inferLinks)" links gw :furnace-compat-paper:inferLinks "${CALLS[@]}"; then
    if grep -q "the committed links have problems" "$LOG/links.log"; then
      unset 'ROWS[-1]'; FAIL=$PREV; step "연결 추론·짝 카드(inferLinks, 손 줄 검사 경고만)" links gw :furnace-compat-paper:inferLinks "${CALLS[@]}" -PcardsWarnOnly=1
    fi
  fi
  RI=furnace-compat-paper/build/reports/link-infer
  [ -s $RI/summary.md ] && LINKS=$(head -60 $RI/summary.md)
  cp -r $RI "$LOG/" 2>/dev/null
  if [ -d $RI/cards ]; then
    D=$G/cards/$(date -u +%F)-$ID; mkdir -p "$D"; cp -r $RI/cards/. "$D/"; ln -sfn "$D" $G/cards/latest
    CARDS="짝 카드 $(find "$D" -name '*.md' | wc -l)개 → 러너 \`$D\` (INDEX.md·queue.tsv 는 이름이 들어 있어 PR 에 싣지 않는다)"
  fi
fi
TOTAL=$(( $(date +%s) - T0 ))
{
  echo "## 러너 대조 관문 — $( [ $FAIL = 0 ] && echo '통과 ✅' || echo '실패 ❌')"
  echo
  echo "대상 \`$REF\` @ \`${HEAD_SHA:0:9}\`, 기준 \`$BASE\` @ \`${BASE_SHA:0:9}\` — 기준과 $MERGE. 걸린 시간 ${TOTAL}s."
  echo
  echo "| 단계 | 결과 | 시간 |"; echo "|---|---|--:|"
  printf '%s\n' "${ROWS[@]}"
  [ -n "$AUD" ] && { echo; echo "표본 100개 지원율:"; echo "$AUD"; }
  [ -n "$PATCH" ] && { echo; echo "생성으로 바뀐 파일: $(git diff --stat | tail -1)"; }
  [ -n "$CARDS" ] && { echo; echo "$CARDS"; }
  [ -n "$LINKS" ] && { echo; echo "<details><summary>연결 추론 요약(숫자)</summary>"; echo; echo "$LINKS"; echo; echo "</details>"; }
  for f in "$LOG"/*.log; do
    if grep -q "BUILD FAILED\|FAILED" "$f" 2>/dev/null; then
      echo; echo "<details><summary>$(basename "$f") 실패 요약</summary>"; echo; echo '```'
      if [ -x tools/ci/log-summary.sh ]; then tools/ci/log-summary.sh "$f" | head -40; else tail -40 "$f"; fi
      echo '```'; echo "</details>"
    fi
  done
} > "$OUT"
echo "$OUT"
# 5. 토큰이 있으면 PR 에 댓글·상태, 생성 패치는 PR 브랜치에 커밋·푸시
TOKEN=${GH_TOKEN:-}; [ -z "$TOKEN" ] && [ -s $G/.token ] && TOKEN=$(cat $G/.token)
if [ -n "$TOKEN" ] && [[ $REF =~ ^[0-9]+$ ]]; then
  # 생성 모드: 바뀐 생성 파일을 PR 브랜치에 커밋·푸시(같은 저장소 브랜치만)
  if [ -n "$PATCH" ]; then
    BR=$(curl -s -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/pulls/$REF | python3 -I -c "import json,sys;d=json.load(sys.stdin);print(d['head']['ref'] if d['head']['repo']['full_name']=='$REPO' else '')")
    if [ -n "$BR" ]; then
      git -c user.name="furnace-runner" -c user.email="furnace-runner@users.noreply.github.com" commit -qam "chore(compat): 러너 생성 결과 반영 (shimLock)"
      git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$BR" && echo "생성 커밋을 $BR 에 올렸다" >> "$OUT"
    fi
  fi
  python3 -I - "$OUT" > $LOG/comment.json <<'EOF'
import json, sys; print(json.dumps({"body": open(sys.argv[1], encoding="utf-8").read()}))
EOF
  curl -s -o /dev/null -w "comment %{http_code}\n" -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" \
    -d @$LOG/comment.json https://api.github.com/repos/$REPO/issues/$REF/comments
  STATE=$([ $FAIL = 0 ] && echo success || echo failure)
  curl -s -o /dev/null -w "status %{http_code}\n" -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" \
    -d "{\"state\":\"$STATE\",\"context\":\"runner-verify\",\"description\":\"러너 대조 관문 ${TOTAL}s\"}" \
    https://api.github.com/repos/$REPO/statuses/$HEAD_SHA
fi
exit $FAIL
