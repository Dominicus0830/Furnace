#!/usr/bin/env bash
# 코디네이터 한 시간 자동 점검(작업 방식 평가 2026-12-19 수리 7): 병합·열차·CI 가 멈췄는지 스스로 확인하는 보고서를 마크다운으로 낸다.
# 도미니코가 "CI·병합 끝난 거 알아서 감지해야지"라고 한 것(12-19)에 답하는 도구. 읽기 전용(gh api GET 만).
# 사용: tools/coordinator/hourly-check.sh [기준 브랜치] [저장소]      필요: gh(인증됨), python3
# 판정 줄(맨 앞 이모지)을 보고: 🔴 즉시 조치(스레드·러너 깨우기), 🟡 지켜보기, 🟢 정상.
set -uo pipefail
BASE=${1:-claude/quirky-wright-lra834}; REPO=${2:-Dominicus0830/Furnace}
NOW=$(date -u +%s)
gh api -X GET "repos/$REPO/commits" -f sha="$BASE" -f per_page=100 > /tmp/hc-commits.json 2>/dev/null || echo '[]' > /tmp/hc-commits.json
gh api -X GET "repos/$REPO/pulls" -f state=open -f base="$BASE" -f per_page=100 > /tmp/hc-pulls.json 2>/dev/null || echo '[]' > /tmp/hc-pulls.json
python3 -I - "$NOW" <<'PY'
import json, sys, datetime
now = int(sys.argv[1])
def ts(s): return int(datetime.datetime.strptime(s, "%Y-%m-%dT%H:%M:%SZ").replace(tzinfo=datetime.timezone.utc).timestamp())
commits = json.load(open('/tmp/hc-commits.json')); pulls = json.load(open('/tmp/hc-pulls.json'))
ages = [(now - ts(c['commit']['committer']['date'])) / 3600 for c in commits if isinstance(c, dict) and 'commit' in c]
last_merge_h = ages[0] if ages else None
per_hour = sum(1 for a in ages if a <= 6) / 6 if ages else 0
train = []; stale = []; draft = 0
for p in pulls:
    if p.get('draft'): draft += 1; continue
    names = {l['name'] for l in p['labels']}
    age_h = (now - ts(p['created_at'])) / 3600
    upd_h = (now - ts(p['updated_at'])) / 3600
    if 'runner-train' in names: train.append((p['number'], age_h, upd_h, p['title']))
    elif age_h > 6 and upd_h > 3: stale.append((p['number'], age_h, p['title']))
lines = []
if last_merge_h is None: verdict = "🟡 기준 브랜치 커밋을 못 읽음(gh 인증 확인)"
elif last_merge_h > 2 and train: verdict = f"🔴 열차 줄에 PR {len(train)}개가 있는데 {last_merge_h:.1f}시간째 병합이 없다 — 러너 스레드 깨우기(열차가 멈췄을 수 있음: 라벨 이벤트 놓침·토큰 만료·시험 매달림)"
elif last_merge_h > 3: verdict = f"🟡 {last_merge_h:.1f}시간째 병합 없음(줄 선 PR 은 없음) — 스레드가 일하고 있는지 list_threads 로 확인"
else: verdict = f"🟢 마지막 병합 {last_merge_h:.1f}시간 전"
lines.append(verdict)
lines.append(f"\n- 최근 6시간 기준 브랜치 커밋 시간당 {per_hour:.1f}개(열차 병합·생성 커밋 포함)")
lines.append(f"- 열린 PR {len(pulls)}개(초안 {draft}) — 열차 줄 {len(train)}, 오래 방치(6시간+·3시간 무변화) {len(stale)}")
for n, a, u, t in train: lines.append(f"  - 열차 #{n} 열린 지 {a:.1f}h·마지막 변화 {u:.1f}h 전 — {t[:60]}")
for n, a, t in stale[:10]: lines.append(f"  - 방치 #{n} {a:.1f}h — {t[:60]}")
lines.append("\n다음 조치: 🔴 면 러너 스레드에 열차 상태 확인 요청, 방치 PR 은 스레드에 라벨(runner-train) 확인·충돌 해결 요청, 병합이 있었으면 shim 숫자(던짐)를 한 줄 보고.")
print("\n".join(lines))
PY
