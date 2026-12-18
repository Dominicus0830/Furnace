#!/usr/bin/env bash
# 병합 열차(작업 방식 평가 12-16 1번): 라벨 runner-train 이 붙은 열린 PR 들을 임시 브랜치에 차례로 합치고, 기계 생성 파일
# (Craft 진짜 몸통 표·서명 기준선·shim 잠금)을 한 번만 다시 만든 뒤, 관문(gate.sh)을 한 번 돌려 통과하면 묶음 전체를 기준 브랜치에 올린다.
# 실패하면 묶음을 반으로 나눠 다시 돌려 범인 PR 만 뺀다(그 PR 에 댓글을 달고 라벨을 뗀다).
# 사용: GH_TOKEN=<토큰> train.sh once   — 한 번 돈다(줄 선 PR 이 없으면 바로 끝).
#       GH_TOKEN=<토큰> train.sh loop <분> — <분> 동안 15분마다 돈다(워크플로 runner-train 이 부른다).
set -uo pipefail
G=/work/gate; R=$G/repo-train; BASE=claude/quirky-wright-lra834; REPO=Dominicus0830/Furnace
LABEL=${TRAIN_LABEL:-runner-train}; TOKEN=${GH_TOKEN:-}; [ -z "$TOKEN" ] && [ -z "${TRAIN_DRY:-}" ] && { echo "토큰이 필요하다"; exit 2; }
export JAVA_TOOL_OPTIONS=-Dfile.encoding=UTF-8 ORG_GRADLE_PROJECT_skipOracle=true
# 생성 파일: 합칠 때 충돌하면 열차 쪽을 두고(어차피 다시 만든다) 넘어간다
GENERATED='^(furnace-compat-paper/src/test/resources/craft-live-api-methods-[^/]*\.txt|.*shim-signature-baseline[^/]*\.txt|furnace-compat-paper/src/shimspec/[^/]*\.lock)$'
LOGD=$G/logs/train; mkdir -p "$LOGD"
api() { curl -s -H "Authorization: Bearer $TOKEN" -H "Accept: application/vnd.github+json" "$@"; }
say() { echo "$(date -u +%FT%TZ) $*" | tee -a "$LOGD/train.log"; }
comment() {   # comment <PR> <본문>
  python3 -I -c 'import json,sys;print(json.dumps({"body":sys.argv[1]}))' "$2" | api -o /dev/null -d @- "https://api.github.com/repos/$REPO/issues/$1/comments"
}
unlabel() { api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/issues/$1/labels/$LABEL"; }
# 단계마다 제한시간: 멈춘 gradle 하나가 열차 전체를 몇 시간씩 붙잡지 못하게 한다(gate.sh 의 STEP_TIMEOUT 과 같은 방식).
STEP_TIMEOUT=${STEP_TIMEOUT:-3600}
gw() { timeout --kill-after=60 "$STEP_TIMEOUT" ./gradlew --console=plain "$@"; local rc=$?; [ $rc = 124 ] && echo "단계 제한시간(${STEP_TIMEOUT}s) 초과 — 멈춘 것으로 보고 끊음"; return $rc; }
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

queue() {   # 줄 선 PR: "번호 머리커밋" 을 번호 순으로
  api "https://api.github.com/repos/$REPO/pulls?state=open&base=$BASE&per_page=100" | python3 -I -c "
import json, sys
for p in sorted(json.load(sys.stdin), key=lambda p: p['number']):
    if p.get('draft') or p['head']['repo'] is None or p['head']['repo']['full_name'] != '$REPO': continue
    if '$LABEL' in {l['name'] for l in p['labels']}: print(p['number'], p['head']['sha'])"
}

# run <PR...> : 묶음 하나를 합치고 다시 만들고 대조한다. 통과면 0(기준 브랜치에 올림), 아니면 반으로 나눈다.
run() {
  local prs=("$@") ts; ts=$(date -u +%Y%m%d-%H%M%S)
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
        comment "$n" "병합 열차: 기준 브랜치·앞 PR 과 손 파일이 충돌해 이번 열차에서 뺐습니다(\`$(echo $left | tr '\n' ' ')\`). 기준 브랜치를 합쳐 다시 푸시하면 다음 열차에 탑니다."
      fi
    fi
  done
  [ ${#merged[@]} -eq 0 ] && return 0
  # 기계 생성 파일을 한 번만 다시 만든다
  local CT=furnace-compat-paper/src/test/resources/craft-live-api-methods-1.21.1.txt
  cp "$CT" "$LOGD/craft-live.old" 2>/dev/null
  with_test_slot gw -PrequireFullShells=true :furnace-compat-paper:fullShellsTest --tests '*CraftLiveMethodsTest' -Dfurnace.craftLive.write=true > "$LOGD/regen-craft-$ts.log" 2>&1
  if ! python3 -I $G/baseline-summary.py "$LOGD/craft-live.old" "$CT" furnace-compat-paper/build/full-shells/craft-live-sets.tsv $G/state/craft-live-sets.tsv > "$LOGD/regen-craft-sum-$ts.log" 2>&1; then
    git checkout -q -- "$CT"   # 줄어든 클래스가 있으면 표를 덮어쓰지 않는다(관문이 실패로 알린다)
  fi
  gw :vanilla-extract:signatureGate -PsigBaselinePrune=true > "$LOGD/regen-sig-$ts.log" 2>&1
  gw :furnace-compat-paper:shimLock > "$LOGD/regen-lock-$ts.log" 2>&1
  git add -A; git diff --cached --quiet || git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com commit -q -m "chore(compat): 열차 생성 결과 반영 (Craft 표·서명 기준선·shim 잠금)"
  if [ -n "${TRAIN_DRY:-}" ]; then say "(시험) 합침 #${merged[*]}, 생성 커밋 $(git log --oneline -1 | cut -c1-60)"; return 0; fi
  local tb="runner-train/$ts"
  git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$tb" || { say "열차 브랜치 올리기 실패"; return 2; }
  say "열차 $tb: #${merged[*]} 대조 시작"
  local res rc
  res=$(GATE_SLOT=trainv timeout --kill-after=60 "${GATE_TIMEOUT:-5400}" $G/gate.sh "$tb" verify 2>&1 | tail -1)
  rc=$(grep -q '통과 ✅' "$res" 2>/dev/null && echo 0 || echo 1)
  if [ "$rc" = 0 ]; then
    cd "$R"; git checkout -q train 2>/dev/null; git fetch -q origin "$BASE"
    if [ "$(git rev-parse FETCH_HEAD)" != "$base_sha" ]; then   # 그사이 기준 브랜치가 움직였으면 합쳐서 올린다(손 파일 충돌이면 다음 열차로)
      git -c user.name=furnace-runner -c user.email=furnace-runner@users.noreply.github.com merge -q --no-edit FETCH_HEAD || { git merge --abort; say "기준 브랜치가 움직여 충돌 — 다음 열차로"; api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"; return 1; }
    fi
    if git push -q "https://x-access-token:$TOKEN@github.com/$REPO.git" "HEAD:refs/heads/$BASE"; then
      say "열차 $tb 병합: #${merged[*]}"
      for n in "${merged[@]}"; do comment "$n" "병합 열차로 기준 브랜치에 들어갔습니다(같이 탄 PR: #${merged[*]}). 대조 결과: \`$tb\` $(head -1 "$res" | sed 's/^## //')"; unlabel "$n"; done
    else
      say "기준 브랜치 올리기 실패(보호 규칙?)"
    fi
    api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"
    return 0
  fi
  api -o /dev/null -X DELETE "https://api.github.com/repos/$REPO/git/refs/heads/$tb"
  if [ ${#merged[@]} -eq 1 ]; then
    n=${merged[0]}; say "#$n 단독으로도 실패 — 뺌"
    comment "$n" "병합 열차: 이 PR 만으로도 대조가 실패해 빼고 라벨을 뗐습니다. 고친 뒤 라벨을 다시 붙이세요.

$(cat "$res" 2>/dev/null | head -60)"
    unlabel "$n"; return 1
  fi
  local h=$(( ${#merged[@]} / 2 ))
  say "열차 실패 — 반으로 나눠 다시: #${merged[*]:0:h} / #${merged[*]:h}"
  run "${merged[@]:0:h}"; run "${merged[@]:h}"
}

once() {
  exec 7>$G/state/train.lock; flock -n 7 || { say "다른 열차가 도는 중"; return 0; }
  for d in "$R" $G/repo-trainv; do [ -d "$d" ] || { git clone -q $G/repo "$d"; git -C "$d" remote set-url origin https://github.com/$REPO.git; }; done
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
      sleep 900
    done
    say "정해진 시간이 끝나 다음 열차 실행을 건다"
    api -o /dev/null -w "dispatch %{http_code}\n" -X POST -d "{\"ref\":\"$BASE\"}" \
      "https://api.github.com/repos/$REPO/actions/workflows/runner-train.yml/dispatches" | tee -a "$LOGD/train.log" ;;
esac
