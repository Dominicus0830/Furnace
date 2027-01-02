# 1.21.10 작업 묶음 (2027-01-02)

1.21.8 서버를 1.21.10 으로 올리는 일을 동시에 할 수 있는 묶음으로 나눈 문서다. 묶음마다 스레드 하나가 이 문서의 3절과 자기 절만 읽고 시작할 수 있게 적었다. 앞 판의 문서는 `version-1.21.8-packs-2027-01-02.md` 다.

1.21.9 와 1.21.10 은 프로토콜 번호가 같고 바뀐 메서드가 38개뿐이다. 그래서 `ver/1.21.10` 한 곳에서 옮긴다. 1.21.9 는 Paper 안정판이 없어(시험판만 20개) 따로 만들지 않는다.

숫자는 2027-01-02 에 `mcup.py hop`·`version-diff.py` 로 잰 것이고, 묶음별 메서드 수는 1.21.8 이 다 끝났다고 보고 센 것이다. 뼈대가 생긴 뒤의 값은 `mcup.py todo` 로 다시 본다.

## 1. 얼마나 바뀌나

| | 1.21.8 → 1.21.9 | 1.21.9 → 1.21.10 | 합쳐서 |
|---|---:|---:|---:|
| 일의 양(바이트코드 명령) | 47,053 | 165 | 47,177 |
| 본문이 바뀐 메서드 | 1,240 | 10 | 1,232 |
| 새 클래스 | 240 | 0 | 240 |

- 할 일은 메서드 4,104개다. 1.21.4 → 1.21.8 의 7,600개보다 적다. 그 가운데 1,031개(management·debug)는 기본으로 꺼져 있는 새 기능이거나 지워지는 코드라 나머지와 겹치지 않는다.
- 블록 62개와 아이템 73개가 새로 생기고 `chain` 이 `iron_chain` 으로 이름이 바뀐다. 블록 상태는 27,946개에서 29,671개가 된다. 엔티티는 구리 골렘과 마네킹 둘이다.
- 패킷은 8개가 생기고 1개가 없어지며, 6개의 모양과 108개의 번호가 바뀐다. 접속 설정 단계에 행동 수칙 패킷이 생겼다.
- 데이터 파일은 208개가 생기고 67개가 바뀌고 3개가 없어진다.
- Paper API 는 클래스 27개가 생기고 7개가 없어진다. 지금의 이식 연결 줄 5,462개 가운데 84개를 손으로 고쳐야 한다.
- 버전 값: 프로토콜 773, 데이터 버전 4556, `v1_21_R6`, 데이터 팩 형식 88.0(이제 주·부 두 숫자다), Paper 빌드 130.

## 2. 전체에 걸치는 변화

뼈대가 먼저 하거나, 여러 묶음이 알아야 하는 것이다.

- **속도를 보내는 꼴이 바뀐다.** `add_entity` 와 `set_entity_motion` 이 `short` 세 개 대신 1~10바이트짜리 압축 꼴(`LpVec3`)을 쓰고, `add_entity` 에서는 회전보다 앞에 온다.
- **스폰 청크가 없어진다.** 게임 규칙 `spawnChunkRadius` 와 표 `start` 가 사라지고 `player_spawn`·`spawn_search` 가 생긴다. 켤 때는 저장된 강제 로드 청크만 기다린다.
- **들어올 자리를 접속 설정 단계에서 미리 찾는다**(`PrepareSpawnTask`). 청크가 준비되기 전에는 플레이 단계로 넘어가지 않는다. 지금은 플레이 단계에서 하던 일이라 접속 순서 전체에 닿는다.
- **월드 스폰이 차원·위치·두 각도의 묶음이 된다**(`RespawnData`). 저장 꼴, `set_default_spawn_position`, `/setworldspawn`·`/spawnpoint`, 부활 자리가 함께 바뀐다.
- **세계 경계가 차원마다 따로 저장된다.** 지금까지는 오버월드의 것을 모든 차원이 따라갔다.
- **서버 설정 `pvp`·`allow-nether`·`spawn-monsters`·`enable-command-block` 이 게임 규칙으로 옮겨 간다.** 쓰던 서버의 설정을 잃지 않는지 확인한다.
- **엔티티 공통 단계에 `Avatar` 가 생긴다**(플레이어와 마네킹의 부모). 어깨 위 앵무새는 `ServerPlayer` 로 옮겨 갔다.
- **엔드에 하늘빛이 생긴다**(`has_skylight`, 최소 밝기 0.25). 빛 계산과 저장, 몹 스폰 밝기에 닿는다.

