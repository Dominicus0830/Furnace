#!/usr/bin/env bash
# 같은 컨테이너에 러너를 더 등록(2·3번). 사용: register-extra.sh <등록 토큰> [개수=2]
# 각 러너는 자기 작업 사본(/work/gate/repo-<번호>)과 잠금을 쓰고, Gradle 홈·빌드 캐시는 함께 쓴다(Gradle 이 동시 빌드를 잠금으로 다룬다).
set -euo pipefail
TOKEN=$1; COUNT=${2:-2}
for n in $(seq 2 $((COUNT + 1))); do
  D=/work/gate/actions-runner-$n
  if [ ! -f "$D/.runner" ]; then
    mkdir -p "$D"
    (cd /work/gate/actions-runner && tar cf - --exclude=./.runner --exclude='./.credentials*' --exclude=./_diag --exclude=./.env --exclude=./_work .) | (cd "$D" && tar xf -)
    printf 'DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1\nLANG=en_US.UTF-8\nJAVA_HOME=/opt/java/openjdk\nGATE_SLOT=%s\n' "$n" > "$D/.env"
    [ -d /work/gate/repo-$n ] || { git clone -q /work/gate/repo /work/gate/repo-$n; git -C /work/gate/repo-$n remote set-url origin https://github.com/Dominicus0830/Furnace.git; }
    (cd "$D" && export DOTNET_SYSTEM_GLOBALIZATION_INVARIANT=1 && set +u && source ./env.sh && set -u && \
      ./bin/Runner.Listener configure --unattended --url https://github.com/Dominicus0830/Furnace --token "$TOKEN" \
        --name furnace-runner-$n --labels furnace-runner --work /work/gate/_work-$n --replace)
  fi
done
bash /work/gate/start-runner.sh
