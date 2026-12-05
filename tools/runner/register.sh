#!/usr/bin/env bash
# 자체 호스팅 러너 등록·시작. 사용: register.sh <등록 토큰>  (토큰: Settings → Actions → Runners → New self-hosted runner, 1시간 유효)
# 컨테이너에 libicu 가 없다. config.sh 는 libicu 를 무조건 검사해 멈추므로 거치지 않고, 같은 일(env.sh + Runner.Listener configure)을
# 세계화 끔(invariant) 모드로 직접 한다.
set -euo pipefail
D=/work/gate/actions-runner
cd "$D"
export DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1
grep -q DOTNET_SYSTEM_GLOBALIZATION_INVARIANT .env 2>/dev/null || echo "DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1" >> .env
set +u; source ./env.sh; set -u
./bin/Runner.Listener configure --unattended --url https://github.com/Dominicus0830/Furnace --token "$1" \
  --name furnace-runner --labels furnace-runner --work /work/gate/_work --replace
bash /work/gate/start-runner.sh
