# 1.21.8 작업 묶음 (2027-01-02)

1.21.4 서버를 1.21.8 로 올리는 일을 동시에 할 수 있는 묶음으로 나눈 문서다. 묶음마다 스레드 하나가 이 문서의 2절과 자기 절만 읽고 시작할 수 있게 적었다. 앞 판의 문서는 `version-1.21.4-packs-2026-12-26.md` 다.

1.21.6·1.21.7·1.21.8 은 서로 거의 같아서 `ver/1.21.8` 한 곳에서 옮긴다. 1.21.6 과 1.21.7 은 나중에 이 가지에서 얇게 갈라낸다. 1.21.5 는 Paper 안정판이 없어 따로 만들지 않지만, 1.21.5 에서 바뀐 것은 모두 여기에 들어온다.

숫자는 2027-01-02 에 `mcup.py todo` 로 센 것이다. 지금 값은 명령으로 다시 본다.

## 1. 지금 되어 있는 것

- 버전 값: 프로토콜 772, `v1_21_R5`. 해시까지 `tools/ci/version-values.tsv` 에 있고 옛 판 값이 남으면 검사가 떨어진다.
- 추출 데이터(블록·아이템·엔티티·패킷·태그·전리품·조합법·월드 생성)가 1.21.8 것이다.
- 글의 저장 꼴(`click_event`·`hover_event`·글 나무), 아이템 컴포넌트의 저장·전송 꼴, 패킷 꼴(청크 높이맵, 창 클릭의 해시, 크리에이티브 칸, 팀, 채팅 차례, 웅크림 입력)이 1.21.8 것이다.
- 서버가 1.21.8 로 켜지고, 1.21.8 봇이 접속해 걷고, 아이템을 받아 옮기고, 블록을 놓고, 몹을 부르고, 죽고 되살아난다. 봇은 mineflayer 4.39.1 이다.

## 2. 공통 규칙

- 뼈대 PR 이 병합되기 전에는 `claude/project-thread-o53t6f` 에서, 병합된 뒤에는 `ver/1.21.8` 에서 가지를 딴다. PR 은 늘 `ver/1.21.8` 로 보낸다. `runner-train` 라벨은 달지 않는다. 자동 검사가 초록이면 스스로 병합한다(merge, squash 금지).
- 1.21.4 이하에도 있는 버그는 가장 오래된 판에 고친다. 위로 올리는 일은 뼈대 스레드가 한다.
- 준비는 네 줄이다. 카드와 할 일 목록에는 바닐라 코드가 있으니 커밋하거나 공유 폴더에 두지 않는다.

```
tools/cloud/prepare-shim-env.sh 1.21.4 && tools/cloud/prepare-shim-env.sh 1.21.8
python3 tools/mcup/mcup.py prepare 1.21.4 && python3 tools/mcup/mcup.py prepare 1.21.8
python3 tools/mcup/mcup.py cards 1.21.8 --pack <묶음>
python3 tools/mcup/mcup.py todo 1.21.8 --pack <묶음>
```

- `mcup.py` 는 `python3 -I` 로 돌리면 옆 모듈을 못 찾는다. `-I` 없이 돌린다.
- 끝난 것은 `mcup.py done` 으로 장부에 적는다. 클라이언트에서만 쓰는 메서드는 `해당없음` 으로 적고 까닭을 남긴다. 장부 파일은 영역마다 하나라 묶음끼리 충돌할 수 있다. 그때는 양쪽 줄을 모두 남기고 `mcup.py tidy` 를 돌린다.
- 코드에 판을 묻는 `if` 를 두지 않는다. 판 차이는 데이터와 가지로만 나눈다.
- 남은 실패 목록은 뼈대 PR 에서 `tools/ci/known-failures/<모듈>/<묶음>.txt` 로 생긴다. 줄기만 하고 늘지 않는다.
- 끝난 것으로 보는 기준: `todo --pack <묶음>` 이 0, 자기 이름의 known-failures 파일이 모두 없어짐, 묶음별 확인이 통과.

## 3. 묶음

서버 묶음 열 개는 지금 한꺼번에 시작할 수 있다. 호환 묶음 둘(compat-api, compat-nms)은 호환 계층이 컴파일된 뒤에 시작한다.

