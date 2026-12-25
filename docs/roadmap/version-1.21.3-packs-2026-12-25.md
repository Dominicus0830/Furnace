# 1.21.3 작업 묶음 (2026-12-25)

1.21.1 서버를 1.21.3 으로 올리는 일을 동시에 할 수 있는 묶음으로 나눈 문서다. 절차와 도구의 배경은 `version-upgrade-tooling-2026-12-24.md` 에 있다. 뼈대(PR 1636)는 `ver/1.21.3` 가지에 들어 있고, 묶음마다 스레드 하나가 이 문서의 자기 절만 읽고 시작할 수 있게 적었다.

숫자는 2026-12-25 에 `tools/mcup/mcup.py status` 와 `cards` 로 센 것이다. 지금 값은 명령으로 다시 본다.

## 1. 지금 되어 있는 것

- 버전 값: 프로토콜 768, 데이터 판 4082, 데이터팩 57, 리소스팩 42, `v1_21_R2`. 한 곳(`gradle/minecraft.properties`)에서 나온다.
- 추출 데이터: 블록 1,084개·상태 27,318개, 아이템 1,375개, 엔티티 150종, 패킷 211종, 태그·전리품·조합법·발전 과제·월드 생성 자료가 1.21.3 것이다.
- 패킷: 번호와 형식을 1.21.3 으로 바꿨다. 1.21.3 봇이 접속해 청크와 엔티티를 받는다. 조합법 책은 아직 다시 만들지 않았다.
- 지형 정답 파일 361개를 1.21.3 바닐라에서 다시 뽑았다(`worldgen-oracle/regen.py`).
- shim 생성, 껍데기, 연결 줄이 1.21.3 서명표로 돈다. 아직 안 맞는 줄은 `TODO(1.21.3 shim)` 로 표시했다.

켤 때 남는 오류는 조합법 32개(`crafting_transmute`), 발전 과제 3개(`killed_by_arrow`), 양 전리품 표 2개다. 모두 recipe-loot 묶음의 일이다.

## 2. 공통 규칙

**가지.** `ver/1.21.3` 에서 새 가지를 따고 PR 도 `ver/1.21.3` 으로 보낸다. 기준 브랜치(1.21.1)로 보내지 않고 `runner-train` 라벨도 달지 않는다. 1.21.1 에도 있는 버그를 찾으면 기준 브랜치에 먼저 고치고 `git merge` 로 올린다. 코드에 판을 가르는 `if` 를 두지 않는다.

**할 일 찾기.** 카드에는 바닐라 코드가 들어 있어 커밋하거나 공유 폴더에 두면 안 된다. 자기 컨테이너에서 만든다.

```
tools/cloud/prepare-shim-env.sh 1.21.1 && tools/cloud/prepare-shim-env.sh 1.21.3
python3 tools/mcup/mcup.py prepare 1.21.1 && python3 tools/mcup/mcup.py prepare 1.21.3
python3 tools/mcup/mcup.py cards 1.21.3 --pack <묶음>     # 카드는 ~/.cache/furnace-vanilla-extract/cards/ 에 생긴다
python3 tools/mcup/mcup.py todo 1.21.3 --pack <묶음>      # 남은 메서드
python3 tools/mcup/mcup.py done …                         # 옮긴 줄 표시(tools/mcup/README.md)
```

`done` 은 묶음 파일(`--batch`)로 적어 둔다. 장부가 충돌하면 상대 것을 받고 묶음 파일을 다시 적용한 뒤 `mcup.py tidy` 를 돌린다.

**줄기만 하는 목록 셋.** 늘면 자동 검사가 실패한다. 셋이 모두 비기 전에는 초록이어도 1.21.3 이 끝난 것이 아니고 공개할 수 없다.

| 목록 | 뜻 |
|---|---|
| `tools/ci/known-failures/<모듈>/<묶음>.txt` | 아직 실패하는 시험. 고치면 그 줄을 지운다. 새로 실패한 시험을 여기 넣지 않는다 |
| `tools/mcup/ledger/REMAINING` | 아직 안 옮긴 메서드 수. 묶음 PR 은 이 파일을 고치지 않는다(합친 뒤 한 번에 내린다) |
| `furnace-compat-paper/src/shimspec/shell-refs-pending-1.21.3.txt` | 손 코드가 부르는데 껍데기에서 아직 던지는 멤버 |

자기 고침으로 다른 묶음 목록에 있는 시험이 통과하게 되면 그 줄도 같이 지운다(안 지우면 자동 검사가 실패한다). 장면 정답 파일은 바닐라와 견준 뒤에만 새로 쓴다.

**묶음끼리 겹치는 파일.** 고칠 Furnace 파일 761개 중 56개를 둘 이상이 건드린다. 많이 겹치는 것은 아래와 같다.

