# 1.21.11 작업 묶음 (2027-01-02)

1.21.10 서버를 1.21.11 로 올리는 일을 동시에 할 수 있는 묶음으로 나눈 문서다. 묶음마다 스레드 하나가 이 문서의 3절과 자기 절만 읽고 시작할 수 있게 적었다. 앞 판의 문서는 `version-1.21.10-packs-2027-01-02.md` 다.

숫자는 2027-01-02 에 `mcup.py hop`·`mcup.py shim`·`version-diff.py` 로 잰 것이고, 묶음별 메서드 수는 1.21.10 이 다 끝났다고 보고 센 것이다. 뼈대는 아직 시작하지 않았다.

## 1. 얼마나 바뀌나

| | 1.21.10 → 1.21.11 | 견줄 값: 1.21.8 → 1.21.10 |
|---|---:|---:|
| 일의 양(바이트코드 명령) | 36,306 | 47,177 |
| 본문이 바뀐 메서드 | 1,338 | 1,232 |
| 새 클래스 | 176 | 240 |
| 패키지만 옮긴 클래스 | 464 | |
| 이름까지 바뀐 클래스 | 8 | |

- 할 일은 메서드 3,507개다. 바뀐 메서드의 절반 넘게는 고친 명령이 세 개 이하다.
- **블록은 하나도 늘지 않는다.** 블록 상태도 29,671개 그대로다. 아이템은 17개가 늘고(창 7개, 앵무조개 갑옷 5개, 네더라이트 말 갑옷, 생성 알 4개), 엔티티는 넷이 는다(앵무조개, 좀비 앵무조개, 낙타 허스크, 사막 스켈레톤 `parched`).
- **패킷의 모양은 바뀌지 않는다.** `horse_screen_open` 이 `mount_screen_open` 으로 이름만 바뀌고 번호도 40 그대로다. 아이템·엔티티·소리 같은 등록 번호는 밀린다.
- 데이터 파일은 62개가 생기고 178개가 바뀌고 18개가 없어진다. 바이옴 65개와 차원 종류 4개가 모두 바뀐다.
- 플러그인용 내부 클래스: 지금의 이식 연결 줄 5,441개 가운데 4,835개는 그대로, 534개는 클래스 이름만 기계로 바꾸면 되고, 56개를 손으로 고쳐야 한다. 직접 선언하지 않는 16개는 따로 본다.
- 버전 값: 프로토콜 774, 데이터 버전 4671, 데이터 팩 형식 94.1, 리소스 팩 형식 75.0, Java 21. Paper 안정판은 133(뼈대를 시작할 때 다시 확인한다).

## 2. 전체에 걸치는 변화

뼈대가 먼저 하거나, 여러 묶음이 알아야 하는 것이다.

- **이름이 크게 바뀐다.** `ResourceLocation` 이 `Identifier` 가 되고, 몹·동물·투사체와 발전 과제 조건 같은 클래스 464개가 더 잘게 나눈 패키지로 옮겨 간다. 동작은 같다. 플러그인은 바뀐 이름으로 부르므로 호환 계층의 손 코드와 명세를 모두 기계로 옮겨야 한다. 뼈대가 첫 커밋 하나로 하고, 그 커밋에는 다른 변경을 섞지 않는다.
- **환경 속성(`EnvironmentAttribute`)이 생긴다.** 지금까지 바이옴 특수 효과, 차원 종류, 시간 계산에 흩어져 있던 값 45가지를 한 틀로 모은다. 물이 증발하는지, 침대를 쓸 수 있는지, 몹이 햇빛에 타는지, 하늘빛이 얼마인지가 모두 여기서 나온다. 차원 → 바이옴 → 시간표 → 날씨 순으로 값을 덮거나 섞는다.
- **시간표(`Timeline`)가 생긴다.** 하루·달·주민 일과가 데이터 파일이 된다. 등록표 `schedule` 이 없어지고, 접속할 때 보내는 등록표에 `timeline` 과 `zombie_nautilus_variant` 가 더해진다.
- **게임 규칙이 등록표로 바뀌고 이름이 모두 바뀐다**(`doDaylightCycle` → `advance_time`). `doFireTick`·`allowFireTicksAwayFromPlayer` 는 숫자 규칙 하나로 합쳐지고, `disable…` 규칙은 뜻이 뒤집힌다. 저장된 월드의 규칙과 옛 이름을 쓰는 플러그인이 값을 잃지 않아야 한다.
- **권한이 숫자에서 권한 묶음(`PermissionSet`)으로 바뀐다.** 명령을 쓸 수 있는지 따지는 곳이 모두 닿는다. 명령 노드 87개가 바뀐 것으로 나오는 까닭이다.

## 3. 공통 규칙

