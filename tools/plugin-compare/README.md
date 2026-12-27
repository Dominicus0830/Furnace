# 플러그인 기능 비교 (Paper ↔ Furnace)

같은 플러그인을 같은 판의 Paper 와 Furnace 에 넣고 같은 봇 스크립트(mineflayer)를 돌려, 채팅·화면·패킷으로 받은 상태·서버 로그·저장된 파일이 다른 곳을 찾는다.
"켜지지만 기능이 안 되는" 문제를 잡는 도구다. 통과·실패를 판정하지 않고 차이를 보여 주므로 `diff.txt` 를 읽고 사람이 가른다.

## 준비
- 이 가지의 판(`gradle/minecraft.properties`)과 같은 Paper jar(paperclip), `./gradlew fatJar` 로 만든 Furnace jar.
- 플러그인 jar 를 한 폴더에 모은다. 파일 이름은 시나리오의 `plugins` 와 같게(`<이름>.jar`). **공식 배포처에서만** 받고 저장소에 올리지 않는다.
- 봇 모듈: `tools/bot-test` 에서 `npm install` 하고 `BOT_MODULES` 로 그 폴더를 가리킨다.

## 실행
```bash
cd tools/plugin-compare
BOT_MODULES=../bot-test node compare.js scenarios/essentials.json \
  --paper /path/paper.jar --furnace ../../furnace-server/build/libs/furnace-server.jar \
  --plugins /path/plugins --out /tmp/cmp
```
결과는 `/tmp/cmp/<시나리오>/` 의 `diff.txt`(차이), `paper.json`·`furnace.json`(원자료), `paper.log`·`furnace.log`(서버 로그).
`--serial` 은 두 서버를 차례로 돌린다. `--furnace` 를 빼면 Paper 쪽만 돌려 `paper.json`·`paper.log` 만 남긴다(각본 점검용).
플러그인 jar 는 `python3 -I tools/compat/fetch-sample-plugins.py <폴더> 100 <판> --scenarios tools/plugin-compare/scenarios` 로 받으면 `<폴더>/by-slug` 에 각본 이름으로 놓인다. `--port`(기본 25701)와 그다음 번호를 쓴다.

## 시나리오
```json
{ "name": "essentials", "plugins": ["essentialsx", "vaultunlocked"],
  "setup": ["op Tester"], "files": { "plugins/X/config.yml": "..." },
  "steps": [ { "chat": "/spawn" }, { "console": "give Tester stick" }, { "click": { "slot": 3 } } ] }
```
단계: `chat` `console` `join` `quit` `dig` `useBlock` `useEntity`(`attack`) `useItem` `hold` `look` `click` `close` `sneak` `complete`. `wait`(ms, 기본 1500)로 기다린다. `click` 은 칸 번호나 `{"slot":0,"button":0,"mode":1}`(mode 1 = 시프트 클릭).

## 주의
- 라이브러리·바닐라 파일은 `~/.cache/furnace-plugin-compare` 를 같이 쓴다(`--cache`). Maven Central 이 429 를 주면 플러그인 어댑터가 깨져 헛 차이가 나온다. 경고가 보이면 캐시를 채우고 다시 돌린다.
- 도는 중에 Furnace jar 를 다시 만들지 않는다. 시나리오를 동시에 두 개 돌리지 않는다(포트가 겹친다).
- 기동 로그의 "moved too quickly"(Paper 만)와 worldgen 설정 오류 줄은 봇·시험 설정 때문이라 결함이 아니다.
- `register` 단계: 그 채널들을 `minecraft:register` 로 알린다(클라이언트 모드 짝 플러그인). `payload` 단계: `{"channel": "ns:name", "hex": "…"}` 를 보낸다. 받은 플러그인 메시지는 `payload` 칸에 남는다.
- `restart` 단계: `{"restart": true}` — 봇이 나가고 서버를 끈 뒤 다시 켜고 같은 이름으로 다시 접속한다(저장·불러오기 확인).
- `ping` 단계: `{"ping": true}` — 서버 목록 핑의 MOTD·인원·프로토콜을 남긴다.
- `move` 단계: `{"move": "forward", "ms": 1000}` — 봇이 그 키(이름이나 목록)를 `ms` 동안 누른다.

## 다른 버전 접속
- 봇 버전은 기본으로 이 가지의 판이고, 각본의 `version` 이나 `join` 단계의 `version` 으로 바꾼다(ViaVersion 등).
- `place` 단계는 그 블록 위에 손에 든 것을 놓는다.