- `net/ConnectionHandler`, `block/ItemUse`, `block/ChunkLevel`, `world/World`, `world/Region`
- `entity/LivingEntity`, `entity/Mob`, `entity/Player`, `entity/MobItemUse`, `entity/Consuming`, `entity/EntityTracker`
- `ServerCore`, `block/Explosion`, `recipe/RecipeBook`, `world/poi/PoiManager`

이 파일에서는 자기 카드의 메서드만 고치고 정리·이름 바꾸기를 하지 않는다. 여러 파일이 상속하는 클래스(`Entity`, `LivingEntity`, `Mob`, 블록 상위 클래스)의 메서드 모양을 바꿔야 하면 그것만 담은 작은 PR 을 먼저 합친다.

**PR 크기.** 코드 150줄 안팎으로 자주 합친다. 며칠치를 한 번에 내면 겹치는 파일에서 충돌이 커진다.

**묶음이 끝났는지 확인하는 법(공통).**
1. `todo 1.21.3 --pack <묶음>` 이 0.
2. `tools/ci/known-failures/*/<묶음>.txt` 가 모두 없어짐.
3. 소스에서 그 묶음 이름이 붙은 `TODO(1.21.3 …)` 이 없어짐.
4. 묶음별 확인(3절)이 통과.

## 3. 묶음

차례 1 은 지금 한꺼번에 시작할 수 있다. 메서드 수는 바뀐 것과 새로 생긴 것의 합이다.

| 묶음 | 차례 | 메서드 | 고칠 Furnace 파일 | 다른 묶음과 겹침 | 먼저 끝나야 하는 것 |
|---|---|---|---|---|---|
| recipe-loot | 1 | 804 | 25 | 6 | 없음 |
| item | 1 | 744 | 64 | 29 | 없음 |
| entity | 1 | 1,046 | 95 | 28 | 없음 |
| mob | 1 | 831 | 205 | 14 | 없음(배·수레·속성은 entity 가 고친 뒤 받는다) |
| block | 1 | 848 | 215 | 20 | 없음 |
| network | 1 | 360 | 27 | 7 | 없음 |
| world | 1 | 484 | 66 | 8 | 없음 |
| command-server | 1 | 584 | 64 | 10 | 없음 |
| compat-nms | 1 | shim | shim·연결 줄 | 서버 파일은 안 고침 | 없음(뒤에 서버가 바뀐 줄을 따라간다) |
| compat-api | 1 | Bukkit·Craft | `org.bukkit` 쪽 | compat-nms 와 표 파일 | 없음 |
| experimental | 2 | 222 | 새 파일 | `entity`, `block`, `world` | entity, block, world |
| 마지막 확인 | 3 | | | | 위 전부 |

스레드 수를 줄이려면 network 와 command-server 를 한 스레드에, compat-nms 와 compat-api 를 한 스레드에 묶는 것이 겹침이 가장 적다. entity 와 mob 은 묶지 않는다(둘 다 크다).

### recipe-loot — 조합법, 전리품, 발전 과제
- **범위:** `crafting_transmute` 직렬화기, 조합법 표시(`RecipeDisplay`, `SlotDisplay`), 조합법 책 패킷(추가·삭제·설정, 유령 조합법, `update_recipes`), 재료 목록 계산, 조합법을 이름 순서로 다루는 것, 발전 과제 `killed_by_arrow` 의 `fired_from_weapon`, 전리품 조건에서 배가 빠지고 양·연어가 더해진 것, 인챈트 효과 이름 `change_item_damage`.
- **주로 바뀌는 곳:** `recipe`, `loot`, `advancement`, `menu/ServerPlaceRecipe`.
- **확인:** 켤 때 조합법·발전 과제·전리품 오류가 0줄. 1.21.3 클라이언트로 조합법 책을 열어 놓기(유령 조합법 포함). 전리품 정답 파일(`loot/*.txt`)을 1.21.3 것으로 다시 뽑아 비교.

### item — 아이템, 구성 요소, 창
- **범위:** 먹기·마시기가 구성 요소로 바뀐 것(`consumable`, `use_remainder`, `use_cooldown`, `death_protection`), 입기·고치기(`equippable`, `repairable`), 묶음별 재사용 대기, 상호작용 결과의 새 모양, 꾸러미에서 고른 칸, 상자 잠금이 아이템 조건으로 바뀐 것, 갑옷 재료와 염소 뿔이 데이터가 된 것, 창 클래스 변경.
- **주로 바뀌는 곳:** `item`, `menu`, `block/ItemUse`, `entity/Consuming`, `entity/MobItemUse`.
- **확인:** 음식·물약·방패·겉날개·불사의 토템·꾸러미를 1.21.3 봇으로 쓰는 시험. 잠근 상자를 저장하고 다시 열기. 아이템 저장본을 바닐라와 견주기(`tools/scene-diff`).
- **알릴 것:** 상호작용 결과의 모양이 정해지면 compat-nms 에 알린다(shim 멤버 228개가 여기에 달렸다).

