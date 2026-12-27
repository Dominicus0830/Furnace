# 1.20.1 작업 묶음 (2026-12-26)

1.21.1 서버를 1.20.1 로 바꾸는 일을 동시에 할 수 있게 나눈 문서다. 묶음마다 스레드 하나가 1·2절과 자기 절만 읽고 시작한다. 까닭과 숫자의 배경은 `version-1.20.1-plan-2026-12-26.md` 에 있다.

## 1. 지금 되어 있는 것

- 뼈대 가지는 `claude/project-thread-tgyx5i-base` 다. 서버 본체가 컴파일되고, 켜면 평지와 보통 월드를 만들고 저장하며 멈춘다. 뼈대가 `ver/1.20.1` 에 합쳐지면 그쪽이 기준이다.
- 버전 값(프로토콜 763, 데이터 판 3465, 데이터팩 15, `v1_20_R1`)과 바닐라 표(블록·상태·모양·아이템·엔티티·레지스트리·태그)가 1.20.1 것이다. 표는 `./gradlew -PskipOracle=true :vanilla-extract:run -Pmc=1.20.1 -Pmode=install -Ptools=<이름>` 으로 다시 뽑는다.
- 데이터 팩 폴더는 옛 복수형 이름으로 읽는다(`recipes`, `loot_tables`, `advancements`, `functions`, `structures`, `predicates`, `item_modifiers`, `tags/blocks`·`items`·`entity_types`·`fluids`·`game_events`).
- 상태 효과 번호는 1부터 33까지다. `ItemContext.id`·`name` 이 이 번호를 그대로 쓰므로 1을 더하거나 빼지 않는다.
- 1.20.1 에 없는 엔티티 여섯, 늑대 무늬, TNT 블록 상태, 표시 엔티티의 이동 보간을 뺐다. 플러그인 API 에 남은 자리는 "이 판에서는 안 됨"(`UnsupportedOperationException`)으로 답한다.
- **아직 아닌 것:** 조합법·전리품·발전 과제는 거의 다 읽기에 실패한다. 접속은 안 된다. 시험은 1.21.1 정답을 들고 있다. 호환 계층은 컴파일되지 않는다.

## 2. 공통 규칙

- **가지.** 뼈대 가지에서 새 가지를 딴다. PR 은 `ver/1.20.1` 로 보내고(뼈대가 합쳐진 뒤), `runner-train` 라벨은 달지 않는다. 자동 검사가 초록이면 스스로 병합한다(merge, squash 금지). 그 전에는 자기 가지에 푸시해 두고 뼈대 가지를 가끔 합친다.
- **거꾸로 가는 일이다.** 1.20.1 에 없는 것은 끄지 말고 지운다. 판을 가르는 `if` 는 두지 않는다. 옛 동작은 1.20.1 바닐라 바이트코드를 읽고 옮기며, 난수 호출 순서까지 맞춘다. 기억으로 쓰지 않는다.
- **준비.** 카드와 서명표에는 바닐라 코드가 있으니 커밋하거나 공유 폴더에 두지 않는다.

```
python3 tools/mcup/mcup.py prepare 1.21.1 && python3 tools/mcup/mcup.py prepare 1.20.1
python3 tools/mcup/mcup.py cards 1.20.1 --pack <묶음>
python3 tools/mcup/mcup.py todo 1.20.1 --pack <묶음>
```

- `todo` 의 수에는 서버가 안 쓰는 메서드와 1.21 에만 있던 메서드가 많다. 이미 없는 것은 `해당없음` 으로 적는다. 이식 장부(`tools/mcup/ledger`)는 묶음 끝에 한 번에 적는다. 도중에는 코드가 먼저다.
- **겹치는 파일.** `net/ConnectionHandler`, `block/ItemUse`, `block/ChunkLevel`, `world/Region`, `entity/{Entity,LivingEntity,Mob,Player}`, `ServerCore` 는 둘 이상이 건드린다. 자기 메서드만 고치고 정리·이름 바꾸기·들여쓰기 고치기를 하지 않는다. 여러 파일이 상속하는 메서드의 모양을 바꿔야 하면 그것만 담은 작은 커밋을 먼저 합친다.
- **시험.** 자기 영역의 시험을 1.20.1 정답으로 바꾼다. 1.20.1 에 없는 기능의 시험은 지운다(건너뛰기 표시 금지). 정답 숫자를 서버 출력에서 베끼지 않는다. 바닐라에서 뽑는다.
- 커밋 전에는 바꾼 영역만 `--tests` 로 돌린다.
- 1.21.1 에도 있는 버그를 찾으면 고치지 말고 뼈대 스레드에 알린다.

