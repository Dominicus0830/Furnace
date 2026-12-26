# 1.21.4 작업 묶음 (2026-12-26)

1.21.3 서버를 1.21.4 로 올리는 일을 동시에 할 수 있는 묶음으로 나눈 문서다. 뼈대는 `ver/1.21.4` 가지에 있고, 묶음마다 스레드 하나가 이 문서의 2절과 자기 절만 읽고 시작할 수 있게 적었다. 도구 배경은 `version-upgrade-tooling-2026-12-24.md`, 앞 판의 문서는 `version-1.21.3-packs-2026-12-25.md` 다.

숫자는 2026-12-26 에 `mcup.py status` 로 센 것이다. 지금 값은 명령으로 다시 본다.

## 1. 지금 되어 있는 것

- 버전 값: 프로토콜 769, 데이터 판 4189, 데이터팩 61, 리소스팩 46, `v1_21_R3`. 서버 jar·대응표·Paper jar 의 해시까지 `tools/ci/version-values.tsv` 에 있고, 옛 판 값이 남으면 검사가 떨어진다.
- 추출 데이터(블록·아이템·엔티티·패킷·태그·전리품·조합법·월드 생성)가 1.21.4 것이다. 명령 나무와 지형 정답 361개도 1.21.4 에서 다시 뽑았다.
- 접속 때 보내는 레지스트리 내용을 바닐라 1.21.4 서버와 견줘 같음을 확인했다(채팅 종류에 Paper 의 `paper:raw` 하나가 더 있다).
- 1.21.4 봇이 접속해 걷고, 아이템을 주고받고, 새 블록을 놓고, 죽고 되살아난다.
- 창백한 정원이 실험 기능에서 정식이 됐다. 크리킹, 크리킹 심장, 눈꽃, 송진 덩어리를 옮겼고 `custom_model_data` 가 새 꼴이다. 가운데 클릭은 서버가 처리하고, 블록과 엔티티 102가지를 바닐라 서버와 견줬다(화로의 저장 이름과 마법 부여대의 이름만 다르다).
- shim 잠금, 전체 껍데기, 첫 기동 껍데기가 Paper 1.21.4(빌드 232) 표로 만들어진다. 손 코드가 부르는데 던지는 멤버는 없다.

## 2. 공통 규칙

`version-1.21.3-packs-2026-12-25.md` 2절과 같다. 판 이름만 1.21.4 로 읽는다. 꼭 지킬 것만 다시 적는다.

- `ver/1.21.4` 에서 가지를 따고 PR 도 `ver/1.21.4` 로 보낸다. `runner-train` 라벨은 달지 않는다. 자동 검사가 초록이면 스스로 병합한다(merge, squash 금지).
- 1.21.3 이나 1.21.1 에도 있는 버그는 가장 오래된 판에 고친다. 위로 올리는 일은 뼈대 스레드가 한다.
- 준비는 네 줄이다. 카드와 할 일 목록에는 바닐라 코드가 있으니 커밋하거나 공유 폴더에 두지 않는다.

```
tools/cloud/prepare-shim-env.sh 1.21.3 && tools/cloud/prepare-shim-env.sh 1.21.4
python3 tools/mcup/mcup.py prepare 1.21.3 && python3 tools/mcup/mcup.py prepare 1.21.4
python3 tools/mcup/mcup.py cards 1.21.4 --pack <묶음>
python3 tools/mcup/mcup.py todo 1.21.4 --pack <묶음>
```

