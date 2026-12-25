# Furnace · Paper · Purpur 같은 조건 비교

이 가지의 판(`gradle/minecraft.properties`)으로 세 서버(Paper·Purpur 는 그 판의 마지막 빌드, `run.py` 의 `BUILDS`. Furnace 는 지금 가지)를 한 번에 하나씩 띄워 같은 장면을 재고 표로 만든다.
표준 라이브러리 파이썬 3, JDK 21(`java`·`jcmd`), node, `taskset`(리눅스). 인터넷은 `setup` 에서만 쓴다(서버 jar·바닐라 jar 내려받기).

## 실행

```
ORG_GRADLE_PROJECT_skipOracle=true ./gradlew -PskipOracle=true :furnace-server:fatJar
cd tools/bench-compare
python3 run.py setup --work <작업 폴더> --furnace-jar ../../furnace-server/build/libs/furnace-server.jar
python3 run.py bench --work <작업 폴더>          # 전부, 3번씩. 끊겼으면 같은 명령을 다시 치면 성공한 판은 건너뛴다
python3 run.py report --work <작업 폴더>         # <작업 폴더>/report.md
```

- `--scenes a,b` 일부만, `--servers furnace,paper` 일부만, `--reps 5` 되풀이 수.
- `--server-cpus 0-3 --bot-cpus 4-5 --heap 8G`(기본). 서버와 봇은 겹치지 않는 코어에 묶는다. 다른 큰 일이 도는 기계에서는 재지 않는다
  (판마다 CPU 사용률이 10% 아래로 내려가길 기다리고, 시작 때 값을 `results.jsonl` 에 남긴다).
- 전부 3번이면 10~12시간 걸린다(추정). 그동안 CI 러너·빌드 같은 다른 일을 같은 기계에서 돌리지 않는다. 하이퍼스레딩이 있으면 `lscpu -e` 로
  서버 코어 4개가 서로 다른 물리 코어가 되게 `--server-cpus` 를 고른다.
- `--scale 0.1` 인원·개수·시간을 줄여 동작만 확인한다. 이 숫자는 결과로 쓰지 않는다.

## 같은 조건

| 항목 | 값 |
|---|---|
| Java·힙·GC | 같은 JDK, `-Xms8G -Xmx8G -XX:+UseG1GC`, 그 밖의 튜닝 없음 |
| CPU | 서버는 같은 4코어에만(`taskset`), 봇은 다른 2코어 |
| server.properties | 시드, 시야·시뮬레이션 10(시야 32 장면은 32), 압축 256, `sync-chunk-writes=false`, `max-tick-time=-1` |
| 월드 | 새 땅 장면은 같은 시드의 새 월드, 만든 땅 장면은 Paper 로 미리 만든 **같은 월드의 사본**, 블록·몹 장면은 평지 |
| 순서 | 장면마다 세 서버를 잇달아 재고, 되풀이마다 순서를 한 칸씩 돌린다 |
| 데우기 | 좀비·주민·레드스톤·호퍼·아이템·200명 장면은 차린 뒤 2분 돌리고 잰다(JIT 컴파일이 섞이지 않게). 나머지 장면은 데우지 않는다 |

Paper·Purpur 의 기본값 가운데 Furnace·바닐라에 없는 제한은 끈다: 플레이어별 청크 로드·전송 속도 제한(`-1`), `max-tnt-per-tick`(0 = 제한 없음),
접속 간격 제한(`connection-throttle -1`, 봇이 한 IP 로 들어온다), watchdog 600초, spark 끔, bStats 끔. 나머지(엔티티 활성·추적 범위, 아이템 합치기 0.5,
호퍼 8틱, 스폰 상한)는 각 서버 기본값이며 Furnace 와 Paper 의 기본값이 같다. Purpur 는 비동기 몹 스폰(pufferfish)이 기본으로 켜져 있고 그대로 둔다.

**Paper(청크 일꾼 늘림):** Paper 는 4코어에서 청크 일꾼 스레드를 1개만 쓴다. 청크 장면에는 `chunk-system.worker-threads` 를 코어 수로 늘린 Paper 를
한 칸 더 잰다(Furnace 가 기본값으로 손해 보는 Paper 만 이긴 것이 아닌지 보려고).

## 재는 것

- **클릭 반응 시간**: 봇이 0.5초마다 빈손 `use_item` 을 보내고 `block_changed_ack` 가 오기까지. 서버는 그 플레이어가 있는 곳의 틱 끝에 답하므로,
  서버 종류와 상관없이 같은 방법으로 "틱이 밀리는가"가 보인다(중앙값·느린 1%·최악).
- **서버가 말하는 틱 시간**: `/mspt` 의 5초 창 평균·최악. Furnace 는 오버월드 region 들의 값이고 Paper·Purpur 는 서버 전체 틱이라, region 이 여럿인 장면은 직접 비교하지 않는다.
- TNT 장면은 남은 개수가 15초(200틱) 넘게 그대로면 끝난다. 튕겨서 틱이 돌지 않는 땅에 떨어진 TNT 는 영원히 안 터지기 때문이다. 걸린 시간·CPU·클릭 반응은 마지막으로 개수가 바뀐 때까지만 잰다.
- 흩어져 탐험(`spread60`)은 도착할 청크를 먼저 올린 뒤 순간이동시키고, 새 자리의 시야를 다시 기다린다(300초에서 끊는다). 안 올라온 곳에 60명을 한꺼번에 보내면 Paper 주 스레드가 한 명씩 청크를 기다리며 수 분 멈춘다.
- 봇 지연(p99)이 500ms 이상인 장면은 클릭 반응을 싣지 않는다. 봇이 패킷을 푸느라 밀린 시간이 섞이기 때문이다(모래 36,864개가 그렇다).
- 채우기·복제·함수·TNT·모래 장면은 틱 시간 평균을 싣지 않는다(`/mspt` 의 5초 창에 앞뒤 한가한 틱이 섞인다). 최악 틱·걸린 시간·클릭 반응을 본다.
- CPU(1코어 = 100%), 프로세스 메모리 최고, 전체 GC 뒤 살아 있는 힙, 작업이 끝나기까지 걸린 시간.
- **틀리게 빠른 것이 아닌지**: 채운·복제한·놓은 블록 수, 남은 TNT 와 부서진 블록 수, 남은 엔티티 수, 봇이 받은 블록 변경 수, 청크 높이맵이 Paper 와 같은 비율.
- **봇이 병목이 아닌지**: 봇 프로세스 CPU 와 봇 이벤트 루프 지연(느린 1%).

## 봇

`bots.js`(minecraft-protocol, `tools/bot-test` 의 의존성)는 위치 패킷으로 직접 걷고, 실제 클라이언트처럼 **받은 청크 안으로만** 나아간다.
안 올라온 땅으로 걷는 것을 거절하는 서버가 있어 정해진 속도로 그냥 밀면 그 서버만 덜 걷게 된다(2026-11-16 비교의 한계). 대신 "걸은 거리(목표의 %)"와
"땅이 없어 멈춘 시간"이 결과에 나온다.