### 다른 스레드가 이미 맡은 것 (손대지 않는다)

| 스레드 | 맡은 곳 |
|---|---|
| 아이템 저장 → item | `entity/ItemStack`, `item/**`, 아이템 추출기, `furnace-api` 의 `ItemStack`. 구성 요소를 없애고 안쪽 값이 NBT 가 된다 |
| 패킷과 접속 → network | `net/**`, `plugin/packet/**`, `furnace-api` 의 `packet/**`, 설정 단계 |
| 내부 이름 → compat-nms | `furnace-compat-paper`(Bukkit API 쪽은 compat-api), `prepare-shim-env.sh` |
| 지형 정답 → world | `worldgen-oracle`, `world/gen/**`, `world/anvil`, `datafix` |
| 뼈대 | 버전 값, 추출기(아이템·패킷 밖), 시험 컴파일, 실패 목록, CI, 봇 접속 |

아이템 구성 요소(`components`)를 읽는 자리는 아이템 저장 스레드가 타입이 맞을 만큼 바꾼다. 새 코드에서 구성 요소를 쓰지 않는다.

## 3. 묶음

여섯 묶음은 지금 한꺼번에 시작할 수 있다. item(인챈트 포함)은 아이템 저장이 합쳐진 뒤에 연다.

| 묶음 | 고침·새로 / 사라짐 | 난이도(모델) | 기다릴 것 |
|---|---|---|---|
| block | 1,108 / 1,128 | 보통(Sonnet 5.6 high) | 없음 |
| mob | 1,045 / 470 | 어려움(Opus 5.6 high) | 없음 |
| entity | 731 / 542 | 어려움(Opus 5.6 high) | 없음 |
| recipe-loot | 1,752 / 1,239 | 보통, 양이 많음(Sonnet 5.6 high) | 결과 아이템의 NBT 만 아이템 저장 |
| command-server | 1,234 / 1,436 | 보통(Sonnet 5.6 high) | 아이템 인자만 아이템 저장 |
| compat-api | 멤버 715 / 8,273 | 보통, 양이 많음(Sonnet 5.6 medium) | 컴파일은 내부 이름 스레드의 커밋 |

### block: 블록, 블록 엔티티, 폭발
- **지울 것:** 제작기, 시련 생성기, 금고, 무거운 코어, 구리 전구·문·쇠창살·조각된 구리, 응회암 변형, 1.21 블록 태그를 쓰는 갈래. `block-kinds.txt`(추출기)에 1.20.1 블록 종류 1,003개의 바닐라 클래스가 있다.
- **바꿀 것:** 블록 쓰기가 `use` 하나인 옛 모양(아이템으로 쓰기와 빈손 쓰기가 나뉘기 전), 폭발(바람 폭발과 블록 건드리기 없음), 블록 엔티티의 저장 이름(깃발 `Patterns`, 머리 `SkullOwner`, 벌집 `Bees`, 양조대·화로·신호기 등), 디스펜서 동작, 이름 붙는 블록 엔티티.
- **주로 바뀌는 곳:** `block/**`, `block/entity/**`, `menu` 의 블록 창 열기.
- **확인:** 블록 시험, 레드스톤·유체·폭발 장면을 바닐라 1.20.1 과 견주기(`tools/scene-diff`), 바닐라 1.20.1 이 저장한 블록 엔티티 읽고 다시 쓰기.
- **하지 말 것:** `world/gen/**` 의 블록 놓기, 엔티티의 블록 밟기 쪽(entity).