| 묶음 | 남은 메서드 | 어려운 정도 | 겹치는 파일 |
|---|---|---|---|
| text | 1,157 | 보통(새 기능이 많음) | `net/ConnectionHandler`(network) |
| data | 362 | 보통 | `recipe/`(item) |
| animal | 817 | 조금 어려움(움직임·난수 순서) | `entity/Mob`(mob) |
| mob | 507 | 조금 어려움(난수 순서) | `entity/LivingEntity`(entity) |
| network | 677 | 보통 | `net/ConnectionHandler`(text·entity), `ServerCore` |
| world | 786 | 조금 어려움(지형이 같아야 함) | `world/Region`(block) |
| item | 539 | 보통 | `block/ItemUse`(block) |
| entity | 975 | 어려움 | `entity/Player`, `entity/Entity` |
| block | 1,208 | 보통 | `world/Region`(world) |
| command | 590 | 보통 | 없음 |

### text: 글, NBT 글 읽기, 대화창
- **범위:** 새 SNBT 문법(`util/parsing`, `TagParser`: `0x`·`bool()`·`uuid()`·이스케이프), 글 안의 명령·NBT 조각, 대화창(`server/dialog`: `show_dialog`·`clear_dialog`, 레지스트리 `dialog` 는 이미 보낸다), `/dialog`, `custom_click_action` 을 플러그인에 알리기.
- **확인:** 글 정답(`text/vanilla-golden.tsv`)과 `snbt/vanilla-tagparser` 를 1.21.8 로 다시 뽑기.

### data: 조합법, 전리품 조건, 발전 과제, 통계
- **범위:** 엔티티 조건의 `components`·`predicates`(지금은 읽지 않고 거짓으로 본다. 그래서 양털 색 전리품이 안 나온다), 엔티티 종류별 조건이 줄어든 것, 발전 과제 `player_sheared_equipment`, 조합법 책, `BlockPredicate` 의 컴포넌트 조건, 저장소 숫자.
- **확인:** 켤 때 로그에 `Parsing error`·`Unknown entity condition` 이 0줄, 전리품 정답을 1.21.8 것으로 다시 뽑아 견주기.

### animal: 동물과 탈것 동물
- **범위:** 소·돼지·닭의 기후별 변종, 고양이·개구리·늑대 변종 고르기와 늑대 소리, 행복한 가스트와 말린 가스트 블록, 하네스, 안장이 장비 칸이 된 것(`AbstractHorse`·`Camel`·`Llama`·`Pig`·`Strider` 는 아직 옛 방식이 섞여 있다), 끈의 새 물리(`Leashable`), 어린 동물이 먹는 것.
- 물고기 양동이·스폰 알이 종류를 컴포넌트로 나르는 것도 여기서 한다.
- **확인:** 1.21.4 월드의 안장 얹은 말이 그대로 열리는지, 몹 장면 견주기.

### mob: 적대 몹, 주민, AI, 스폰
- **범위:** `ai/`, 몬스터, 주민, 습격, 보스, 자연 스폰. `NaturalSpawner` 는 여기서 한다.
- **확인:** 몹 장면을 바닐라와 견주기(난수 순서 포함).

### network: 접속, 패킷, 위치 표시줄
- **범위:** 위치 표시줄(`waypoint` 패킷과 추적), `ServerEntity` 의 보내는 차례, 접속 처리기, 새 패킷 여덟 개의 범용 코덱(플러그인이 필드로 읽고 쓰는 것, `GenericHand`), 시험 블록 패킷 둘(`set_test_block`, `test_instance_block_action`) 받기.
- **확인:** `packet` 시험, 접속 자료를 바닐라 1.21.8 서버와 견주기.

### world: 지형, 청크, 저장, 표(ticket), 틱
- **범위:** `TicketStorage`(강제 로드 저장 꼴), `SavedData` 의 새 꼴, 바이옴과 새 지형(쓰러진 나무, 마른 풀, 잎 더미), 높이맵 저장, 세계 경계, 저장 파일의 바닐라 이름. 옛 월드를 1.21.8 꼴로 바꾸는 규칙(`datafix`: 아이템·블록 엔티티 변환은 아직 1.21.4 꼴까지만 나온다)도 여기서 한다.
- **확인:** 지형 정답(`worldgen-oracle/regen.py`), 1.21.4 월드 열기.

