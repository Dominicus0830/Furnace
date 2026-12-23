#!/usr/bin/env bash
# 병합 열차(작업 방식 평가 12-16 1번): 라벨 runner-train 이 붙은 열린 PR 들을 임시 브랜치에 차례로 합치고, 기계 생성 파일
# (Craft 진짜 몸통 표·서명 기준선·shim 잠금)을 한 번만 다시 만든 뒤, 관문(gate.sh)을 한 번 돌려 통과하면 묶음 전체를 기준 브랜치에 올린다.
# 실패하면 묶음을 반으로 나눠 다시 돌려 범인 PR 만 뺀다(그 PR 에 댓글을 달고 라벨을 뗀다).
# 사용: GH_TOKEN=<토큰> train.sh once   — 한 번 돈다(줄 선 PR 이 없으면 바로 끝).
#       GH_TOKEN=<토큰> train.sh loop <분> — <분> 동안 돈다(워크플로 runner-train 이 부른다). 줄이 남아 있으면 바퀴 사이에 쉬지 않고(20초) 바로 다음 바퀴,
#                                           줄이 비면 5분마다 본다(작업 방식 평가 12-19 수리 1: 예전엔 바퀴마다 무조건 15분 쉬어 간격 중앙값이 30분이었다).
set -uo pipefail
unset RUNNER_TRACKING_ID   # 12-23 도미니코 허락: 다른 러너 작업이 끝날 때 러너가 그 작업 표지가 붙은 프로세스를 정리하며, 함께 쓰던 gradle 데몬까지 꺼 버렸다
# 12-22 도미니코 허락: 나눈 두 반쪽을 둘째 자리에서 동시에 돌린다(TRAIN_PARALLEL 기본 켬). 싼 선별(TRAIN_SCREEN)도 12-22 08:35 허락으로 켬.
G=/work/gate; R=${R:-$G/repo-train}; GSLOT=${GSLOT:-trainv}; TRAIN_PARALLEL=${TRAIN_PARALLEL-1}; TRAIN_SCREEN=${TRAIN_SCREEN-1}; BASE=claude/quirky-wright-lra834; REPO=Dominicus0830/Furnace
LABEL=${TRAIN_LABEL:-runner-train}; TOKEN=${GH_TOKEN:-}; [ -z "$TOKEN" ] && [ -z "${TRAIN_DRY:-}" ] && { echo "토큰이 필요하다"; exit 2; }
export JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 ORG_GRADLE_PROJECT_skipOracle=true
# 생성 파일: 합칠 때 충돌하면 열차 쪽을 두고(어차피 다시 만든다) 넘어간다
GENERATED='^(furnace-compat-paper/src/test/resources/craft-live-api-methods-[^/]*\.txt|.*shim-signature-baseline[^/]*\.txt|furnace-compat-paper/src/shimspec/[^/]*\.lock)$'
LOGD=$G/logs/train; mkdir -p "$LOGD"
SKIP=$G/state/train-skip.txt; touch "$SKIP" 2>/dev/null   # "PR번호 머리커밋": 손 파일 충돌로 뺀 PR. 같은 커밋이면 다시 태우지도, 댓글을 또 달지도 않는다(수리 3)
LAPS=$LOGD/laps.tsv                                       # 바퀴마다 한 줄: 시각 열차 PR들 결과 shim숫자(수리 4)
# 같은 묶음을 환경 탓(힙·제한시간·네트워크)으로 한 번 더 돌려 보는 표시. 키는 PR 번호들.
declare -A RETRIED
# 환경 탓 실패로 보는 글자: PR 잘못이 아니므로 PR 을 빼지 않고 한 번 다시 돈다(수리 3, 12-17~19 단독 실패 19번 중 힙 부족 3).
INFRA='OutOfMemoryError|Java heap space|GC overhead|단계 제한시간|No space left|Connection reset|Read timed out|Could not (resolve|GET|HEAD)|Gradle daemon disappeared|Daemon.*(crashed|disappeared)|daemon disappeared|daemon has been stopped'   # 12-23 도미니코 허락: 빌드 데몬이 꺼진 실패도 환경 탓(같은 묶음 한 번만 다시)
api() { curl -s -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" "$@"; }
say() { echo "$(date -u +%FT%TZ) $*" | tee -a "$LOGD/train.log"; }
comment() {   # comment <PR> <본문>
  python3 -I -c 'import json,sys;print(json.dumps({"body":sys.argv[1]}))' "$2" | api -o /dev/null -d @- "https://api.github.com/repos/$REPO/issues/$1/comments"
}
unlabel() { api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/issues/$1/labels/$LABEL"; }
# 단계마다 제한시간: 멈춘 gradle 하나가 열차 전체를 몇 시간씩 붙잡지 못하게 한다(gate.sh 의 STEP_TIMEOUT 과 같은 방식).
STEP_TIMEOUT=${STEP_TIMEOUT:-3600}
gw() { timeout --kill-after=60 "$STEP_TIMEOUT" ./gradlew --console=plain --no-daemon -Dorg.gradle.jvmargs=-Xmx2g "$@"; local rc=$?; [ $rc = 124 ] && echo "단계 제한시간(${STEP_TIMEOUT}s) 초과 — 멈춘 것으로 보고 끊음"; return $rc; }
with_test_slot() {   # gate.sh 와 같은 시험 자리(메모리) — 러너 여럿과 나눠 쓴다
  while true; do
    for i in $(seq 1 ${TEST_SLOTS:-3}); do
      exec {tfd}>$G/state/test-$i.lock
      if flock -n $tfd; then "$@"; local rc=$?; exec {tfd}>&-; return $rc; fi
      exec {tfd}>&-
    done
    sleep 15
  done
}

queue() {   # 줄 선 PR: "번호 머리커밋" 을 번호 순으로(충돌로 뺀 같은 커밋은 제외)
  api "https://api.github.com/repos/$REPO/pulls?state=open&base=$BASE&per_page=100" | python3 -I -c "
import json, sys
for p in sorted(json.load(sys.stdin), key=lambda p: p['number']):
    if p.get('draft') or p['head']['repo'] is None or p['head']['repo']['full_name'] != '$REPO': continue
    if '$LABEL' in {l['name'] for l in p['labels']}: print(p['number'], p['head']['sha'])" | grep -vxFf "$SKIP" || true
}
lap_log() {   # lap_log <열차> <결과> <PR...> : 바퀴 기록 한 줄(결과 파일의 메서드 SHIM 숫자 포함)
  local tb=$1 result=$2; shift 2
  printf '%s\t%s\t#%s\t%s\t%s\n' "$(date -u +%FT%TZ)" "$tb" "$*" "$result" "$(grep -h '메서드 SHIM' "${res:-/dev/null}" 2>/dev/null | head -1 | sed 's/^.*진행률 — //')" >> "$LAPS"
}

# run <PR...> : 묶음 하나를 합치고 다시 만들고 대조한다. 통과면 0(기준 브랜치에 올림), 아니면 반으로 나눈다.
run() {
  local prs=("$@") ts; ts=$(date -u +%Y%m%d-%H%M%S); [ "$GSLOT" != trainv ] && ts="$ts-b"   # 12-22: 동시 반쪽이 같은 초에 시작해 같은 열차 가지·관문 ID 를 쓰던 것을 막는다
  cd "$R" || return 2
  git fetch -q origin "$BASE" || return 2
  local base_sha; base_sha=$(git rev-parse FETCH_HEAD)
  git reset -q --hard; git clean -qfdx -e .gradle -e build -e '*/build'; git checkout -q -B train "$base_sha"
  local merged=() n sha
  for n in "${prs[@]}"; do
    git fetch -q origin "pull/$n/head" || { say "#$n 받기 실패"; continue; }
    sha=$(git rev-parse FETCH_HEAD)
    if git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com merge -q --no-edit -m "열차: #$n 합침" "$sha" > "$LOGD/merge-$n.log" 2>&1; then
      merged+=("$n")
    else
      local left; left=$(git diff --name-only --diff-filter=U | grep -vE "$GENERATED")
      if [ -z "$left" ]; then   # 생성 파일만 충돌: 열차 쪽을 두고 합침(뒤에서 다시 만든다)
        git diff --name-only --diff-filter=U | xargs -r git checkout --ours -- && git add -A && \
          git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com commit -q --no-edit && merged+=("$n")
      else
        git merge --abort
        say "#$n 충돌로 뺌: $(echo $left | tr '\n' ' ')"
        echo "$n $sha" >> "$SKIP"
        comment "$n" "병합 열차: 기준 브랜치·앞 PR 과 손 파일이 충돌해 이번 열차에서 뺐습니다(\`$(echo $left | tr '\n' ' ')\`). 기준 브랜치를 합쳐 다시 푸시하면 다음 열차에 탑니다."
      fi
    fi
  done
  [ ${#merged[@]} -eq 0 ] && return 0
  local tb="runner-train/$ts" res rc scrfail=""
  # 12-22 싼 선별: 합친 묶음을 먼저 컴파일만 해 본다(따뜻하면 30초 안팎). 안 되면 다시 만들기·올리기·16분 대조 없이 바로 실패로 보고 나눈다.
  if [ -n "${TRAIN_SCREEN:-}" ] && ! gw classes testClasses > "$LOGD/screen-$ts.log" 2>&1; then
    res="$LOGD/screen-$ts.log"; scrfail=1; say "선별: 컴파일 실패 — 대조 없이 나눔 #${merged[*]}"
  fi
  if [ -z "$scrfail" ]; then
  # 기계 생성 파일을 한 번만 다시 만든다
  local CT=furnace-compat-paper/src/test/resources/craft-live-api-methods-1.21.1.txt
  cp "$CT" "$LOGD/craft-live.old" 2>/dev/null
  with_test_slot gw -PrequireFullShells=true :furnace-compat-paper:fullShellsTest --tests '*CraftLiveMethodsTest' -Dfurnace.craftLive.write=true > "$LOGD/regen-craft-$ts.log" 2>&1
  if ! python3 -I $G/baseline-summary.py "$LOGD/craft-live.old" "$CT" furnace-compat-paper/build/full-shells/craft-live-sets.tsv $G/state/craft-live-sets.tsv > "$LOGD/regen-craft-sum-$ts.log" 2>&1; then
    git checkout -q -- "$CT"   # 줄어든 클래스가 있으면 표를 덮어쓰지 않는다(관문이 실패로 알린다)
  fi
  gw :vanilla-extract:signatureGate -PsigBaselinePrune=true > "$LOGD/regen-sig-$ts.log" 2>&1
  gw :furnace-compat-paper:shimLock > "$LOGD/regen-lock-$ts.log" 2>&1
  python3 -I tools/compat/entity-data-spec.py > "$LOGD/regen-entity-$ts.log" 2>&1   # 엔티티 데이터 명세(entity.spec) — 서명표가 있는 러너에서만 만들 수 있다
  git add -A; git diff --cached --quiet || git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com commit -q -m "chore(compat): 열차 생성 결과 반영 (Craft 표·서명 기준선·shim 잠금·엔티티 명세)"
  if [ -n "${TRAIN_DRY:-}" ]; then say "(시험) 합침 #${merged[*]}, 생성 커밋 $(git log --oneline -1 | cut -c1-60)"; return 0; fi
  git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$tb" || { say "열차 브랜치 올리기 실패"; return 2; }
  say "열차 $tb: #${merged[*]} 대조 시작"
  res=$(GATE_SLOT=$GSLOT timeout --kill-after=60 "${GATE_TIMEOUT:-5400}" $G/gate.sh "$tb" verify 2>&1 | tail -1)
  if [ ! -f "$res" ]; then   # 12-22: 관문이 결과 파일 없이 끝나면(가지 받기 실패 등) PR 탓으로 보지 않고 한 번 다시, 그래도 없으면 라벨을 둔 채 다음 바퀴로
    say "관문 결과 없음($(echo "$res" | cut -c1-120)) — 30초 뒤 한 번 다시"; sleep 30
    res=$(GATE_SLOT=$GSLOT timeout --kill-after=60 "${GATE_TIMEOUT:-5400}" $G/gate.sh "$tb" verify 2>&1 | tail -1)
    if [ ! -f "$res" ]; then say "관문 결과 없음(러너 문제로 봄, 라벨 유지): $(echo "$res" | cut -c1-120)"; api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"; return 2; fi
  fi
  fi   # 선별 통과 묶음만 여기까지 왔다
  rc=1; [ -z "$scrfail" ] && grep -q '통과 ✅' "$res" 2>/dev/null && rc=0
  if [ "$rc" = 0 ]; then
    exec {plk}>$G/state/train-push.lock; flock $plk   # 12-22: 반쪽 둘이 동시에 통과해도 기준 브랜치에는 하나씩 올린다
    cd "$R"; git checkout -q train 2>/dev/null; git fetch -q origin "$BASE"
    if [ "$(git rev-parse FETCH_HEAD)" != "$base_sha" ]; then   # 그사이 기준 브랜치가 움직였으면 합쳐서 올린다(손 파일 충돌이면 다음 열차로)
      git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com merge -q --no-edit FETCH_HEAD || { git merge --abort; exec {plk}>&-; say "기준 브랜치가 움직여 충돌 — 다음 열차로"; api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"; return 1; }
    fi
    if git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$BASE"; then
      say "열차 $tb 병합: #${merged[*]}"
      lap_log "$tb" 병합 "${merged[@]}"
      for n in "${merged[@]}"; do comment "$n" "병합 열차로 기준 브랜치에 들어갔습니다(같이 탄 PR: #${merged[*]}). 대조 결과: \`$tb\` $(head -1 "$res" | sed 's/^## //')
$(grep -h '진행률' "$res" 2>/dev/null | head -1)"; unlabel "$n"; done
    else
      say "기준 브랜치 올리기 실패(보호 규칙?)"
    fi
    exec {plk}>&-
    api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"
    return 0
  fi
  api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"
  lap_log "$tb" 실패 "${merged[@]}"
  local key="${merged[*]}"
  if [ -z "${RETRIED[$key]:-}" ] && grep -qE "$INFRA" "$res" 2>/dev/null; then   # 환경 탓이면 PR 을 빼지 않고 같은 묶음을 한 번 더
    RETRIED[$key]=1; say "환경 탓 실패로 보임(힙·제한시간·네트워크) — 같은 묶음 #${merged[*]} 을 한 번 다시"
    run "${merged[@]}"; return $?
  fi
  if [ ${#merged[@]} -eq 1 ]; then
    n=${merged[0]}; say "#$n 단독으로도 실패 — 뺌"
    comment "$n" "병합 열차: 이 PR 만으로도 대조가 실패해 빼고 라벨을 뗐습니다. 고친 뒤 라벨을 다시 붙이세요.

$(cat "$res" 2>/dev/null | head -60)"
    unlabel "$n"; return 1
  fi
  local h=$(( ${#merged[@]} / 2 ))
  say "열차 실패 — 반으로 나눠 다시: #${merged[*]:0:h} / #${merged[*]:h}"
  local A=("${merged[@]:0:h}") B=("${merged[@]:h}")
  # 12-22: 둘째 자리(repo-train2·관문 trainv2)가 비어 있으면 앞 반쪽을 그 자리에서 동시에 돌린다. 시험 단계는 관문의 시험 자리(3개)를 함께 쓴다.
  if [ -n "${TRAIN_PARALLEL:-}" ] && exec {slk}>$G/state/train-slot2.lock && flock -n $slk; then
    say "반쪽 동시 실행: #${A[*]} (둘째 자리) / #${B[*]}"
    ( R=$G/repo-train2 GSLOT=trainv2 run "${A[@]}" ) & local pa=$!
    exec {slk}>&-   # 자식이 잠금을 쥐고 있다
    run "${B[@]}"; wait $pa
  else
    [ -n "${slk:-}" ] && exec {slk}>&- 2>/dev/null
    run "${A[@]}"; run "${B[@]}"
  fi
}

once() {
  exec 7>$G/state/train.lock; flock -n 7 || { say "다른 열차가 도는 중"; return 0; }
  for d in "$R" $G/repo-trainv $G/repo-train2 $G/repo-trainv2; do
    [ -d "$d" ] || { git clone -q $G/repo "$d"; git -C "$d" remote set-url origin https://github.com/$REPO.git; }
    # 여러 PR 이 같은 자리에 덧붙이는 공용 파일은 열차 안에서만 양쪽 줄을 모두 남겨 합친다(수리 2). 합친 결과는 곧바로 컴파일·대조로 검사되므로
    # 줄이 겹치거나 어긋나면 그 열차가 실패해 반으로 나뉜다. 저장소 .gitattributes 의 *.spec/ports/links 규칙은 그대로 따로 있다.
    mkdir -p "$d/.git/info"; cp "$G/train-attributes" "$d/.git/info/attributes" 2>/dev/null || cp "$(dirname "$0")/train-attributes" "$d/.git/info/attributes" 2>/dev/null || true
  done
  if [ -n "${TRAIN_PRS:-}" ]; then Q=(); for n in $TRAIN_PRS; do Q+=("$n -"); done; else mapfile -t Q < <(queue); fi
  [ ${#Q[@]} -eq 0 ] && return 0
  local nums=(); for q in "${Q[@]}"; do nums+=("${q%% *}"); done
  say "열차 출발: #${nums[*]}"
  run "${nums[@]}"
}

case "${1:-once}" in
  once) once ;;
  loop)   # 라벨 이벤트가 실행을 만들지 않는 일이 있어(12-16 밤, 3시간 멈춤) 줄이 비어도 끝내지 않고 5분마다 본다.
           # 정해진 시간이 지나면 자기 자신을 다시 걸어(workflow_dispatch) 끊기지 않게 한다. 열차가 있으면 15분 간격.
    end=$(( $(date +%s) + ${2:-1200} * 60 ))
    while [ $(date +%s) -lt $end ]; do
      if [ -z "$(queue)" ]; then sleep 300; continue; fi
      # 한 바퀴(합치기·다시 만들기·대조)도 통째로 제한한다. 시험 자리를 못 잡아 영원히 기다리는 일도 여기서 끊긴다.
      timeout --kill-after=60 "${ONCE_TIMEOUT:-10800}" bash "$0" once || say "열차 한 바퀴가 제한시간 안에 끝나지 않았거나 실패(종료 $?) — 다음 바퀴로"
      sleep 20   # 줄이 남아 있으면 바로 다음 바퀴(줄이 비면 위에서 5분 간격). 충돌로 뺀 PR 은 SKIP 으로 걸러져 헛돌지 않는다.
    done
    say "정해진 시간이 끝나 다음 열차 실행을 건다"
    api -o /dev/null -w "dispatch %{http_code}\n" -X POST -d "{\"ref\":\"$BASE\"}" \
      "https://api.github.com/repos/$REPO/actions/workflows/runner-train.yml/dispatches" | tee -a "$LOGD/train.log" ;;
esac