### mob: 몹과 인공지능
- **지울 것:** 늑대 갑옷과 1.21 의 반려동물 따라오기 규칙, 브리즈·아르마딜로가 남긴 기억·감지기·활동, 1.21 스폰 규칙.
- **바꿀 것:** `finalizeSpawn` 의 옛 인자와 난수 순서, 길 찾기(문맥 객체가 생기기 전의 `BlockPathTypes`·`WalkNodeEvaluator`), 끈, 짝짓기, 주민 거래와 습격, 아기 크기, 몹 장비 확률.
- **주로 바뀌는 곳:** `entity/ai/**`, 동물·몬스터·주민 파일, `entity/spawn`, `trade`, `world/raid`.
- **확인:** 몹 장면을 바닐라 1.20.1 과 견주기(난수 순서 포함), 몹 시험.
- **하지 말 것:** `Entity`·`LivingEntity`·속성(entity 가 먼저 고친다), 엔티티 데이터 번호표.

### entity: 엔티티 공통, 플레이어, 효과, 속성, 탈것
- **지울 것:** 1.20.1 에 없는 속성 19개(크기, 중력, 계단 높이, 닿는 거리, 안전 낙하 거리 등)와 상태 효과 6개, 바람 폭발의 낙하 기억, 무게 있는 공격(철퇴).
- **바꿀 것:** 위 속성이 하던 일은 1.20.1 의 상수와 옛 메서드로 돌린다. 말의 점프 속성은 `horse.jump_strength` 다. 속성 수정자는 이름이 아니라 UUID 로 구별한다. 탈것 자리는 붙는 점이 아니라 `getPassengersRidingOffset`·`getMyRidingOffset` 규칙이다(종류별 값은 `type_props` 표에 있지만 보트·말처럼 상태에 따라 달라지는 것은 코드로 옮긴다). 포털 시간, 넉백, 휩쓸기, 허기, 효과 저장(번호로 적는 `Id`), 엔티티 저장 이름.
- **주로 바뀌는 곳:** `entity` 의 몹이 아닌 파일, `effect`.
- **먼저 할 것:** `Entity`·`LivingEntity` 의 메서드 모양과 속성 목록. 합친 뒤 mob 에 알린다.
- **확인:** `DefaultAttributesParityTest`, 탈것·낙하·전투 장면을 바닐라와 견주기, 바닐라 1.20.1 의 플레이어 저장본 읽고 다시 쓰기.
- **하지 말 것:** `net/**`(패킷에 싣는 모양은 network 가 정한다).

### recipe-loot: 조합법, 전리품, 발전 과제
- **바꿀 것:** 조합법 결과의 옛 꼴(`{"item", "count"}` 와 글자 하나), 전리품 함수 `copy_nbt`·`looting_enchant`·`set_nbt` 등과 1.21 에만 있는 함수·조건 지우기, 조건의 아이템·엔티티 견주기(`nbt`, `enchantments`), 통에 담는 숫자 뽑기, 발전 과제 그림(`{"item", "nbt"}`)과 발동 조건의 옛 필드, 조합법 책.
- **주로 바뀌는 곳:** `recipe`, `loot`, `advancement`, `menu/ServerPlaceRecipe`.
- **확인:** 켤 때 조합법·전리품·발전 과제 오류 0줄(지금 약 1,350줄), 전리품 정답(`loot/*.txt`)을 1.20.1 에서 다시 뽑아 견주기.
- **하지 말 것:** 약탈·행운이 걸린 아이템을 읽는 법은 아이템 저장 스레드의 도우미를 쓴다.