### item: 아이템, 창
- **범위:** `blocks_attacks`(방패), `weapon`, 쇠뇌·활, 꾸러미, 갑옷 입히기와 가위로 벗기기, 창의 동작, 새 레코드와 음악, 아이템 이름.
- **확인:** 방패로 막기, 꾸러미·쇠뇌를 봇으로 쓰기.

### entity: 엔티티 공통, 플레이어, 투사체, 효과, 피해
- **범위:** `Entity`·`LivingEntity`·`ServerPlayer`, 투척 물약(지금은 투척·지속 두 종류로 나누기만 했고 거리 계산은 1.21.4 것이다), 투사체, 수레·배, 경험치 구슬(추가 패킷이 없어졌다), 그림의 종류 나르기, 피해·효과, 충돌 모양.
- **확인:** 이동·투사체 장면, 1.21.4 플레이어 파일 열기.

### block: 블록, 블록 엔티티
- **범위:** 새 블록(반딧불 덤불, 낙엽, 선인장 꽃, 마른 풀, 시험 블록), 블록 갱신 플래그 256·512(구조물 블록의 엄격하게 놓기가 쓴다), 블록 엔티티가 지워질 때의 차례(`preRemoveSideEffects`), 구조물 블록의 읽기 기본값, 폭발, 밟을 때 효과(`InsideBlockEffectApplier` 는 entity 와 함께 쓴다. 틀은 entity 가 먼저 만든다).
- **확인:** `BlockShapes` 를 바닐라 모양과 견주기, 레드스톤·폭발 장면.

### command: 명령, 서버 설정, 점수판, 나머지
- **범위:** `/rotate`·`/test`·`/version`·`/waypoint` 같은 새 명령과 바뀐 명령, 점수판, 서버 설정, 어느 묶음에도 안 들어간 것.
- `/dialog` 는 text 가, `/waypoint` 의 아래쪽은 network 가 한다.
- **확인:** `VanillaCommandTreeTest`.

### compat-api: Bukkit·Paper API 쪽
- 실패 목록 `tools/ci/known-failures/furnace-compat-paper/compat-api.txt`(95개). 많은 줄이 아래 compat-nms 의 뿌리를 함께 기다린다.
- 이 묶음만의 것: 설명(lore)·아이템 정보의 새 저장 꼴, `tooltip_display` 숨김 표시, 나뉜 물약(splash·lingering), 사라진 비트 플래그 태그, 카메라 거리 속성.
- `tools/compat/gen-bukkit-*.py` 는 손으로 넣은 내용을 지우니 그대로 돌리지 않는다.

### compat-nms: 플러그인이 보는 내부 클래스
- 실패 목록 `furnace-compat-paper/compat-nms.txt`, `full-shells/compat-nms.txt`(105개), `vanilla-diff/compat-nms.txt`(20개).
- 먼저 고칠 뿌리: 새 상태 속성 `creaking_heart_state` 의 값 종류(약 270개를 막음), 손 클래스 `EntityEquipment`(약 155개), `camera_distance` 속성, 소리 `entity.leash_knot.break`, 값 종류 `OPTIONAL_LIVING_ENTITY_REFERENCE`, NBT 클래스의 새 모양(`NumericTag`·`CollectionTag` 가 인터페이스).
- `furnace-compat-paper/src/shimspec/shell-refs-pending-1.21.8.txt`: 손 코드가 부르는데 전체 껍데기에서 던지는 멤버 10개. 비면 파일을 지운다.
- `shim-signature-baseline.txt` 의 "1.21.8 에서 바닐라·Paper 모양이 바뀜" 줄 247개. 고치면 지운다.

## 4. ver/1.21.4 의 고침 올리기

뼈대 스레드가 `git merge` 로 올린다. 장부의 기준이 이 가지에서 이미 1.21.4 로 옮겨졌으므로 `tools/mcup/ledger` 의 충돌은 `ver/1.21.8` 쪽을 고른다.