## 3. 공통 규칙

- 뼈대 PR 이 병합되기 전에는 뼈대 가지에서, 병합된 뒤에는 `ver/1.21.10` 에서 가지를 딴다. PR 은 늘 `ver/1.21.10` 으로 보낸다. `runner-train` 라벨은 달지 않는다. 자동 검사가 초록이면 스스로 병합한다(merge, squash 금지).
- 1.21.8 이하에도 있는 버그는 가장 오래된 판에 고친다. 위로 올리는 일은 뼈대 스레드가 한다.
- 준비는 네 줄이다. 카드와 할 일 목록에는 바닐라 코드가 있으니 커밋하거나 공유 폴더에 두지 않는다.

```
tools/cloud/prepare-shim-env.sh 1.21.8 && tools/cloud/prepare-shim-env.sh 1.21.10
python3 tools/mcup/mcup.py prepare 1.21.8 && python3 tools/mcup/mcup.py prepare 1.21.10
python3 tools/mcup/mcup.py cards 1.21.10 --pack <묶음>
python3 tools/mcup/mcup.py todo 1.21.10 --pack <묶음>
```

- 끝난 것은 `mcup.py done` 으로 장부에 적는다. **"옮김"과 "해당없음"은 두 판의 본문을 실제로 견준 줄에만 적는다.** 클라이언트 전용이라면 부르는 곳을 확인하고 까닭을 남긴다. 장부가 충돌하면 양쪽 줄을 모두 남기고 `mcup.py tidy` 를 돌린다.
- 코드에 판을 묻는 `if` 를 두지 않는다. 판 차이는 데이터와 가지로만 나눈다.
- 남은 실패 목록은 뼈대 PR 에서 `tools/ci/known-failures/<모듈>/<묶음>.txt` 로 생긴다. 줄기만 하고 늘지 않는다.
- 끝난 것으로 보는 기준: `todo --pack <묶음>` 이 0, 자기 이름의 known-failures 파일이 모두 없어짐, 묶음별 확인이 통과.

## 4. 묶음

묶음의 경계는 `tools/mcup/packs.py` 에 있다. 1.21.8 과 달리 새 기능(management·debug·copper·profile)을 이름으로 먼저 떼어 냈다.

| 묶음 | 메서드 | 어려운 정도 | 겹치는 파일 |
|---|---:|---|---|
| copper | 435 | 조금 어려움(새 몹의 AI, 상자 잇기) | `entity/` 몹 만들기(entity) |
| profile | 425 | 보통 | `entity/Player`(entity), 접속(server) |
| world | 523 | 어려움(스폰 청크·접속 순서·지형) | `ServerCore`(server), 접속 처리기 |
| entity | 556 | 조금 어려움(이동·난수 순서) | `entity/Player`(profile) |
| block | 413 | 보통 | `block/`(copper) |
| data | 266 | 쉬움 | 없음 |
| server | 455 | 보통 | `ServerCore`, `net/ConnectionHandler`(world) |
| management | 566 | 보통(모두 새 코드) | 설정 읽기(server) |
| debug | 465 | 쉬움(지우는 것이 많음) | 패킷 표(server) |

서버 묶음 아홉 개는 뼈대가 병합되면 한꺼번에 시작할 수 있다. 사람이 모자라면 management 와 debug 를 맨 뒤로 미룬다. 호환 묶음 둘은 호환 계층이 컴파일된 뒤에 시작한다.