### entity — 엔티티 공통, 플레이어, 탈것
- **범위:** `Entity`·`LivingEntity`·`ServerPlayer`·`Player` 변경, 순간이동(속도와 상대값), 입력 패킷의 동작, 배와 뗏목이 나무마다 다른 종류가 된 것, 광산 수레(예전 움직임을 따로 뗀 것), 효과, 피해, 새 속성과 기본값, 투사체.
- **주로 바뀌는 곳:** `entity` 의 몹이 아닌 파일, `effect`.
- **확인:** 배·수레 장면과 순간이동을 바닐라와 견주기. `DefaultAttributesParityTest`. 1.21.1 월드의 배가 1.21.3 에서 알맞은 종류로 열리는지.
- **알릴 것:** `Entity`·`LivingEntity` 의 메서드 모양을 먼저 바꿔 합치고 mob 에 알린다.

### mob — 몹과 인공지능
- **범위:** `entity/ai`, 동물, 몬스터, 주민, 습격, 엔더 드래곤. 연어 크기, 아기 돌고래·오징어, 몹 바꾸기(`ConversionParams`), 유혹 거리 속성, 스폰 위치 규칙.
- **주로 바뀌는 곳:** `entity`, `entity/ai/*`, `entity/spawn`, `world/raid`.
- **확인:** 난수 호출 순서까지 옮겼는지 몹 장면을 바닐라와 견주기. 몹 시험 전부.

### block — 블록과 월드의 블록 쪽
- **범위:** 이웃 갱신이 방향을 함께 받는 것(`Orientation`), 폭발을 다시 짠 것과 폭발 패킷, 물·용암 흐름, 블록 엔티티(화로 등), 디스펜서, 블록 상위 클래스의 모양 변경.
- **주로 바뀌는 곳:** `block/types`, `block`, `block/entity`, `world/World`·`Region` 의 블록 쪽.
- **확인:** 레드스톤·유체·폭발 장면을 바닐라와 견주기. 구역 정답 파일(`n2b/section-oracle`, `section-ticking-golden`)을 1.21.3 것으로 다시 뽑기.
- **알릴 것:** 블록 상위 클래스의 모양을 먼저 바꿔 합치고 experimental 에 알린다.

### network — 접속과 패킷 코덱
- **범위:** 접속 처리기, 이동 패킷, 틱 끝 패킷과 이동량 기록, 글자 거르기 서버, 글 구성 요소(선택자·점수), 관리자·차단 목록. 플러그인용 패킷 API 에서 아직 못 쓰는 종류(폭발, 조합법, 손에 든 칸, 되살아남의 해수면 높이, 입력).
- **주로 바뀌는 곳:** `net/ConnectionHandler`, `net/io`, `net/protocol`, `furnace-api` 의 패킷 표.
- **확인:** 패킷 바이트를 바닐라와 견주는 시험. 1.21.3 봇의 접속·이동·죽음·되살아남.

### world — 청크, 지형, 저장
- **범위:** 청크 저장 코드가 바뀐 것(`SerializableChunkData`), 높이 상한이 하나 줄어 세는 것, 빛, 관심 지점, 지도, 차원 자료 저장, 구조물 틀, 바이옴의 동굴 파기 목록, 새 지형지물 모양, 포털 찾기.
- **주로 바뀌는 곳:** `world`, `world/gen`, `world/anvil`, `light`, `world/poi`.
- **확인:** `FeatureSpillParityTest`(벚나무 숲 158칸, 큰 참나무 1칸이 지금 다르다), `DatapackWorldgenTest`, 저장본 견주기, 1.21.1 월드 열기(`tools/datafix/compare`). 옛 저장본 정답(`storage/vanilla-*`)을 1.21.3 것으로 다시 뽑기.

### command-server — 명령, 데이터팩, 서버
- **범위:** 레지스트리와 태그 읽기, 데이터팩 다시 읽기, 명령 분석기 변경(`/advancement`, `/schedule` 문구 등), 색 도우미, 서버 틱 바깥 코드, 묶음에 안 든 나머지.
- **주로 바뀌는 곳:** `command/builtin`, `data`, `ServerCore`, `ServerReload`.
- **확인:** 명령 시험, `/reload`, 데이터팩 시험, 명령 나무를 바닐라와 견주기.

