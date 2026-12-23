# 층별 레지스트리·차원 종류·월드 폴더 저장소 (2026-12-23)

플러그인이 바닐라 생성자로 직접 만드는 값과, 서버가 쥔 값의 보기를 같은 클래스에서 나눠 다룬다. 규칙은 하나다:
**플러그인이 만든 것은 Paper 와 똑같이 자기 값으로 돌고, 서버의 것은 서버에서 읽는다.**

| 자리 | 플러그인이 만든 것 | 서버의 것 |
|---|---|---|
| `LayeredRegistryAccess` | 빈 층에서 시작해 `replaceFrom` 으로 채운다. 같은 레지스트리가 두 층에 있으면 예외 | 네 층(고정·월드젠·차원·다시 읽힘)이 서버 묶음 하나를 층마다 거른 보기(`NmsRegistryLayer`). 네 층을 합치면 서버 묶음 그 자체 |
| `DimensionType` | 값 15개를 그대로 든 불변 값(`NmsDimensionValues`), 높이 규칙은 바닐라와 같은 예외, 값이 같으면 같다 | 그 타입을 쓰는 월드에서 읽는 보기(전과 같음) |
| `LevelStorageSource.createAccess` | 폴더를 만들고 `session.lock` 을 쥔다. level.dat 읽기·쓰기, 이름 바꾸기, 옛 파일 되살리기, 백업, 지우기가 그 폴더에 된다 | `convertable`·`storageSource`: 읽기와 백업은 되고, level.dat 을 바꾸거나 폴더를 지우는 것은 거절 |
| `PlayerDataStorage` | 그 폴더의 플레이어 파일을 바로 읽고 쓴다(`NmsPluginPlayerFiles`) | 서버의 저장 줄(`NmsPlayerFiles`, 전과 같음) |
| `PrimaryLevelData` | `parse` 로 읽고 `createTag` 로 쓴다 | `createTag` 는 그때 읽은 서버 값으로 짠다. 월드 생성 설정은 그 월드 level.dat 에 적힌 것 |

그 밖:

- `Level.setRainLevel`·`setThunderLevel`·`prepareWeather` 는 서버 날씨 시계의 세기를 바꾼다. 다음 틱부터 서버가 그 값에서 이어 간다.
- `Raids.get(번호)` 는 이미 비춘 습격이 아니면 모든 region 에 물어 찾는다. 전에는 예외였다.
- `ServerLevel.resetEmptyTime` 은 빈 월드가 쉬기까지 세는 수를 0 으로 한다.
- `Xoroshiro128PlusPlus`·`XoroshiroRandomSource` 는 필드 이름을 Paper 와 맞췄다. 그래서 난수 순서(`RandomSequence`)의 코덱과 저장이 Paper 몸통으로 돈다.

## 전과 달라진 점

- `createAccess` 는 이제 Paper 처럼 폴더와 `session.lock` 을 만든다. 전에는 아무것도 만들지 않았다. 다 쓴 플러그인은 `close()` 로 놓아야 하고, 임시 폴더는 안의 파일까지 지워야 한다(FAWE 는 그렇게 한다).
- 서버 월드의 폴더를 `createAccess` 로 또 열면 Paper 처럼 예외다(이미 잠긴 폴더).

## 남은 것

- 서버 레지스트리 묶음에 차원 줄기(`LEVEL_STEM`)는 없다. 플러그인이 만든 레벨 데이터를 저장하려면 `customDimensions` 를 넣어야 한다(CraftBukkit 도 월드마다 넣는다).
- 플레이어 파일의 옛 판 자료 고침은 서버 데이터 픽서가 다루지 않는 종류라 하지 않는다. `CraftPlayer` 의 처음 접속한 때도 파일 날짜로 고치지 않는다.