- PR 은 `ver/1.21.11` 로 보낸다. `runner-train` 라벨은 달지 않는다. 자동 검사가 초록이면 스스로 병합한다(merge, squash 금지).
- 1.21.10 이하에도 있는 버그는 가장 오래된 판에 고친다. 위로 올리는 일은 뼈대 스레드가 한다.
- 준비는 네 줄이다. 카드와 할 일 목록에는 바닐라 코드가 있으니 커밋하거나 공유 폴더에 두지 않는다.

```
tools/cloud/prepare-shim-env.sh 1.21.10 && tools/cloud/prepare-shim-env.sh 1.21.11
python3 tools/mcup/mcup.py prepare 1.21.10 && python3 tools/mcup/mcup.py prepare 1.21.11
python3 tools/mcup/mcup.py cards 1.21.11 --pack <묶음>
python3 tools/mcup/mcup.py todo 1.21.11 --pack <묶음>
```

- **"옮김"과 "해당없음"은 두 판의 본문을 실제로 견준 줄에만 적는다.** 장부가 충돌하면 양쪽 줄을 모두 남기고 `mcup.py tidy` 를 돌린다.
- 코드에 판을 묻는 `if` 를 두지 않는다. 판 차이는 데이터와 가지로만 나눈다.
- 끝난 것으로 보는 기준: `todo --pack <묶음>` 이 0, 자기 이름의 `tools/ci/known-failures` 파일이 모두 없어짐, 묶음별 확인이 통과.

## 4. 묶음

`tools/mcup/packs.py` 의 경계는 뼈대가 이 표대로 고친다.

| 묶음 | 메서드 | 일의 양 | 어려운 정도 | 겹치는 파일 |
|---|---:|---:|---|---|
| attribute | 550 | 6,528 | 어려움(값을 묻는 곳이 넓고 틱마다 불린다) | `World`(world), 몹(entity) |
| rules | 736 | 4,725 | 조금 어려움(옛 설정을 잃지 않기) | 명령 전체, 관리 접속 |
| spear | 261 | 3,867 | 조금 어려움(새 공격 방식) | `entity/Player`(entity) |
| mount | 251 | 3,006 | 보통 | `entity/` 몹 만들기(entity) |
| entity | 496 | 2,569 | 보통 | `entity/Player`(spear) |
| world | 437 | 2,577 | 보통 | `World`(attribute) |
| data | 340 | 2,024 | 쉬움 | 없음 |
| net | 436 | 3,799 | 쉬움(클라이언트용이 많다) | 없음 |

attribute 와 rules 를 먼저 시작한다. 나머지가 두 묶음의 조회 함수를 부르므로, 두 묶음은 첫 PR 로 조회 틀만 먼저 병합한다.

### attribute: 환경 속성, 시간표, 바이옴·차원 종류
- **범위:** `world/attribute`(속성 45가지, 값을 덮고 섞는 법, 자리·시간·날씨에 따라 묻는 `EnvironmentAttributeSystem`), `world/timeline`, `util/EasingType`·`KeyframeTrack`, 바이옴과 차원 종류의 새 데이터 꼴, 달 모양(`MoonPhase`), 등록표 `timeline` 을 접속할 때 보내기.
- 틱마다 많이 묻는 값이라 바닐라처럼 캐시하되, 구역 스레드마다 따로 둔다. 바닐라의 틱 캐시는 잠금 없는 필드라 여러 구역이 함께 쓰면 깨진다.
- **확인:** 속성 45가지를 바닐라에서 자리와 시간별로 뽑아 견주기, 침대·부활 정박기·물 증발·눈 골렘·주민 일과·벌집 장면, 옛 꼴의 바이옴이 든 데이터 팩을 바닐라처럼 거절하는지.

### rules: 게임 규칙, 권한, 명령, 관리 접속
- **범위:** `world/level/gamerules`(등록표와 저장 꼴), 옛 이름에서 옮기기, `server/permissions`, 명령의 권한 확인, `/stopwatch` 와 `execute if stopwatch`, `/gamerule` 의 새 이름, 관리 접속의 API 판 2.0.0 과 활동 알림.
- 플러그인은 옛 Bukkit `GameRule` 상수와 `getGameRuleValue("doDaylightCycle")` 를 계속 쓴다. Paper 가 옛 이름을 어떻게 잇는지 보고 맞춘다.
- **확인:** `VanillaCommandTreeTest`, 1.21.10 월드의 규칙이 모두 남는지, 권한 단계 0~4 로 명령 쓰기.

