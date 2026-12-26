# 장면 대조·네 갈래 비교

같은 각본을 **바닐라 서버와 Furnace** 에서 틱 단위로 돌려, 저장본과 클라이언트가 받은 패킷이 같은지 본다
(`docs/roadmap/version-upgrade-tooling-2026-12-24.md` 5장의 6번, 작업 M5).

## 준비
- JDK 21, node, 파이썬 3. `tools/bot-test` 에서 `npm install`(다른 곳에 깔았으면 `BOT_MODULES=<node_modules>`).
- Furnace jar: `./gradlew -PskipOracle=true :furnace-server:fatJar`
- 바닐라 jar 는 `--vanilla-jar` 로 주거나, 없으면 캐시 또는 Mojang 에서 받는다. jar·작업 폴더는 커밋하지 않는다.

## 실행
```bash
cd tools/scene-diff
python3 run.py run --work /tmp/scene --furnace-jar ../../furnace-server/build/libs/furnace-server.jar
python3 run.py run ... --scenes redstone,fluids       # 일부만
python3 run.py compare --work /tmp/scene              # 저장해 둔 관측만 다시 견준다
python3 test_scene_diff.py                            # 도구 자체 시험(서버 없이 몇 초)
```
- 결과는 `<작업 폴더>/report.md`, 장면별 전체 차이는 `results/<판>/<장면>/diff.tsv`. 차이가 있거나 견준 것이 없으면 종료 코드 1.
- 서버는 한 번에 하나만 띄운다. 장면 하나에 바닐라 두 번 + Furnace 한 번이며, 바닐라 관측은 각본·도구·jar 가 같으면 다시 쓴다(`--fresh` 로 무시).

## 어떻게 견주나
1. 두 서버를 같은 설정(평지, 시드 1)으로 켜고 `tick freeze` 뒤 게임 시각을 200 틱에 맞춘다. 그 뒤 세상은 각본의 `step` 만큼만 돈다.
2. `check` 마다 `save-all flush` 하고 관측을 뽑는다: 장면 영역의 블록·블록 엔티티·예약 틱·엔티티, `level.dat` 의 규칙·시각·날씨, `data/*.dat`(점수판·명령 저장소 등), 봇의 플레이어 저장본, 직전 점검 뒤 봇이 받은 패킷.
3. **바닐라를 두 번 돌려 서로 다른 값은 뺀다**(UUID, 무작위 속도 등). 내용이 흔들리는 패킷은 받은 횟수만 견준다. 뺀 열쇠 수는 보고서에 나온다.
4. Furnace 는 `config.preset=vanilla` 로 켠다(일부러 둔 Paper 식 기본값을 끈다).
5. 뜻 없는 순서(속성·점수·청크 집합·`multi_block_change` 기록)와 제자리 이동 패킷의 횟수는 줄 세워 없앤다. Paper 가 저장본에 더하는 칸처럼 늘 빼는 것은 `compare.py` 의 `DEFAULT_IGNORE` 에 까닭과 함께 적고, 뺀 개수는 보고서에 나온다.

## 네 갈래 비교
두 판(또는 두 Furnace jar)을 각각 `run` 한 작업 폴더로 견준다. 각본이 같아야 한다.
```bash
python3 run.py fourway --old /tmp/scene-old --new /tmp/scene-new --mc-old 1.21.1 --mc-new 1.21.4
```
| 옛 바닐라 → 새 바닐라 | 새 Furnace | 갈래 |
|---|---|---|
| 같음 | 새 바닐라와 다름, 옛 Furnace 와도 다름 | 이식 실수 |
| 달라짐 | 옛 Furnace 그대로 | 빠뜨림 |
| 달라짐 | 바꿨지만 새 바닐라와 다름 | 틀리게 옮김 |
| 같음 | 옛 Furnace 와 같은 차이 | 원래부터 다름 |

결과는 `<새 작업 폴더>/fourway.md`. Furnace 가 스스로 흔들리는 값(난수 씨앗·플레이어 틱 시점)을 "이식 실수"로 읽지 않게 두 쪽 다 `run --furnace-runs 2` 로 돌린다. 1.21.1 안에서는 옛·새 jar 를 따로 돌려 "내 변경이 결과를 바꿨나"를 볼 때 쓴다.

## 장면 (`scenes/*.json`)
```json
{ "about": "…", "watch": [[x1,y1,z1,x2,y2,z2], {"dim": "the_nether", "box": [...]}],
  "player": {"pos": [0.5,-60,0.5], "yaw": 0, "pitch": 30, "gamemode": "creative"},
  "setup": ["명령"], "steps": [ ... ], "ignore": [{"key": "정규식", "why": "까닭"}] }
```
- 단계: `{"cmd": "명령"}`, `{"step": 틱}`, `{"check": "이름"}`, `{"ask": "명령"}`(답 줄을 견준다), `{"bot": 동작, …}`.
- 봇 동작: `held`(slot) `look`(yaw,pitch) `use_on`(pos,face,hand,cursor) `use_item` `dig`(pos,face,finish) `swing` `sneak`(on) `command`(command) `use_entity`(type,mouse) `click`(slot,button,mode) `close` `move`(by [dx,dy,dz], on) `vehicle`(pos,yaw,pitch: 모는 탈것을 옮긴다) `input`(keys, 1.21.3 부터) `action`(name: 활강 시작 같은 동작) `release`(쓰기 놓기) `select_bundle`(1.21.3 꾸러미 고르기). 봇 이름은 `Scene` 이고 시킨 패킷만 보낸다. 아이템은 `item replace entity Scene …` 으로 쥐여 준다.
- 평지 윗면은 y=-61, 블록을 놓는 높이는 y=-60. `watch` 밖의 블록·엔티티는 보지 않는다.
- `ignore` 는 까닭(`why`)이 있어야 하고, **고칠 차이를 가리는 데 쓰지 않는다.**

## 한계
- 각본에 없는 상황은 보지 않는다. 자연 생성 몹·무작위 틱·날씨는 껐다. AI 몹의 움직임처럼 바닐라끼리도 갈리는 값은 빠진다.
- 패킷은 순서를 보지 않는다(점검 사이에 받은 것의 모음). 청크·빛 패킷은 뺐고 블록은 저장본으로 본다.
- 바닐라 두 번이 우연히 같게 나온 무작위 값은 거짓 차이가 될 수 있다. `--vanilla-runs 3` 으로 확인한다.
- `vehicles`·`projectiles` 에 남는 차이(고치지 않는다): 삼지창 피해 8.0 과 갑옷 거치대가 탈것에서 내릴 때 속도 0(Paper 동작), 빈 상자 뗏목의 빈 `Items` 목록(Paper), 예약 틱 delay 1 차이(저장 시각).
- 봇 패킷(`bot.js`)과 장면 명령은 1.21.1 과 1.21.3 에서 확인했다. 새 판에서는 봇 패킷·게임 규칙 이름(`run.py` 의 `RULES`)·장면 명령을 맞춰야 할 수 있다(1.21.11 은 게임 규칙 이름이 바뀐다 — 가정, 확인 안 함).
- 1.21.3 에서 `items`·`item_storage` 에 남는 차이(2026-12-25, 고치지 않고 보이게 둠): 자기 엔티티 메타데이터가 한 틱 안팎으로 묶이는 자리, 같은 효과를 다시 걸 때 바닐라가 한 번 더 보내는 최대 흡수 속성, 얼어 있는 세상에서 상자를 닫을 때 0명 알림이 두 번 가는 것, 통을 열 때 되돌려 보내는 블록이 열기 전 상태인 것.
