# 많은 블록 바꾸기 — 실제 서버 비교

같은 Bukkit 플러그인(`MassBench`)을 Paper 와 Furnace 에 넣고 64×16×64(65,536칸)를 놓았다 지우며 잰다. 접속자는 필요 없다.

1. `python3 functions.py <서버>/world/datapacks/mb`
2. 플러그인 묶기: `javac -cp <paper-api.jar>:<worldedit-bukkit.jar>:<adventure 등> -d out b/*.java && cp plugin.yml out/ && (cd out && jar cf ../massbench.jar .)`
3. 평지·오프라인 새 월드로 띄운다. Furnace 는 `plugins/bukkit-plugins/`, Paper 는 `plugins/` 에 넣는다. 켜지면 저절로 돌고 `MB …` 줄을 찍은 뒤 `MB END`.

- `-Dmb.only=settype,function,…` 장면 고르기: settype nophysics gettype stairs state fill function clone fillbiome weset(WorldEdit·FastAsyncWorldEdit 가 있을 때).
- `-Dmb.reps=8` 반복(앞 2번은 버린다). `call` 부른 쪽이 붙잡힌 시간, `gap` 그 뒤 가장 긴 틱 간격, `done` 마지막 칸이 바뀔 때까지(ms, 가운데값).
- `-Dmb.verify=true` 섞은 블록 6,144칸을 네 방법으로 놓고 100틱 뒤 블록 해시를 찍는다(고치기 전·뒤 비교용).
- `-Dmb.inner=60` 은 gettype 을 한 번에 60번 읽는다(너무 짧은 장면용). `-Dmb.sample=furnace-global` 은 그 스레드의 줄기를 20초 동안 2ms 마다 떠 `samples.txt` 로(JFR 이 깊은 줄기를 놓칠 때).
- `-Dmb.dump=true` 를 더하면 칸마다 상태를 `dump-<방법>.txt` 로, `-Dmb.trace=true` 는 틱마다 바뀐 칸을 `trace-<방법>.txt` 로 남긴다(Paper 와 `diff`). `-Dmb.from=1` 은 앞 방법 건너뛰기.

물 흐름·관찰자 때문에 Paper 와는 해시가 아니라 종류별 개수로 견준다. 결과: `docs/feature-parity/context-notes/2026-12-24-mass-block-changes.md`.

함수가 한 틱 안에 끝나는지와 매 틱 도는 데이터 팩 값: `python3 packs.py split|tick|cmdblock <서버>/world/datapacks/mb` 로 데이터 팩을 만들고 `-Dmb.split=900` 또는 `-Dmb.packs=400`(명령 블록은 300)으로
띄운다. `-Dmb.mobs=N` 은 주민 800×N 을 더한다. 결과: `docs/feature-parity/context-notes/2026-12-24-function-one-tick.md`.