- `mcup.py` 는 `python3 -I` 로 돌리면 옆 모듈을 못 찾는다. `-I` 없이 돌린다.
- 줄기만 하는 목록은 `tools/ci/known-failures/<모듈>/<묶음>.txt` 와 `tools/mcup/ledger/REMAINING` 이다. 자기 고침으로 다른 묶음의 시험이 통과하면 그 줄도 지운다. `REMAINING` 은 뼈대 스레드가 내린다.
- 서명 관문의 기준선(`shim-signature-baseline.txt`)에서 이유가 "1.21.4 에서 바닐라·Paper 모양이 바뀜" 인 33줄도 호환 묶음의 할 일이다. 고치면 그 줄을 지운다.
- 카드에는 클라이언트에서만 쓰는 메서드도 섞여 있다. 서버가 안 부르면 `해당없음` 으로 적고 까닭을 남긴다.
- 끝난 것으로 보는 기준: `todo --pack <묶음>` 이 0, 자기 이름의 known-failures 파일이 모두 없어짐, 아래 묶음별 확인이 통과.

## 3. 묶음

다섯 묶음 모두 지금 한꺼번에 시작할 수 있다. 먼저 끝나야 하는 묶음은 없다. 1.21.3 때보다 훨씬 작아서(남은 메서드 528개, 1.21.3 은 5,923개) 나무처럼 기대는 관계를 만들지 않았다.

| 묶음 | 남은 메서드 | 어려운 정도 | 겹치는 파일 |
|---|---|---|---|
| block | 111 | 보통 | `world/Region`(item·entity 도 조금) |
| item | 131 | 보통 | `block/ItemUse`, `entity/PlayerInventory`(entity) |
| entity | 173 | 조금 어려움(움직임·난수 순서) | `entity/Player`, `net/ConnectionHandler`(network) |
| network | 113 | 보통 | `net/ConnectionHandler`(entity), `ServerCore` |
| compat | 시험과 API 목록 | 조금 어려움(양이 많음) | 서버 파일은 고치지 않는다 |

### block: 블록, 블록 엔티티, 청크, 지형
- **범위:** 여러 면에 붙는 블록의 바탕이 바뀐 것(`MultifaceBlock`, `GlowLichenBlock`, `SculkVeinBlock`, 송진 덩어리)과 그 모양, 화로의 시간 저장 이름(`AbstractFurnaceBlockEntity`: `lit_time_remaining`, `cooking_time_spent`, `cooking_total_time`, `lit_total_time`. 옛 이름의 월드도 읽어야 한다), `Rotation`, 셜커 상자, 화분, 벌집, 스펀지, 시련 생성기, 이름 붙인 마법 부여대(블록 엔티티가 이름을 잃는다. 1.21.1 부터 있던 버그라 그쪽에 먼저 고친다), `ServerExplosion`, `ServerLevel.sendParticles`, 잎 입자.
- **확인:** `BlockShapes` 를 바닐라 모양과 견주기, 화로가 든 1.21.3 월드 열기, 폭발·레드스톤 장면.

### item: 아이템, 창, 조합법, 전리품
- **범위:** 꾸러미, 쇠뇌, 스폰 알(색이 없어짐), 던지는 아이템, `ItemStack`, 물약 내용의 색, 재료 계산(`StackedContents`, `PlacementInfo`, `ServerPlaceRecipe`), `RecipeManager`, 전리품 함수 `set_custom_model_data` 의 새 꼴(지금 옛 정수 꼴이다: `LootFunction`), 관리자만 놓을 수 있는 블록 데이터의 경고 문구, 물들이기 섞기, 돌 절단기.
- **확인:** 조합법 책으로 채우기, 꾸러미와 쇠뇌를 봇으로 쓰기, 전리품 정답 파일을 1.21.4 것으로 다시 뽑아 견주기.

### entity: 엔티티, 플레이어, 몹
- **범위:** `Entity`(블록에 닿았는지 보기, 끈, 저장 이름), `LivingEntity`(보이는지·쳐다보는지, 때린 사람 찾기), `Mob`(좋아하는 무기, 장비 견주기), `ServerPlayer`·`Player`(낙하, 점수), 화살, TNT 수레, `Inventory`, 연어 크기, 양·벌·토끼·셜커·버섯소, 주민의 자리 찾기, 문 열기 목표, `AttributeMap.resetBaseValue`.
- **확인:** 몹 장면을 바닐라와 견주기(난수 순서 포함), 1.21.3 월드의 연어와 끈 묶은 몹이 그대로 열리는지.
- **network 와 나누는 선:** `/attribute … base reset` 의 명령은 network, 그 아래 `AttributeMap` 은 entity 가 한다. network 는 entity 의 그 커밋을 기다리지 말고 명령 쪽부터 한다.

