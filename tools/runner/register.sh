#!/usr/bin/env bash
# 자체 호스팅 러너 등록·시작. 사용: register.sh <등록 토큰>  (토큰: Settings → Actions → Runners → New self-hosted runner, 1시간 유효)
set -euo pipefail
D=/work/gate/actions-runner
cd "$D"
grep -q DOTNET_SYSTEM_GLOBALIZATION_INVARIANT .env 2>/dev/null || echo "DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1" >> .env
export DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1
./config.sh --unattended --url https://github.com/Dominicus0830/Furnace --token "$1" \
  --name furnace-runner --labels furnace-runner --work /work/gate/_work --replace
nohup ./run.sh >> /work/gate/logs/actions-runner.log 2>&1 &
echo "러너 시작됨 — 로그 /work/gate/logs/actions-runner.log"