### compat-nms — Mojang 이름 shim
- **범위:** 상호작용 결과(228개), 구성 요소 람다(145), 스폰 위치(77), 블록 묶음(72) 순으로 막힌 뿌리 풀기. `Registry`·`RegistryAccess`·`HolderLookup`·`LevelHeightAccessor` 를 1.21.3 모양으로 바꾸기(100개 가까운 파일이 옛 이름을 쓴다). 배·뗏목과 입자 표, 새 블록 엔티티. `*.spec`·`.ports`·`.links` 의 `TODO(1.21.3 shim)` 없애기.
- **주로 바뀌는 곳:** `furnace-compat-paper/src/shims`, `src/shimspec`, `compat/nms`.
- **먼저 할 것:** `Registry` 쪽 모양 바꾸기. 나머지가 여기에 기대므로 한 PR 로 먼저 합친다.
- **확인:** `shimLockCheck`, `:vanilla-extract:signatureGate`, `fullShellsTest`, `vanillaDiffTest`, `shell-refs-pending-1.21.3.txt` 가 비는 것, SHIM 진행률이 1.21.1 과 같은 수준.
- **주의:** 생성기 몸통(`PortSpec`, `PortGen` 등)은 이 스레드만 고친다.

### compat-api — Bukkit·Paper API 와 Craft 클래스
- **범위:** Paper 1.21.3 에서 더해진 API(배 종류, 입력, 새 아이템 메타, 묶음별 재사용 대기 등), 새 Craft 클래스, `CraftArt`·`CraftFluid`·`CraftAttribute`, 1.21.1 내용 그대로인 표(`craft-*`, `identity/*`, `n2b/block-state-properties`, `material-oracle`)를 1.21.3 것으로 다시 뽑기.
- **주로 바뀌는 곳:** `furnace-compat-paper` 의 `org/bukkit`, `org/bukkit/craftbukkit`, 시험 자료.
- **확인:** `craftLockCheck`, `CraftLiveMethodsTest`, 표본 플러그인 켜 보기.
- **주의:** `tools/compat/gen-bukkit-*.py` 를 그대로 다시 돌리지 않는다. 뒤에 손으로 넣은 내용(예: `Material` 의 옛 상수 463개)이 생성기에 없어 지워진다. 생성기에 먼저 옮기고 돌린다. 1.21.3 에서 enum 이 인터페이스로 바뀐 형식도 있으니 Paper 1.21.3 API 와 견준다.

### experimental — 데이터팩으로 켜는 실험 기능 (차례 2)
- **범위:** 창백한 정원(크리킹, 크리킹 심장, 매달린 이끼, 이끼 양탄자, 창백한 참나무), 새 광산 수레 움직임, 새 레드스톤 신호.
- **주로 바뀌는 곳:** 거의 새 파일이다. 켜고 끄는 자리만 entity·block·world 의 파일에 있다.
- **확인:** 실험 데이터팩을 켠 월드로 장면을 바닐라와 견주기. 끈 월드는 결과가 그대로인 것.

### 마지막 확인 (차례 3)
세 목록이 비었는지, 네 갈래 비교(1.21.1·1.21.3 × 바닐라·Furnace), 플러그인 100개 켜기, 성능을 1.21.1 과 견주기, `mcup.py advance 1.21.3`, 공개 순서(`docs/ops/release.md`).

## 4. 러너가 필요한 일

클라우드에서 바닐라와 Paper jar 를 받을 수 있어 묶음 작업에는 러너가 필요 없다. 러너가 필요한 것은 둘이다.

- 마지막 확인의 성능 비교와 플러그인 100개 시험.
- 러너의 자동 검사(`tools/runner/gate.sh`, `train.sh`)를 `ver/1.21.3` PR 에도 쓰려면 스크립트에 적힌 1.21.1 표 경로와 기준 브랜치를 판에 맞춰 고르게 바꿔야 한다. 그 전까지 `ver/1.21.3` PR 은 GitHub 자동 검사로만 확인하고 합친다.

## 5. 아직 1.21.1 내용인 시험 자료

이름은 1.21.3 이지만 내용은 1.21.1 바닐라에서 뽑은 것이다. 통과해도 1.21.3 과 같다는 증거가 아니므로 맡은 묶음이 다시 뽑는다.

| 자료 | 맡을 묶음 |
|---|---|
| 서버 `loot/{blocks,chests,entities}.txt` | recipe-loot |
| 서버 `storage/vanilla-chunk*`, `vanilla-level.dat` | world |
| 서버 `vanilla/section-ticking-golden.txt`, `n2b/section-oracle` | block |
| 서버 `snbt/vanilla-tagparser` | command-server |
| `furnace-api` `text/vanilla-golden.tsv` | network |
| 호환 `craft-*`, `identity/*`, `n2b/block-state-properties`, `material-oracle` | compat-api |
| spigot 이름표, paper-members, driven-player 표, `kind-menus`·`kind-classes` | compat-nms |
