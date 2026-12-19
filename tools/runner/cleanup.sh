#!/usr/bin/env bash
# 러너 정리(12-19): 시험이 /tmp 에 남긴 임시 폴더로 inode 가 차고, 남은 gradle·JVM 프로세스로 메모리·프로세스 한도가 차서
# 열차가 1분 안에 죽던 일을 사람이 손대지 않고 회복하게 한다. 작업 맨 앞과 끝(always)에서, 그리고 cron 으로도 부른다.
# 사용: cleanup.sh [/tmp 폴더 나이(분, 기본 60)] [고아 java 나이(분, 기본 90 — 단계 제한시간 60분보다 길게, 살아 있는 빌드를 죽이지 않게)]. 지금 도는 작업의 것은 건드리지 않게 "나이가 찬 것"만 지운다. caddy·node·dailytown 은 건드리지 않는다(java 와 /tmp 시험 폴더만).
set -u
AGE=${1:-60}; JAVA_AGE=${2:-90}
# 1) /tmp 시험 임시 폴더(숨김 제외, 이름 목록 고정)
find /tmp -maxdepth 1 -mindepth 1 -mmin +"$AGE" \( -type d -o -type f \) \( \
  -name 'claude-*' -o -name 'hsperfdata_*' -o -name 'lt-dp*' -o -name 'FastAsyncWorldEditWorldGen*' -o -name 'o2-vanilla*' \
  -o -name 'o3-vanilla*' -o -name 'o2-define*' -o -name 'gamerule*' -o -name 'loot-bridge*' -o -name 'furnace-d3-*' \
  -o -name 'compat-scene-*' -o -name 'junit*' -o -name 'gradle-worker*' -o -name 'ForkJoinPool*' \) \
  -not -name '.*' -exec rm -rf {} + 2>/dev/null
# 2) 고아 java(부모가 1번이고 나이가 찬 것: 끊긴 gradle 이 남긴 시험 워커·데몬). 러너 에이전트(Runner.Listener)는 java 가 아니다.
#    다른 작업이 쓰는 중인 데몬을 죽이지 않게 JAVA_AGE 분을 넘긴 것만 죽인다.
ps -eo pid=,ppid=,etimes=,args= | awk -v age=$((JAVA_AGE*60)) '$2==1 && $3>age && $4 ~ /(^|\/)java$/ && ($0 ~ /Gradle|gradle/) {print $1}' | xargs -r kill 2>/dev/null
sleep 3
ps -eo pid=,ppid=,etimes=,args= | awk -v age=$((JAVA_AGE*60)) '$2==1 && $3>age && $4 ~ /(^|\/)java$/ && ($0 ~ /Gradle|gradle/) {print $1}' | xargs -r kill -9 2>/dev/null
exit 0