### network: 접속, 패킷, 글, 명령, 옛 월드 변환
- **범위:** 접속 처리기(탈것 이동의 땅에 닿음, 장비 갱신), 글의 그림자 색(`Style.shadow_color`), `/attribute` 의 `base reset` 과 제안, 새 입자 자료, `SpawnUtil`, `BlockPos` 순회, 자료 읽기(`RegistryDataLoader`, `SimpleJsonResourceReloadListener`), 1.21.3 월드를 1.21.4 로 바꾸는 규칙(`custom_model_data`, 연어 크기, `equippable` 의 `model` 이 `asset_id` 로), 변환 목표에 앞 판 값도 받기(`DataFixers`).
- **확인:** `VanillaCommandTreeTest`, 글 정답(`text/vanilla-golden.tsv`)을 1.21.4 로 다시 뽑기, 1.21.3 월드 열기(`tools/datafix/compare`).

### compat: 플러그인 API 와 내부 클래스
- **범위:** Paper 1.21.4 에서 더해진 API(`Creaking` 의 집·깨어남, `Registry.MOB_EFFECT`·`SOUND_EVENT`, 데이터팩 찾기 단계, `EntityEquipmentChangedEvent`·`PlayerClientLoadedWorldEvent`·`EntityAttemptSmashAttackEvent` 등 새 이벤트, `PlayerGiveResult`, `EntitySerializationFlag`), 내부 상수(`SoundEvents`, `Biomes.PALE_GARDEN`, `VegetationFeatures`), 껍데기에서 막힌 뿌리(`Style.shadowColor`, `DamageSource` 의 이벤트 칸, `ServerLoginPacketListenerImpl` 등: `build/full-shells/body-copies-roots.tsv`), 없어진 이름(`CraftCreakingTransient`, `CraftCherryLeaves`)을 가리키는 표.
- **확인:** `fullShellsTest`, `shimLockCheck`, `craftLockCheck`, `vanillaDiffTest`, `CraftLiveMethodsTest`, Paper 1.21.4 API 와 견줘 빈칸 0.
- **주의:** `tools/compat/gen-bukkit-*.py` 는 손으로 넣은 내용(옛 `Material` 상수 463개 등)을 지우니 그대로 돌리지 않는다. 서버 쪽 고침이 필요하면 그 묶음 스레드에 알린다.

### 마지막 확인 (다섯 묶음 뒤)
목록이 비었는지, 네 갈래 비교, 플러그인 100개, 성능을 1.21.3 과 견주기, 공개 순서(`docs/ops/release.md`). 러너가 필요하다.

## 4. ver/1.21.3 의 고침 올리기

뼈대 스레드가 `git merge` 로 올린다. 장부의 기준이 1.21.4 가지에서 이미 1.21.3 으로 옮겨졌으므로 `tools/mcup/ledger` 의 충돌은 `ver/1.21.4` 쪽을 고른다.

## 5. 이름만 1.21.4 인 시험 자료

내용은 앞 판에서 뽑은 것이라 통과해도 1.21.4 와 같다는 증거가 아니다. 맡은 묶음이 다시 뽑는다.

| 자료 | 묶음 |
|---|---|
| 서버 `loot/{blocks,chests,entities}.txt` | item |
| 서버 `storage/vanilla-*`, `vanilla/section-ticking-golden.txt`, `n2b/section-oracle` | block |
| 서버 `snbt/vanilla-tagparser`, `furnace-api` `text/vanilla-golden.tsv` | network |
| 호환 `craft-*`, `identity/*`, `n2b/block-state-properties`, `material-oracle`, `paper-1.21.4-members.txt.gz`, driven-player 표, `kind-menus` | compat |