### copper: 구리 골렘, 구리 블록, 선반
- **범위:** 구리 골렘(상자 사이로 아이템을 나르는 행동 `TransportItemsBetweenContainers`, 녹스는 단계, 동상으로 굳기, 호박으로 만들기), 구리 상자·창살·사슬·등불·피뢰침의 녹슮과 밀랍칠, 선반(`ShelfBlock`: 옆 선반과 이어져 단축 칸을 한꺼번에 바꾸기), 구리 도구와 갑옷, 상자끼리 잇는 규칙(`ChestBlock`)과 조각된 책장의 공통 틀.
- **확인:** 바닐라와 골렘 장면 견주기(난수 순서 포함), 녹스는 블록 장면, 선반을 봇으로 쓰기.

### profile: 플레이어 프로필, 마네킹, 글 속 그림
- **범위:** 머리·마네킹이 쓰는 새 프로필 컴포넌트(`ResolvableProfile`: 고정된 것과 이름으로 찾는 것), 이름·UUID 저장소(`CachedUserNameToIdResolver`, `NameAndId`), 허용·차단·운영자 목록, 마네킹과 `Avatar`, `/fetchprofile`, 글의 `object` 종류(아이템 그림·플레이어 얼굴), 글꼴 적는 법.
- 이름 조회는 게임 스레드를 막지 않는다.
- **확인:** 1.21.8 의 `usercache.json`·`whitelist.json`·`ops.json`·차단 목록이 그대로 열리는지, 옛 머리 아이템 읽기, 글 정답을 1.21.10 으로 다시 뽑기.

### world: 스폰 청크, 접속 준비, 세계 경계, 지형, 저장
- **범위:** 2절의 스폰 청크·접속 자리 찾기(`PrepareSpawnTask`, `PlayerSpawnFinder`)·월드 스폰·차원별 세계 경계, 표의 새 깃발(`TicketType`), 청크 불러오기 진행 알림, 팔레트 틀(`PalettedContainerFactory`), 지하수의 새 첫 지표면 계산(`preliminary_surface_level`, `find_top_surface`·`invert`), 구조물 둘레 깎기(`Beardifier`), 직소 구조물 크기 제한, 바뀐 바이옴과 장식, 옛 월드 변환(`datafix`).
- **확인:** 지형 정답(`worldgen-oracle/regen.py`), 1.21.8 월드 열기(스폰·경계·강제 로드 청크가 남는지), 플레이어가 없을 때 청크가 모두 내려가는지.

### entity: 엔티티 공통, 플레이어, 몹, 투사체
- **범위:** 이동과 충돌 축 순서(`Entity.move`, `addCollisionsAlongTravel`), 블록 안 효과(`checkInsideBlocks`), 순간이동과 보간, 몹 머리 떨구기가 전리품 표로 옮겨 간 것, 장비 고르기에 구리 갑옷, 길 찾기, 폭발이 엔티티를 때리는 계산, 어깨 위 앵무새, 평화로움에서 사라지는 규칙(`EntityType` 으로 옮김), 엔더 진주, 작은 몹 변경.
- **확인:** 이동·투사체·몹 장면, 폭발 장면, 1.21.8 플레이어 파일 열기.

### block: 나머지 블록과 아이템
- **범위:** 엔티티와 블록 엔티티 자료 컴포넌트의 새 꼴(`TypedEntityData`: 스폰 알 82종이 쓴다), 스폰 알, 벌집, 명령 블록, 스포너가 게임 규칙을 따르는 것, 이웃 갱신 순서(`CollectingNeighborUpdater`), 시험 블록, 상자를 연 사람 세기, 힘·빛깔이 붙은 새 입자, 폭발의 블록 입자.
- **확인:** 레드스톤·폭발 장면, `BlockShapes` 견주기, 1.21.8 에서 저장한 스폰 알과 벌집 읽기.