### spear: 창
- **범위:** 새 컴포넌트(`kinetic_weapon`·`piercing_weapon`·`attack_range`·`use_effects`·`swing_animation`·`minimum_attack_charge`·`damage_type`), 들고 달려가며 찌르기, 한 번에 여럿 찌르기, 마법 부여 `lunge` 와 새 효과(`apply_impulse`·`apply_exhaustion`), 창을 쓰는 몹의 행동(`SpearUseGoal`, `SpearAttack`·`ChargeAttack` 등).
- 닿는 거리 확인이 서버에서 도는지, 움직임 확인과 어긋나지 않는지 본다.
- **확인:** 바닐라와 피해량 장면 견주기(속도별), 봇으로 창 쓰기, 창을 든 좀비·피글린 장면.

### mount: 앵무조개와 새 탈것, 좀비·스켈레톤 변경
- **범위:** 앵무조개와 좀비 앵무조개(길들이기, 타고 헤엄치기, 돌진, 갑옷, 숨 효과), 낙타 허스크, `parched`, 네더라이트 말 갑옷, 탈것 창의 공통 틀(`AbstractMountInventoryMenu`), 좀비 말, 기수로 나오는 몹.
- **확인:** 바닐라와 몹 장면 견주기(난수 순서 포함), 봇으로 타고 창 열기, 바다와 사막의 스폰.

### entity: 나머지 엔티티
- **범위:** `LivingEntity`·`Entity`·`Mob` 의 바뀐 본문, 화난 상대를 적는 꼴(`AngryAt` → `angry_at`), 먹이 감지기를 하나로 합친 것(`food_temptations`), 자리 고르기(`RandomPos`), 작은 몹 변경.
- **확인:** 이동·몹 장면, 1.21.10 에서 저장한 늑대·벌·좀비 피글린의 화난 상대가 남는지.

### world: 나머지 블록·아이템·월드
- **범위:** 블록 본문 변경(대부분 환경 속성을 묻는 것으로 바뀐 줄), 모양 계산(`Shapes`·`DiscreteVoxelShape`), 세계 경계, 난수 열 저장(`RandomSequences`), 청크 저장(`SimpleRegionStorage`), 모래와 자갈의 새 정의, 옛 월드 변환.
- **확인:** `BlockShapes` 견주기, 지형 정답(`worldgen-oracle/regen.py`), 1.21.10 월드 열기.

### data: 전리품, 칸 고르기, 조합법, 발전 과제
- **범위:** 칸 묶음(`world/item/slot`)과 전리품 항목 `slots`, 함수 `discard`, 바뀐 전리품 함수의 자료 출처, `spear_mobs` 조건, 새 조합법, 바뀐 마법 부여 태그(`enchantable/sword` 가 `melee_weapon`·`sweeping` 으로 나뉨).
- **확인:** 켤 때 로그에 `Parsing error` 0줄, 전리품 정답 다시 뽑기.

### net: 공통 도구와 접속
- **범위:** `mount_screen_open`, 네트워크 스레드 묶음(`EventLoopGroupHolder`), 공통 코덱(`StreamCodec`, `HashOps`), 개발용 그림 그리기(`gizmos`). `gizmos` 는 클라이언트가 그리는 것이라 서버가 부르는 곳이 있는지 확인하고 "해당없음"으로 적는다.
- Furnace 는 네트워크 스레드 수를 따로 정하므로 바닐라의 새 묶음으로 바꾸지 않는다.
- **확인:** `packet` 시험, 접속 자료를 바닐라 1.21.11 서버와 견주기.

### compat-api, compat-nms: 플러그인 API 와 내부 클래스
- **compat-api 범위:** Paper API 에 새로 생긴 것(침대 결과 `BedEnterAction`, 창 컴포넌트 다섯, `GameRules`, `ItemCraftedEvent`, `PlayerSwapWithEquipmentSlotEvent`, 탈것 창, 새 몹 넷, `RecipeChoice.ItemTypeChoice`).
- **compat-nms 범위:** 손으로 고칠 연결 줄 56개, 직접 선언하지 않는 16개. `Identifier` 이름 옮김은 뼈대가 끝낸다.

## 5. 뼈대가 할 일의 순서

1. `ver/1.21.11` 을 `ver/1.21.10` 에서 딴다. 1.21.10 의 묶음이 거의 끝난 뒤가 좋다. 464개 클래스가 옮겨 가서, 일찍 따면 1.21.10 의 고침을 올릴 때마다 호환 계층이 충돌한다.
2. 이름 옮기기를 커밋 하나로 한다(`ResourceLocation` → `Identifier`, 패키지 464개). 옮기는 스크립트를 남겨, 뒤에 1.21.10 의 고침을 올릴 때도 같은 스크립트를 먼저 돌린다.
3. 버전 값과 추출 결과를 바꾸고 컴파일한다.
4. 환경 속성과 게임 규칙의 조회 틀을 넣고 켠다. 여기까지가 되면 봇으로 접속한다.

패킷 모양 추출기는 바뀐 이름(`writeIdentifier`, `Identifier.STREAM_CODEC`)을 알게 고쳐 두었다. 1.21.10 의 결과는 그대로다.
