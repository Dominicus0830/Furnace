#!/usr/bin/env bash
# 러너 청소부(12-19): 시험이 /tmp 에 남긴 임시 폴더와 주인 잃은 gradle·java 프로세스를 15분마다 치운다.
# 12-19 에 /tmp 임시 폴더 9천여 개가 inode 를 다 써 러너 전체가 멈췄다. start-runner.sh 가 띄운다(하나만 돈다).
# 사용: nohup /work/gate/janitor.sh >> /work/gate/logs/janitor.log 2>&1 &
exec 5>/work/gate/state/janitor.lock; flock -n 5 || exit 0
while true; do
  IU=$(df -i / | awk 'NR==2{gsub("%","",$5); print $5}')
  AGE=60; [ "${IU:-0}" -ge 70 ] && AGE=10        # inode 가 70% 를 넘으면 10분 넘은 것까지
  N=$(find /tmp -mindepth 1 -maxdepth 1 -user "$(id -un)" -mmin +$AGE ! -name 'claude-*' ! -name 'hsperfdata_*' ! -name '.*' 2>/dev/null | wc -l)
  find /tmp -mindepth 1 -maxdepth 1 -user "$(id -un)" -mmin +$AGE ! -name 'claude-*' ! -name 'hsperfdata_*' ! -name '.*' -exec rm -rf {} + 2>/dev/null
  # 주인 잃은 시험 JVM(부모가 init) — 데몬이 죽은 뒤 남은 것
  K=0
  for p in $(pgrep -f "Gradle Test Executor|GradleWorkerMain" 2>/dev/null); do
    [ "$(ps -o ppid= -p $p 2>/dev/null | tr -d ' ')" = 1 ] && { kill $p 2>/dev/null; K=$((K+1)); }
  done
  # 대조·열차가 하나도 안 돌 때만: 2시간 넘은 gradle 데몬을 하나씩 끈다(--stop 은 다른 작업 데몬까지 죽여 쓰지 않는다)
  D=0
  if ! pgrep -f "/work/gate/(gate|train).sh" >/dev/null; then
    for p in $(pgrep -f "org.gradle.launcher.daemon.bootstrap.GradleDaemon" 2>/dev/null); do
      e=$(ps -o etimes= -p $p 2>/dev/null | tr -d ' '); [ "${e:-0}" -gt 7200 ] && { kill $p 2>/dev/null; D=$((D+1)); }
    done
  fi
  echo "$(date -u +%FT%TZ) inode ${IU}% tmp지움 $N(>${AGE}분) 고아JVM $K 데몬 $D"
  sleep 900
done