### data: 전리품, 발전 과제 조건, 데이터 팩, 명령 인자
- **범위:** 수 범위 조건(`MinMaxBounds`), 전리품 함수의 자료 출처(`CopyComponentsFunction`·`ContextNbtProvider`), 엔티티와 쓸 때 전리품(`dropFromEntityInteractLootTable`), 데이터 팩 형식의 주·부 번호(`PackFormat`, `min_format`·`max_format`), 대상 고르기와 좌표 인자.
- **확인:** 켤 때 로그에 `Parsing error` 0줄, 전리품 정답 다시 뽑기, 옛 `pack_format` 만 적힌 데이터 팩 읽기.

### server: 접속, 패킷, 서버 설정, 명령
- **범위:** 행동 수칙(`enable-code-of-conduct`), 패킷 처리 차례(`PacketProcessor`), 움직임 확인(`ServerGamePacketListenerImpl.tick`), 엔티티 추적 보내기, 2절의 설정 네 개를 게임 규칙으로, `status-heartbeat-interval`, 게임 규칙 변화 알림, 바뀐 명령(`/setworldspawn`·`/spawnpoint`·`/rotate`·`/tp`·`/worldborder`·`/whitelist`), 가마솥, 새 패킷의 범용 코덱.
- **확인:** `VanillaCommandTreeTest`, `packet` 시험, 접속 자료를 바닐라 1.21.10 서버와 견주기, 1.21.8 `server.properties` 로 켜 보기.

### management: 서버 관리 접속
- **범위:** 웹소켓으로 서버를 관리하는 새 기능(`server/jsonrpc`, 받는 명령 69개와 알림 16개), 비밀 값 인증과 TLS, 설정 `management-server-*`. 바닐라처럼 기본은 꺼짐이다.
- 밖에서 들어오는 접속을 새로 여는 기능이다. 비밀 값 비교·허용 출처·주고받는 크기 제한을 바닐라와 견주고 보안 검토를 따로 받는다. 명령은 게임 스레드로 넘겨 처리한다.
- **확인:** 바닐라 1.21.10 서버와 같은 요청을 보내 답 견주기.

### debug: 개발용 자료 보내기
- **범위:** 옛 개발용 패킷 내용(`network/protocol/common/custom`) 지우기, 새 구독 방식(`util/debug`, 패킷 6개). 구독하지 않은 평소에는 일이 늘지 않아야 한다.
- 바닐라 서버에서 평소에 꺼져 있는 부분은 부르는 조건을 확인하고 "해당없음"으로 적는다.
- **확인:** 구독을 켠 봇에게 가는 패킷 견주기.

### compat-api, compat-nms: 플러그인 API 와 내부 클래스
- 호환 계층이 컴파일되면 여기에 적는다. 새로 볼 것은 마네킹·구리 골렘·선반 API, 접속 자리를 정하는 비동기 이벤트(`AsyncPlayerSpawnLocationEvent`), 없어진 `DataPackManager`, 손으로 고칠 연결 줄 84개다. `tools/compat/gen-bukkit-*.py` 는 손으로 넣은 내용을 지우니 그대로 돌리지 않는다.
- compat-nms 가 먼저 볼 뿌리(올리며 확인): 글꼴이 이름에서 `FontDescription` 으로 바뀌었는데 손 클래스 `Style` 은 아직 이름이라 글·채팅 종류 코덱이 비어 있다(`ChatSigningShellTest`). `Entity#startRiding` 은 세 인자가 되고 두 인자가 없어졌다, `PoiManager#add` 는 기록을 돌려준다(`ShimSpecBuildTest`).
- 엔티티 값 번호표 `EntityData767.SERIALIZERS` 는 아직 1.21.1 이다. 1.21.8 entity 묶음(PR 1845)이 고치니 올릴 때 1.21.10 순서(`EntityDataShimsTest.ORDER`)로 맞추면 `TrackedEntitiesShellTest` 등 네 시험이 통과할 것으로 본다(가정).

## 5. ver/1.21.8 의 고침 올리기

뼈대 스레드가 `git merge` 로 올린다. 1.21.8 묶음이 병합될 때마다 한 번씩 올리고, 쌓아 두지 않는다. 장부의 충돌은 더 새 본문을 본 줄을 남긴다(`mcup.py tidy`).
