# 1.21.3 플러그인 비교의 남은 차이 (2026-12-25)

플러그인 70개를 Paper 1.21.3 과 나란히 돌린 `diff.txt` 를 모두 읽었다. `rc=0` 은 "비교가 끝났다"일 뿐 차이가 없다는 뜻이 아니다.

## 고친 것

| 어디서 보였나 | 원인 | 고침 |
|---|---|---|
| WorldEdit `//sphere` | 숨 막힘·보더·공허 피해가 같은 틱의 자연 회복·배고픔 **뒤**에 들어갔다. 바닐라는 baseTick 피해가 먼저 | `PlayerVitals` 틱 순서 |
| ProVanish | 선택자 자동완성이 없었다(`@e[…]` 옵션·값, 보이는 플레이어 이름) | `EntityArgument`·`EntitySelectorParser` |
| `/kill` 결과 문구 | 주민은 직업, 떨어지는 블록은 블록 이름이 종류 이름이다(`getTypeName`). `@e[name=Cow]` 도 이 이름으로 맞는다 | `Entity.typeText`·`selectorName` |
| CrazyEnchantments | 플러그인이 만든 아이템에 종류 기본값과 같은 컴포넌트(`damage=0`)가 남아 바닐라 아이템과 안 겹쳤다 | `ApiConvert`·`CraftMetaItem` |
| LagFixer 메뉴 머리 | Paper `CraftMetaSkull` 의 비공개 `setProfile(ResolvableProfile)`·`profile` 칸이 없었다 | 같은 이름의 칸·메서드, 컴포넌트와 맞춤 |
| LagFixer 비동기 작업 | 스폰 이벤트 뒤 비동기 작업이 돌 때 몹이 이미 지워졌으면 "the entity is gone" | 지워져 주인이 없는 엔티티는 어느 스레드에서나 읽고 쓴다 |
| NBTAPI | 1.21.2(4080)를 목표로 옛 아이템을 올린다. `DataFixers` 는 서버 판(4082)만 받았다 | 4080 도 받음. 사이의 고침은 연어 크기(4081) 하나 |
| AxGraves | Paper 가 싣는 `oshi`·`jna` 가 없었다 | `ServerLibraries` 에 묶음 두 개 |

다음 판에서 볼 것: `DataFixers` 의 "앞 판도 받음"은 판마다 손으로 더해야 한다(NBTAPI 는 판 묶음의 첫 판 번호를 목표로 부른다).

## 무해한 차이 (다시 볼 필요 없음)

- 지도 플러그인(squaremap·dynmap·BlueMap): 색 글자의 대소문자, 시각, 포트 겹침, 렌더 큐 길이.
- 소리 이름: Paper 는 이름으로, Furnace 는 등록 번호로 보내는 것이 있다. 봇의 1.21.3 소리 표가 밀려 있어 이름이 틀리게 찍힌다(돼지가 `entity.pig.saddle`). 게임에서는 같은 소리다.
- `No key layers in MapLike[{}]`: Paper 가 평지 설정이 빈 것을 보고 찍는 줄.
- 무작위로 달라지는 것: 몹이 걷는 방향, 아이템이 튀는 자리, 마법 책의 확률. Skript 의 돼지는 금 블록에 끼어 죽거나 걸어 나가거나 둘 중 하나이고, 다시 돌리면 두 서버가 뒤바뀐다.
- 최대 체력을 바꾼 직후의 체력 숫자: 회복 두 가지(20틱·10틱)의 박자가 접속 시각에 따라 다르다. 패킷을 시간순으로 적어 보면 같은 값을 지난다.
- 메뉴의 같은 칸을 한 번 더 보내는 패킷, `/version`·`/plugins` 의 색 나누기.
- FAWE 의 `CraftChunk#getHandle()` 없음: Paper 에도 없다(`getHandle(ChunkStatus)` 만).
- DecentHolograms: Paper 쪽 재매핑이 실패하고 Furnace 는 된다. PlugMan 으로 끈 플러그인의 명령: Paper 는 내부 오류, Furnace 는 모르는 명령.

## 남긴 것

- 플러그인이 저장하는 YAML 의 모양: Paper(SnakeYAML)는 80자에서 줄을 접고 빈 주석 줄의 들여쓰기를 바꾼다. Furnace 는 접지 않는다. 읽으면 같은 값이지만 `options().width()`·`indent()` 를 무시한다.
