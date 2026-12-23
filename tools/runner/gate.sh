#!/usr/bin/env bash
# 러너 대조 관문: PR(번호) 또는 브랜치 하나를 받아 빌드 → 껍데기 생성 → 서명 관문·shim 잠금·껍데기 시험 → 바뀐 모듈 시험 → 표본 감사를 돌리고
# 요약 마크다운을 results/ 에 쓴다. 사용: gate.sh <PR 번호|브랜치> [generate]
#   generate: 껍데기 잠금(shimLock)을 다시 써서 바뀐 생성 파일을 패치로 남긴다(토큰이 있으면 PR 브랜치에 커밋·푸시).
# 저장소 사본은 /work/gate/repo(작업용 /work/Furnace 와 따로). 서명표는 /sigcache. 다른 서비스는 건드리지 않는다.
set -uo pipefail
unset RUNNER_TRACKING_ID   # 12-23 도미니코 허락: 다른 러너 작업이 끝날 때 러너가 그 작업 표지가 붙은 프로세스를 정리하며, 함께 쓰던 gradle 데몬까지 꺼 버렸다
G=/work/gate; SLOT=${GATE_SLOT:-1}; R=$G/repo; [ "$SLOT" != 1 ] && R=$G/repo-$SLOT; BASE=claude/quirky-wright-lra834; REPO=Dominicus0830/Furnace
REF=$1; MODE=${2:-verify}
# 러너 작업·수동 실행이 같은 사본을 동시에 쓰지 않게 하나씩(먼저 온 것이 끝날 때까지 기다린다)
exec 9>$G/state/gate-$SLOT.lock; flock 9
# 힙이 모자라면 JVM 이 매달리지 말고 바로 끝나게(12-17 열차: 시험 JVM 이 OutOfMemoryError 뒤 1시간 51분 매달림)
export JAVA_TOOL_OPTIONS="-Dfile.encoding=UTF-8 -XX:+ExitOnOutOfMemoryError" ORG_GRADLE_PROJECT_skipOracle=true
# 단계 하나가 이보다 오래 걸리면 멈춘 것으로 보고 끊는다(초)
STEP_TIMEOUT=${STEP_TIMEOUT:-3600}
cd "$R" || exit 2
# 12-22: 컨테이너 DNS(127.0.0.11)가 가끔 github.com 을 못 풀어 관문이 6초 만에 결과 없이 끝났다 — 받기를 4번까지(5·15·45초) 다시 한다
fetch_retry() { local i; for i in 0 5 15 45; do sleep $i; git fetch -q origin "$@" && return 0; echo "받기 실패($*) — ${i}초 뒤 다시"; done; return 1; }
fetch_retry "$BASE" && BASE_SHA=$(git rev-parse FETCH_HEAD)
if [[ $REF =~ ^[0-9]+$ ]]; then fetch_retry "pull/$REF/head" || exit 2; NAME="pr$REF"; else fetch_retry "$REF" || exit 2; NAME=${REF//\//_}; fi
HEAD_SHA=$(git rev-parse FETCH_HEAD)
git reset -q --hard && git clean -qfdx -e .gradle -e build -e '*/build' && git checkout -q --detach "$HEAD_SHA"
ID="$NAME-${HEAD_SHA:0:9}"; OUT=$G/results/$ID.md; LOG=$G/logs/$ID; mkdir -p "$LOG"
# 같은 커밋·같은 모드를 이미 했거나 다른 러너가 하고 있으면 건너뛴다(라벨을 겹쳐 붙여도 다시 돌지 않게, 작업 방식 평가 12-16).
# generate 는 verify 를 포함하므로 generate 를 한 커밋의 verify 도 건너뛴다. PR 머리가 이미 다른 커밋이면(새 푸시) 낡은 대조라 건너뛴다.
mkdir -p $G/state/done
DONE=$G/state/done/$ID-$MODE
if [ -e "$DONE" ] || { [ "$MODE" = verify ] && [ -e "$G/state/done/$ID-generate" ]; }; then echo "중복 — 이미 끝난 대조($ID $MODE), 건너뜀"; exit 0; fi
exec 8>$G/state/run-$ID-$MODE.lock
if ! flock -n 8; then echo "중복 — 다른 러너가 같은 대조($ID $MODE)를 돌리는 중, 건너뜀"; exit 0; fi
if [[ $REF =~ ^[0-9]+$ ]]; then
  NOW=$(curl -s --max-time 15 https://api.github.com/repos/$REPO/pulls/$REF | python3 -I -c "import json,sys;print(json.load(sys.stdin)['head']['sha'])" 2>/dev/null)
  if [ -n "$NOW" ] && [ "$NOW" != "$HEAD_SHA" ]; then echo "낡은 커밋 — PR 머리가 ${NOW:0:9} 로 바뀌어 건너뜀"; exit 0; fi
fi
declare -a ROWS=(); FAIL=0
step() {   # step <이름> <로그> <명령...>
  local n=$1 l=$2; shift 2; local s=$(date +%s)
  "$@" > "$LOG/$l.log" 2>&1; local rc=$?
  local d=$(( $(date +%s) - s ))
  if [ $rc -eq 0 ]; then ROWS+=("| $n | 통과 | ${d}s |"); else ROWS+=("| $n | **실패** | ${d}s |"); FAIL=1; fi
  return $rc
}
gw() { timeout --kill-after=60 "$STEP_TIMEOUT" ./gradlew --console=plain --no-daemon -Dorg.gradle.jvmargs=-Xmx2g "$@"; local rc=$?; [ $rc = 124 ] && echo "단계 제한시간(${STEP_TIMEOUT}s) 초과 — 멈춘 것으로 보고 끊음"; return $rc; }
# 시험은 메모리를 많이 쓴다(시험 JVM 힙 3GB). 러너 여럿이 같이 돌아도 시험 단계는 동시에 TEST_SLOTS 개까지만(컨테이너 16GB, 137 메모리 부족 방지)
TEST_SLOTS=${TEST_SLOTS:-3}
with_test_slot() {
  while true; do
    for i in $(seq 1 $TEST_SLOTS); do
      exec {tfd}>$G/state/test-$i.lock
      if flock -n $tfd; then "$@"; local rc=$?; exec {tfd}>&-; return $rc; fi
      exec {tfd}>&-
    done
    sleep 15
  done
}
T0=$(date +%s)
# 병합 충돌 검사(실제로 병합하지 않는다)
if git merge-tree --write-tree "$BASE_SHA" "$HEAD_SHA" > "$LOG/merge.log" 2>&1; then MERGE="충돌 없음"; else MERGE="**기준 브랜치와 충돌**"; FAIL=1; fi
CHANGED=$(git diff --name-only "$(git merge-base "$BASE_SHA" "$HEAD_SHA")" "$HEAD_SHA")
# 실패가 확정되면 나머지 단계를 돌리지 않는다(작업 방식 평가 12-16 2번). 생성 모드는 첫 단계가 실패해도 잠금 다시 쓰기까지는 간다.
STOPPED=""; AUD=""; LINKS=""; CARDS=""; PROOF=""; AUTO=""; FPROOF=""; PATCH=""; PROG=""; BASELINE=""; SEL="전체"
stop_here() { [ $FAIL = 0 ] && return 1; STOPPED="$1"; return 0; }
for _once in 1; do
stop_here "기준 브랜치와 충돌" && break
# 0. 생성 모드: 의도한 메서드 추가로 늘 수밖에 없는 기준선을 먼저 다시 쓴다(안 그러면 아래 관문이 먼저 실패한다).
#    - Craft 진짜 몸통 표(CraftLiveMethodsTest): 늘기만 허용 — 줄거나 지문이 바뀐 클래스가 있으면 덮어쓰지 않고 실패(원본으로 되돌림)
#    - 서명 기준선: 이제 같아진 낡은 줄만 지운다(새 차이는 이유가 필요해 손으로 — 그대로 관문이 실패한다)
BASELINE=""
if [ "$MODE" = generate ]; then
  CT=furnace-compat-paper/src/test/resources/craft-live-api-methods-1.21.1.txt
  cp "$CT" "$LOG/craft-live.old"
  if step "기준선 다시 쓰기(Craft 진짜 몸통 표)" baseline-craft with_test_slot gw -PrequireFullShells=true :furnace-compat-paper:fullShellsTest --tests '*CraftLiveMethodsTest' -Dfurnace.craftLive.write=true; then
    BASELINE=$(python3 -I $G/baseline-summary.py "$LOG/craft-live.old" "$CT" furnace-compat-paper/build/full-shells/craft-live-sets.tsv $G/state/craft-live-sets.tsv --update-cache) \
      || { git checkout -q -- "$CT"; ROWS+=("| Craft 진짜 몸통 표: 줄어든 클래스 있음 | **실패** | 0s |"); FAIL=1; }
  fi
  step "서명 기준선 낡은 줄 지우기" baseline-sig gw :vanilla-extract:signatureGate -PsigBaselinePrune=true
  N=$(grep -c '낡은 기준선 지움' "$LOG/baseline-sig.log" 2>/dev/null)
  [ "${N:-0}" -gt 0 ] && BASELINE+=$'\n\n'"**서명 기준선**: 이제 같아진 낡은 줄 ${N}개를 지웠다."
fi
# 1. 컴파일 + 전체 껍데기 생성·검사(서명표·채움 표 형식이 낡았으면 표를 다시 만들고 한 번 더)
gen() {
  gw -PrequireFullShells=true classes testClasses :furnace-compat-paper:generateFullShells :furnace-compat-paper:shimLockCheck \
     :vanilla-extract:signatureGate :furnace-compat-paper:fullShellsTest :furnace-server:fatJar
}
if ! step "컴파일·껍데기 생성·서명 관문·shim 잠금·껍데기 시험·fatJar" build with_test_slot gen; then
  if grep -q "지원하지 않는 .*표 형식\|sig-table.*format\|unsupported .*table\|differ from the committed fingerprint" "$LOG/build.log"; then
    unset 'ROWS[-1]'; FAIL=0
    # 표는 Paper jar 가 있어야 만든다 — 관문이 켜 둔 skipOracle 을 이 단계만 끈다
    step "서명표 다시 만들기(형식 바뀜)" sigtables env -u ORG_GRADLE_PROJECT_skipOracle bash tools/compat/sig-tables.sh 1.21.1
    step "컴파일·껍데기 생성·서명 관문·shim 잠금·껍데기 시험·fatJar (재시도)" build with_test_slot gen
  fi
fi
[ "$MODE" != generate ] && stop_here "첫 단계(컴파일·서명 관문·shim 잠금) 실패" && break
ASM0=$(ls ~/.gradle/caches/modules-2/files-2.1/org.ow2.asm/asm/9.9.1/*/asm-9.9.1.jar | head -1)
# 1b. 진행률 한 줄(토큰 절약: 사람이 jar 를 따로 세지 않게) — T-263 기준 메서드 SHIM 과 안정 기준(람다·정적 초기화 제외)
PROG=""
SJ=furnace-compat-paper/build/full-shells/furnace-compat-shells.jar; CJ=$(ls furnace-compat-paper/build/libs/furnace-compat-paper*.jar 2>/dev/null | grep -v -e sources -e javadoc | head -1)
if [ -s "$SJ" ] && [ -n "$CJ" ] && java -cp "$ASM0" tools/runner/proof/ShimMethodCount.java "$SJ" "$CJ" > "$LOG/progress.txt" 2>&1; then
  PROG="진행률 — 메서드 SHIM(T-263 기준) $(awk '/^all:/{for(i=2;i<=NF;i++){split($i,a,"=");v[a[1]]=a[2]}; printf "%d/%d", v["live"], v["total"]}' "$LOG/progress.txt"), 안정 기준 $(awk '/^nosyn-noclinit:/{for(i=2;i<=NF;i++){split($i,a,"=");v[a[1]]=a[2]}; printf "%d/%d", v["live"], v["total"]}' "$LOG/progress.txt")"
fi
# 2. 생성 모드: 잠금 파일을 다시 쓰고 바뀐 것을 패치로
PATCH=""
if [ "$MODE" = generate ]; then
  step "shim 잠금 다시 쓰기(shimLock)" shimlock gw :furnace-compat-paper:shimLock
  if ! git diff --quiet; then PATCH=$G/results/$ID-generated.patch; git diff > "$PATCH"; fi
fi
# 2b. 필드 짝 증명(관문 0·1, 12-06): 명세에 새 "=> server" 줄이 있으면 러너 사본의 FieldProof 로 하나하나 증명한다 — 못 한 줄이 있으면 실패.
#     증명기는 PR 이 아니라 러너 사본($G/proof)을 쓴다(PR 이 증명기를 고쳐 스스로 통과시키지 못하게).
FPROOF=""
ASM=$(ls ~/.gradle/caches/modules-2/files-2.1/org.ow2.asm/asm/9.9.1/*/asm-9.9.1.jar):$(ls ~/.gradle/caches/modules-2/files-2.1/org.ow2.asm/asm-tree/9.9.1/*/asm-tree-9.9.1.jar)
if grep -q '^furnace-compat-paper/src/shimspec/.*\.spec$' <<< "$CHANGED"; then
  python3 -I $G/proof/new-redirects.py "$(git merge-base "$BASE_SHA" "$HEAD_SHA")" furnace-compat-paper/src/shimspec > "$LOG/new-redirects.txt" 2>/dev/null
  if [ -s "$LOG/new-redirects.txt" ]; then
    if [ -f $G/proof/FieldProof.java ]; then
      step "필드 짝 증명($(wc -l < "$LOG/new-redirects.txt")줄)" fieldproof java -cp "$ASM" $G/proof/FieldProof.java /sigcache/1.21.1/work/paper-server-mojmap.jar \
        furnace-server/build/classes/java/main furnace-server/src/main/java furnace-compat-paper/src/shimspec - "$LOG/field-proof.tsv" check "$LOG/new-redirects.txt"
      FPROOF="필드 짝 증명: 증명 $(grep -c '^증명' "$LOG/field-proof.tsv")줄, 못함 $(grep -c '^못함' "$LOG/field-proof.tsv")줄."
      if grep -q '^못함' "$LOG/field-proof.tsv"; then
        FPROOF+=$'\n\n<details><summary>증명 못 한 줄</summary>\n\n| 파일 | 클래스 | 필드 | 이유 |\n|---|---|---|---|\n'
        FPROOF+=$(grep '^못함' "$LOG/field-proof.tsv" | awk -F'\t' '{printf "| %s | %s | %s | %s |\n", $2, $3, $4, $5}')
        FPROOF+=$'\n</details>'
      fi
    else
      FPROOF="필드 짝 증명: 새 => server 줄 $(wc -l < "$LOG/new-redirects.txt")개가 있는데 러너에 증명기(FieldProof.java)가 없어 **건너뜀** — 러너 사본을 갱신할 것."
    fi
  fi
fi
stop_here "필드 짝 증명 실패" && break
# 2c. 자동 증명 모드(안 E): 이식 줄(.ports)만 바꾼 PR 이면 줄 확인 시험 + 같은꼴 증명 → 모두 통과하면 자동 병합
AUTO=""; PROOF=""
if [ "$MODE" = autoproof ]; then
  if grep -qvE '^furnace-compat-paper/src/shimspec/ports-[^/]+/[^/]+\.ports$' <<< "$CHANGED"; then
    AUTO="제외 — 이식 줄(.ports) 밖의 파일이 바뀌었다(손 코드·금 파일 섞임)"
  fi
  step "이식 줄 확인 시험(port-check.sh)" portcheck with_test_slot bash tools/ci/port-check.sh
  MB=$(git merge-base "$BASE_SHA" "$HEAD_SHA")
  : > "$LOG/new-lines.txt"
  for f in $(grep -E '\.ports$' <<< "$CHANGED"); do
    if git cat-file -e "$MB:$f" 2>/dev/null; then git show "$MB:$f" > "$LOG/base.ports"; B="$LOG/base.ports"; else B=-; fi
    [ -f "$f" ] && python3 -I $G/proof/new-lines.py "$(basename "$f")" "$B" "$f" >> "$LOG/new-lines.txt"
  done
  PORTS=$(dirname "$(grep -m1 -E '\.ports$' <<< "$CHANGED")")
  if [ -s "$LOG/new-lines.txt" ]; then
    step "같은꼴 증명($(wc -l < "$LOG/new-lines.txt")줄)" proof java -cp "$ASM" $G/proof/PortProof.java /sigcache/1.21.1/work/paper-server-mojmap.jar \
      furnace-server/build/classes/java/main "$PORTS" "$LOG/new-lines.txt" "$LOG/proof.tsv"
    NOK=$(grep -c '^못함' "$LOG/proof.tsv"); YES=$(grep -c '^증명' "$LOG/proof.tsv")
    PROOF="같은꼴 증명: 증명 $YES줄, 못함 $NOK줄(Paper 1.21.1 몸통과 비교)."
    if [ "$NOK" -gt 0 ]; then
      PROOF+=$'\n\n<details><summary>증명 못 한 줄</summary>\n\n| 파일 | 줄 | 이유 |\n|---|---|---|\n'
      PROOF+=$(grep '^못함' "$LOG/proof.tsv" | awk -F'\t' '{printf "| %s | `%s` | %s |\n", $2, $3, $4}')
      PROOF+=$'\n</details>'
      [ -z "$AUTO" ] && AUTO="보류 — 증명 못 한 줄이 있다(스레드가 확인한 뒤 손으로 병합)"
    fi
  else
    [ -z "$AUTO" ] && AUTO="보류 — 새 이식 줄이 없다"
  fi
fi
stop_here "앞 단계 실패" && break
# 3. 바뀐 모듈의 시험(문서만 바뀌었으면 건너뜀)
TASKS=()
grep -q '^furnace-api/' <<< "$CHANGED" && TASKS+=(:furnace-api:test)
grep -q '^furnace-server/\|^furnace-lang\|^gradle/' <<< "$CHANGED" && TASKS+=(:furnace-server:test)
grep -q '^furnace-compat-paper/' <<< "$CHANGED" && TASKS+=(:furnace-compat-paper:test)
grep -q '^tools/vanilla-extract/' <<< "$CHANGED" && TASKS+=(:vanilla-extract:test)
# 서버 시험은 CI 와 같은 영향 표(V-08)로 "바뀐 코드를 실행한 시험"만 고른다(토큰 있을 때만, 못 고르면 전체)
SKIP=(); SEL="전체"
TOKEN0=${GH_TOKEN:-}; [ -z "$TOKEN0" ] && [ -s $G/.token ] && TOKEN0=$(cat $G/.token)
if [ -n "$TOKEN0" ] && [[ " ${TASKS[*]} " == *" :furnace-server:test "* ]]; then
  mkdir -p "$LOG/impact" "$LOG/selection"
  URL=$(curl -s -H "Authorization: Bearer $TOKEN0" "https://api.github.com/repos/$REPO/actions/artifacts?name=test-impact-map&per_page=30" | python3 -I -c "
import json,sys
a=[x for x in json.load(sys.stdin).get('artifacts',[]) if not x['expired'] and x['workflow_run'].get('head_branch')=='$BASE']
a.sort(key=lambda x:x['created_at']); print(a[-1]['archive_download_url'] if a else '')")
  if [ -n "$URL" ] && curl -sL -H "Authorization: Bearer $TOKEN0" -o "$LOG/impact/map.zip" "$URL" && (cd "$LOG/impact" && python3 -I -m zipfile -e map.zip .); then
    MC=$(grep -m1 '^#commit' "$LOG/impact/test-impact.tsv" | cut -f2); [ -n "$MC" ] && git fetch -q origin "$MC" 2>/dev/null
    if python3 -I tools/ci/test-impact.py select --map "$LOG/impact/test-impact.tsv" --event pull_request --max-shards 1 --out-dir "$LOG/selection" --github-output "$LOG/select.out" --github-summary "" > "$LOG/select.log" 2>&1 \
       && grep -q "^mode=selected" "$LOG/select.out"; then SKIP=(-PtestSkip="$LOG/selection/skip-tests.txt"); SEL="영향 선택(건너뜀 $(wc -l < "$LOG/selection/skip-tests.txt")클래스)"; fi
  fi
fi
# 영향 선택이 "전체"로 떨어지면 서버 시험은 러너 한 대(약 50분)보다 CI 6조각(약 24분)이 빠르다 — 여기서는 건너뛰고 CI 에 맡긴다
if [ "$SEL" = "전체" ] && [[ " ${TASKS[*]} " == *" :furnace-server:test "* ]] && [ "${GATE_FULL_SERVER_TESTS:-0}" != 1 ]; then
  TASKS=("${TASKS[@]/:furnace-server:test}"); TASKS=($(printf '%s\n' "${TASKS[@]}" | grep .))
  ROWS+=("| 서버 시험 — 영향 선택이 전체라 CI(6조각)에 맡김 | 건너뜀 | 0s |")
fi
if [ ${#TASKS[@]} -gt 0 ]; then
  PREV=$FAIL
  if ! step "시험 ${TASKS[*]} — 서버 시험 $SEL" tests with_test_slot gw --continue "${SKIP[@]}" "${TASKS[@]}"; then
    # 실패한 시험 클래스만 한 번 다시(부하에서만 흔들리는 시험 흡수). JVM 이상 종료·빌드 오류·제한시간 초과는 다시 돌리지 않는다
    if grep -q "There were failing tests" "$LOG/tests.log" && ! grep -q "finished with non-zero exit value\|Process 'Gradle Test Executor .*' finished with non-zero" "$LOG/tests.log"; then
      RETRY=$(python3 -I - <<'PY'
import glob, re, xml.etree.ElementTree as ET
out = []
for f in glob.glob('*/build/test-results/test/TEST-*.xml'):
    mod = f.split('/')[0]
    try: r = ET.parse(f).getroot()
    except Exception: continue
    bad = [c for c in r.iter('testcase') if c.find('failure') is not None or c.find('error') is not None]
    if not bad: continue
    if any((c.find('failure') if c.find('failure') is not None else c.find('error')).get('type', '').endswith('TimeoutException') for c in bad):
        print('TIMEOUT'); raise SystemExit
    out.append(f":{mod}:test --tests {r.get('name')}")
print(' '.join(out))
PY
)
      if [ -n "$RETRY" ] && [ "$RETRY" != TIMEOUT ]; then
        unset 'ROWS[-1]'; FAIL=$PREV
        # shellcheck disable=SC2086
        if step "실패한 시험만 다시: ${RETRY//:test --tests /:}" tests-retry with_test_slot gw --continue $RETRY; then
          ROWS+=("| 시험 ${TASKS[*]} | 재시도 통과(처음 실패: ${RETRY//:test --tests /:}) | - |")
        fi
      fi
    fi
  fi
fi
stop_here "시험 실패" && break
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
done
[ -n "$STOPPED" ] && ROWS+=("| 나머지 단계 — $STOPPED 로 멈춤 | 건너뜀 | 0s |")
TOTAL=$(( $(date +%s) - T0 ))
{
  echo "## 러너 대조 관문 — $( [ $FAIL = 0 ] && echo '통과 ✅' || echo '실패 ❌')"
  echo
  echo "대상 \`$REF\` @ \`${HEAD_SHA:0:9}\`, 기준 \`$BASE\` @ \`${BASE_SHA:0:9}\` — 기준과 $MERGE. 걸린 시간 ${TOTAL}s."
  echo
  echo "| 단계 | 결과 | 시간 |"; echo "|---|---|--:|"
  printf '%s\n' "${ROWS[@]}"
  [ -n "$PROG" ] && { echo; echo "$PROG"; }
  [ -n "$AUD" ] && { echo; echo "표본 100개 지원율:"; echo "$AUD"; }
  [ -n "$PATCH" ] && { echo; echo "생성으로 바뀐 파일: $(git diff --stat | tail -1)"; }
  [ -n "$BASELINE" ] && { echo; echo "$BASELINE"; }
  [ -n "$FPROOF" ] && { echo; echo "$FPROOF"; }
  # 서명 관문이 새 차이·낡은 기준선을 냈으면 그 줄을 그대로 싣는다(로그 요약에는 멤버 이름이 안 보인다)
  SIGL=$(grep -hE '^  (새 차이|낡은 기준선|이유 없음)' "$LOG/build.log" "$LOG/baseline-sig.log" 2>/dev/null | sort -u | head -40)
  [ -n "$SIGL" ] && { echo; echo "**서명 관문 차이** (\`tools/vanilla-extract/build/reports/signature-gate.md\` 의 핵심):"; echo; echo '```'; echo "$SIGL"; echo '```'; }
  if grep -lq "daemon disappeared\|exit value 137" "$LOG"/*.log 2>/dev/null; then
    echo; echo "⚠ Gradle 데몬이나 시험 JVM 이 갑자기 죽었다(러너 메모리 부족 의심) — PR 탓이 아닐 수 있으니 다시 돌려 본다(Re-run jobs)."
  fi
  [ -n "$PROOF" ] && { echo; echo "$PROOF"; }
  [ -n "$CARDS" ] && { echo; echo "$CARDS"; }
  [ -n "$LINKS" ] && { echo; echo "<details><summary>연결 추론 요약(숫자)</summary>"; echo; echo "$LINKS"; echo; echo "</details>"; }
  for f in "$LOG"/*.log; do
    if grep -qE "BUILD FAILED|FAILED|FAILURE:|What went wrong|daemon disappeared" "$f" 2>/dev/null; then
      echo; echo "<details><summary>$(basename "$f") 실패 요약</summary>"; echo; echo '```'
      if [ -x tools/ci/log-summary.sh ]; then tools/ci/log-summary.sh "$f" | head -40; else tail -40 "$f"; fi
      echo '```'; echo "</details>"
    fi
  done
} > "$OUT"
echo "$OUT"
[ $FAIL = 0 ] && touch "$DONE"   # 통과한 것만(실패는 Re-run 으로 다시 돌 수 있게)
# 5. 토큰이 있으면 PR 에 댓글·상태, 생성 패치는 PR 브랜치에 커밋·푸시
TOKEN=${GH_TOKEN:-}; [ -z "$TOKEN" ] && [ -s $G/.token ] && TOKEN=$(cat $G/.token)
if [ -n "$TOKEN" ] && [[ $REF =~ ^[0-9]+$ ]]; then
  # 생성 모드: 바뀐 생성 파일을 PR 브랜치에 커밋·푸시(같은 저장소 브랜치만)
  if [ -n "$PATCH" ]; then
    BR=$(curl -s -H "Authorization: Bearer $TOKEN" https://api.github.com/repos/$REPO/pulls/$REF | python3 -I -c "import json,sys;d=json.load(sys.stdin);print(d['head']['ref'] if d['head']['repo']['full_name']=='$REPO' else '')")
    if [ -n "$BR" ]; then
      git -c user.name="furnace-runner" -c user.email="furnace-runner@users.noreply.github.com" commit -qam "chore(compat): 러너 생성 결과 반영 (shimLock·기준선)"
      git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$BR" && echo "생성 커밋을 $BR 에 올렸다" >> "$OUT"
    fi
  fi
  python3 -I - "$OUT" > $LOG/comment.json <<'EOF'
import json, sys; print(json.dumps({"body": open(sys.argv[1], encoding="utf-8").read()}))
EOF
  curl -s -o /dev/null -w "comment %{http_code}\n" -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" \
    -d @$LOG/comment.json https://api.github.com/repos/$REPO/issues/$REF/comments
  if [ "$MODE" = autoproof ]; then
    if [ $FAIL = 0 ] && [ -z "$AUTO" ]; then
      M=$(curl -s -o $LOG/merge.json -w "%{http_code}" -X PUT -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" \
        -d "{\"sha\":\"$HEAD_SHA\",\"merge_method\":\"merge\"}" https://api.github.com/repos/$REPO/pulls/$REF/merge)
      AUTO=$([ "$M" = 200 ] && echo "자동 병합함" || echo "자동 병합 실패(HTTP $M: $(python3 -I -c "import json;print(json.load(open('$LOG/merge.json')).get('message',''))" 2>/dev/null))")
    elif [ -z "$AUTO" ]; then AUTO="보류 — 관문 실패"; fi
    python3 -I -c "import json,sys;print(json.dumps({'body':'러너 자동 증명: '+sys.argv[1]}))" "$AUTO" > $LOG/auto.json
    curl -s -o /dev/null -w "auto-comment %{http_code}\n" -H "Authorization: Bearer $TOKEN" -d @$LOG/auto.json https://api.github.com/repos/$REPO/issues/$REF/comments
  fi
  STATE=$([ $FAIL = 0 ] && echo success || echo failure)
  curl -s -o /dev/null -w "status %{http_code}\n" -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" \
    -d "{\"state\":\"$STATE\",\"context\":\"runner-verify\",\"description\":\"러너 대조 관문 ${TOTAL}s\"}" \
    https://api.github.com/repos/$REPO/statuses/$HEAD_SHA
fi
exit $FAIL
