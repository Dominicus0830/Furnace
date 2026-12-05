#!/usr/bin/env bash
# 대기열 훑기: 3분마다 (1) 라벨 runner-verify·runner-generate 가 붙은 열린 PR 의 새 머리 커밋, (2) queue/ 의 요청 파일(한 줄: <PR 번호|브랜치> [generate])
# 을 찾아 gate.sh 로 하나씩 돌린다. 같은 (PR, 커밋)은 한 번만. 사용: nohup /work/gate/poll.sh >> /work/gate/logs/poll.log 2>&1 &
G=/work/gate; REPO=Dominicus0830/Furnace
while true; do
  AUTH=(); [ -s $G/.token ] && AUTH=(-H "Authorization: Bearer $(cat $G/.token)")
  curl -s --max-time 30 "${AUTH[@]}" "https://api.github.com/repos/$REPO/pulls?state=open&per_page=100" > $G/state/pulls.json
  python3 -I - $G/state/pulls.json > $G/state/todo.txt <<'EOF'
import json, sys
try: prs = json.load(open(sys.argv[1]))
except Exception: prs = []
for p in prs if isinstance(prs, list) else []:
    labels = {l["name"] for l in p.get("labels", [])}
    mode = "generate" if "runner-generate" in labels else "verify" if "runner-verify" in labels else None
    if mode: print(p["number"], p["head"]["sha"], mode)
EOF
  while read -r num sha mode; do
    key="pr$num-${sha:0:9}-$mode"
    [ -e $G/state/done/$key ] && continue
    mkdir -p $G/state/done; echo "$(date -u +%FT%TZ) 시작 $key"
    $G/gate.sh "$num" "$mode"; echo "$(date -u +%FT%TZ) 끝 $key rc=$?"; touch $G/state/done/$key
  done < $G/state/todo.txt
  for f in $(ls -tr $G/queue/*.req 2>/dev/null); do
    read -r ref mode < "$f"; mv "$f" "$f.running"
    echo "$(date -u +%FT%TZ) 시작 수동 $ref ${mode:-verify}"
    $G/gate.sh "$ref" "${mode:-verify}"; echo "$(date -u +%FT%TZ) 끝 수동 $ref rc=$?"; mv "$f.running" "$f.done"
  done
  sleep 180
done