### command-server: 명령, 데이터팩, 레지스트리, 서버
- **지울 것:** `/tick`, `/random`, `/transfer` 와 그 밖에 1.20.1 명령 나무에 없는 마디 108개, 함수 매크로, 데이터팩 겹(overlay)과 `supported_formats`, 점수판 숫자 형식, 1.20.2 이후의 `server.properties` 항목. 플러그인이나 운영자가 쓰던 Furnace 자체 기능이 여기에 기대면 지우기 전에 뼈대 스레드에 묻는다.
- **바꿀 것:** `/return`, `/scoreboard`, `/execute`, 아이템·블록 인자의 NBT 문법(`diamond{...}`), 게임 규칙 목록, 인챈트가 데이터가 아닌 것, 글을 JSON 으로 읽고 쓰는 명령 인자.
- **주로 바뀌는 곳:** `command/**`, `function`, `data`, `scores`, `config/ServerProperties`, `ServerCore`.
- **확인:** `VanillaCommandTreeTest` 를 1.20.1 나무로, `/reload`, 데이터팩 시험.

### compat-api: Bukkit·Paper API
- **할 일:** `furnace-compat-paper` 의 `org.bukkit`·`io.papermc`·`com.destroystokyo` 를 Paper 1.20.1 API 와 똑같게 한다. 1.20.1 에 없는 클래스와 멤버는 실제로 지운다(플러그인이 이름으로 기능을 확인한다). 1.20.1 에만 있는 715개는 동작까지 넣는다. `Material`, `Attribute`, `Particle`, `PotionEffectType`, `Enchantment` 의 옛 이름과 enum 꼴을 지킨다.
- **확인:** Paper 1.20.1 API jar 와 견줘 빈칸·남는 것 0, `craftLockCheck`.
- **하지 말 것:** `tools/compat/gen-bukkit-*.py` 를 그대로 돌리기(손으로 넣은 내용이 지워진다). `compat/nms` 와 생성기 몸통, 서버 파일.
- **나누는 선:** Craft 클래스 가운데 Mojang 이름을 인자로 받는 것은 compat-nms, 나머지는 compat-api 다.

### item(인챈트 포함), network, world, compat-nms
먼저 연 네 스레드가 앞 일을 끝낸 뒤 이어서 한다. 범위는 계획 문서 5절의 표를 따른다. 코드에 박힌 인챈트 39종은 item 이다.

### 이름만 1.20.1 이고 내용은 아직 1.21.1 인 시험 자료
이 자료로 통과한 시험은 1.20.1 과 같다는 증거가 아니다. 맡은 묶음이 바닐라 1.20.1 에서 다시 뽑는다.

| 자료 | 묶음 |
|---|---|
| `furnace-server/src/test/resources/worldgen/fixtures/1.20.1/` | world |
| `storage/1.20.1/`(청크 둘, `level.dat`) | world |
| `loot/1.20.1/`(상자, 블록, 엔티티) | recipe-loot |
| `snbt/vanilla-tagparser-1.20.1.tsv` | command-server |
| `furnace-api/src/test/resources/text/1.20.1/vanilla-golden.tsv` | network |
| `furnace-compat-paper/src/test/resources/n2b/1.20.1/` 의 `material-oracle`·`block-state-properties` | compat-api |
| `identity/1.20.1/`(서버와 호환 모듈, 우리 서버의 옛 결과를 굳힌 것) | 그 장면을 바꾼 묶음 |

건너뛰는 시험도 증거가 아니다. `DynamicRegistriesTest` 넷은 데이터 팩 인챈트(1.21 부터)를 보는 시험이라 1.20.1 에서 늘 건너뛴다(item 묶음이 지우거나 바꾼다).

추출기로 이미 1.20.1 에서 뽑은 것: `entity_data/defaults`, `collision/context-shapes`, `n2b` 의 `section-oracle`·`rawwrite-oracle`·`palette-oracle`, `vanilla/section-ticking-golden`, `commands/vanilla-commands`.

### 마지막 확인
목록이 비었는지, 위 자료를 모두 다시 뽑았는지, 바닐라 1.20.1 과 장면·지형 견주기, 플러그인 100개, 성능, 공개 순서. 러너가 필요하다.

그 뒤 공개 전에 보안 점검과 복사 버그 점검을 한다(계획 문서 5.1). 두 점검은 묶음이 모두 병합된 커밋 하나로 시작한다.
