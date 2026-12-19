#!/usr/bin/env bash
# 등록된 러너를 모두 시작(컨테이너를 다시 띄운 뒤에도 이것만). 이미 돌고 있는 것은 건너뛴다.
export DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1
for D in /work/gate/actions-runner /work/gate/actions-runner-*; do
  [ -f "$D/.runner" ] || continue
  N=$(basename "$D")
  if pgrep -f "$D/bin/Runner.Listener run" >/dev/null; then echo "$N: 이미 돌고 있다"; continue; fi
  (cd "$D" && nohup ./run.sh >> /work/gate/logs/$N.log 2>&1 &)
  echo "$N: 시작"
done
# 청소부(/tmp 임시 폴더·주인 잃은 JVM, 15분마다) — 이미 돌면 스스로 끝난다
(nohup /work/gate/janitor.sh >> /work/gate/logs/janitor.log 2>&1 &)
sleep 5; for f in /work/gate/logs/actions-runner*.log; do echo "== $f"; tail -1 "$f"; done
