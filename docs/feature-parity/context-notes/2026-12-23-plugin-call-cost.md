# 플러그인 기능 호출 비용 (2026-12-23)

Bukkit·Paper·NMS 기능 205개를 같은 플러그인으로 Paper 1.21.1(빌드 133)과 Furnace 에서 한 번에 몇 나노초(ns, 10억분의 1초)
걸리는지 재고, 느린 것부터 뿌리를 찾아 고친 기록이다. 숫자는 이벤트 처리기 안(플레이어 region 스레드)에서 잰 가운데값이다.

## 1. 다리를 꺼낼 때마다 하던 스택 훑기

`Furnace#internals()`·`Internals#chunks()` 는 부른 쪽이 플러그인이면 이름을 한 번 로그로 남기려고 호출 스택을 훑는다(한 번에 1~2µs, 약 1KB).
호환 계층과 서버 코드도 같은 길로 다리를 꺼내서, 플러그인이 속도·통계·점수판을 읽을 때마다 그 비용을 냈다.

- 호환 계층은 `CompatInternals.get()`(서버마다 한 번만 꺼내 둠), 청크 다리는 원래 있던 `NmsChunks.bridge()` 로 꺼낸다.
- 서버 코드는 `PluginHost#internalsQuiet()`·`PluginHost.currentInternals()` 를 쓴다.
- 플러그인이 다리를 직접 꺼내면 지금처럼 한 번 로그를 남긴다(`InternalsApiTest`).
- `InternalsImpl#entityNow` 는 부를 때마다 오류 문구용 글자를 이어 붙였다 → 오류일 때만 만든다.
- `Bukkit.getPlayer(UUID)` 는 접속자 목록을 복사해 훑었다 → 접속자 배열이 바뀔 때만 새로 만드는 색인.

| 기능 | Paper | 전 | 후 |
|---|---|---|---|
| `Block#isSolid` | 38 | 2,272 | 102 |
| `Player#getScoreboard` | 29 | 1,063 | 38 |
| `Player#getStatistic` | 113 | 1,156 | 56 |
| `Entity#getVelocity` | 25 | 2,951 | 273 |
| `Entity#setVelocity` | 42 | 9,557 | 5,288 |
| NMS `Mob.goalSelector` | 23 | 1,049 | 63 |
| 점수판 팀 목록 | - | 1,193 | 173 |

**새 코드에서**: 호환 계층에서 `Internals.get()`·`Furnace.server().internals()` 를 쓰지 말고 `CompatInternals.get()` 을 쓴다.

## 2. 아이템을 넣고 읽을 때마다 하던 글(SNBT·JSON) 풀기

플러그인 API 아이템은 컴포넌트를 글(SNBT)로 들고, 서버는 풀어 둔 값(`ComponentPatch`)으로 든다. 서버 → API 쪽은 전부터 한 번 만든 모양을 다시 썼지만,
API → 서버 쪽은 같은 아이템이라도 넣을 때마다·견줄 때마다·메타를 읽을 때마다 글을 다시 풀었다(이름 붙은 검 한 자루에 8~20µs).

- API 스택의 컴포넌트 맵은 이제 `FrozenComponents` 하나를 스택끼리 나눠 갖는다(개수만 바꾸거나 거울을 만들 때 베끼지 않는다). 서버가 푼 값도 이 맵에 붙여 둔다
  (`ComponentPatch.fromApi`). 레지스트리가 바뀌었거나 지움 표시가 다르면 다시 풀고, 글자 합 8,192자가 넘으면 붙이지 않는다. 틀린 값은 부를 때마다 같은 예외다.
- 읽고 도로 넣기를 되풀이하면 모양과 패치가 하나로 모인다(`ItemFormReuseTest#readAndPutBackSettles`).
- **함정**: 서버 원본 패치를 API 모양에 바로 붙이면 안 된다. 원본은 넣은 순서, API 를 거친 것은 이름순이라 클라이언트로 가는 바이트 순서가 달라진다.
- 메타 읽기는 같은 맵을 세 번째 읽을 때 통째로 푼다. 고치는 중이라 한두 번 읽고 버리는 맵까지 통째로 풀면 더 느리다.
- `FlatText`(이름·설명 글)는 최근 글 1,024개를 기억한다. SNBT 낱말 종류는 정규식 대신 첫·끝 글자로 가른다(정규식 규칙과 40만 낱말 차분 시험).
- NMS `getUnsafe()` 로 제자리에서 고친 custom_data 는 SNBT 를 다시 써서 견주는 대신 사본과 견준다.
- `getRecipesFor` 는 레시피 천여 개를 부를 때마다 새로 만들었다 → API 모양은 레시피 매니저가 바뀔 때까지 들고, 결과 종류가 다르면 Bukkit 레시피를 만들지 않는다.

| 기능 | Paper | 전 | 후 |
|---|---|---|---|
| `Block#getDrops(이름 붙은 도구)` | 82 | 21,668 | 521 |
| `Inventory#setItem` | 546 | 8,696 | 1,014 |
| `Inventory#getItemInMainHand` | 32 | 883 | 209 |
| 손 아이템 + 메타 | 2,314 | 4,188 | 2,103 |
| `getArmorContents` | 43 | 2,582 | 161 |
| 이름·설명 붙은 아이템 만들기 | 9,227 | 18,208 | 2,932 |
| `ItemStack#serialize` | 2,194 | 15,048 | 2,526 |
| NMS `get(CUSTOM_DATA)` | 19 | 7,854 | 221 |
| `getRecipesFor` | 2,617,969 | 13,355,962 | 515,878 |

## 3. 엔티티 목록과 소환 이벤트

- 엔티티 손잡이 하나를 만들 때마다 자세 배열 복제(`Pose.values()`), 약한 참조, 상자 사본을 만들었다. `Pose.byId` 는 배열 하나를 쓰고, 약한 참조는 엔티티가 하나를 들고
  (`Entity#weakSelf`), 상자는 물을 때 바꾼다.
- 소환 이벤트(`ItemSpawnEvent`·`CreatureSpawnEvent` …) 도중의 엔티티는 아직 레벨 목록에 없다. 그래서 "이 스레드 것이 아니다"로 보아 영속 데이터·속도·NMS 저장이
  예외였다(Paper 는 된다). 목록에 오르기 전이고 지워지지 않았으면 그 레벨을 도는 스레드의 것으로 본다(`EntityWorldApiTest#entityIsWritableInsideItsSpawnEvent`).
- 소환 자체(약 45µs, Paper 29µs)는 이 고침으로 달라지지 않았다.

측정 잡음이 커서 전·후 두 번씩 번갈아 재고 할당량을 함께 적는다.

| 기능 | 전(ns) | 후(ns) | 할당 전 → 후 |
|---|---|---|---|
| `getNearbyEntities(5)` | 9,875 · 5,672 | 3,806 · 3,095 | 13.3KB → 7.7KB |
| 〃 + 위치 읽기 | 14,939 · 4,652 | 5,758 · 3,866 | 15.7KB → 10.2KB |
| `World#getEntities` | 6,170 · 3,670 | 3,544 · 4,267 | 12.2KB → 6.6KB |
| `Entity#getNearbyEntities` | 2,557 · 4,245 | 1,946 · 1,879 | 7.6KB → 4.7KB |
| `getNearbyPlayers` | 4,584 · 6,541 | 3,760 · 3,746 | 13.2KB → 7.7KB |

## 4. 글 보내기, 청크 사본, 이름 읽기

- Adventure 글을 서버 글로 옮길 때 JSON 으로 적었다가 다시 읽었다 → `AdventureTexts` 가 글자·번역 키 마디를 바로 옮긴다. 점수·선택자·NBT·아이템 호버와 플러그인이 만든
  Component 구현은 그 마디째 전처럼 JSON 을 거친다. **결과가 JSON 길과 같아야 한다**: 바꾸면 `AdventureTextsTest`(무작위 글 2만 개)를 돌린다.
  글 호버의 내용이 `{`·`[`·`"` 로 시작하는 맨 글자면 읽는 쪽이 옛 형식으로 다시 읽으므로 그것도 JSON 길로 보낸다.
- `Chunk#getChunkSnapshot` 은 칸 98,304개를 하나씩 읽어 펼쳤다 → 섹션 저장소 사본(`ChunkReadView`, 다른 스레드 읽기용으로 있던 것)을 공개하지 않고 떠서 들고, 읽을 때 한 칸씩 푼다.
  팔레트에는 이제 없는 상태가 남을 수 있어 `contains` 는 칸까지 본다.
- `createBlockData(글)` 은 읽은 결과를 기억하고 복제해 준다(Paper 의 stringDataCache). 하위 클래스 생성자도 한 번만 찾는다.
- 옛 플러그인의 `Material.values()` 다리는 거른 배열을 한 번만 만든다. 소리 이름은 정규식 대신 글자마다 본다(같은 규칙인지 20만 개 차분 시험).
- 도구 찾기(`ItemTools.tool`)는 컴포넌트 맵을 부를 때마다 통째로 해시했다 → 같은 객체면 바로 준다.
- 공기뿐인 구역에 `cave_air` 를 놓으면 `Block#setBlockData` 가 예외였다. 바닐라·Paper 는 조용히 공기로 둔다 → 같게 고쳤다.

| 기능 | Paper(ns) | 전(ns) | 후(ns) | 할당 전 → 후 |
|---|---|---|---|---|
| `Chunk#getChunkSnapshot` | 3,799 | 3,930,388 · 3,947,309 | 11,659 | 2.98MB → 12KB |
| `sendActionBar`(같은 글) | 108 | 10,705 · 8,326 | 390 · 257 | 3.4KB → 52B |
| `sendMessage`(같은 글) | 635 | 61,489 · 14,876 | 1,911 · 1,157 | 4.8KB → 484B |
| `sendMessage`(매번 다른 글) | 1,770 | 29,489 · 14,782 | 5,975 · 10,161 | 5.2KB → 2.4KB |
| 탭 머리글·꼬리글 | 105 | 15,070 · 9,991 | 390 · 184 | 6.7KB → 52B |
| `createBlockData(글)` | 36 | 1,770 · 1,357 | 36 | 1.8KB → 48B |
| `Material.values()` | 5,330 | 30,742 · 57,074 | 1,363 | 22KB → 6KB |

**버린 후보**: `updateCommands`(1.5~4ms)는 접속·권한 변경 때 한 번뿐이다. `Block#getBreakSpeed`(약 1.5~3µs)와 `getTileEntities`(약 40µs, Paper 37µs)는 자주 부르는 곳이 없거나 Paper 와 같다.

## 5. 플러그인 처리기를 거치는 패킷

ViaVersion·TAB 처럼 접속의 netty 파이프라인에 처리기를 다는 플러그인이 있으면 보내는 패킷마다 풀기 → shim → 처리기 → 되돌려 견주기 → 바이트를 거친다.

- 바이트 비교(`WireLink#unchanged`)는 `ByteBufUtil.equals` 대신 NIO 버퍼 비교(벡터 명령)를 쓴다. 고치기 전 네트워크 스레드 표본의 3분의 1이 여기였다.
- 같은 이동 패킷이 보는 플레이어 수만큼 나간다 → 푼 값을 네트워크 스레드마다 256칸에 기억한다. **내용이 기본형뿐인 레코드만**이다(아이템·메타데이터는 만든 뒤 바뀔 수 있다).
- 필드가 숫자·글·enum 뿐인 shim 은 처리기를 지난 뒤 값이 그대로인지만 보면 된다(`PipelineTap#plainValues`). 처리기가 같은 객체의 필드를 리플렉션으로 고치는 일이 흔하므로
  **객체가 같다는 것만으로 넘기면 안 된다**(`editingNumbersInsideTheSamePacketObjectReachesTheClient`).
- `PacketStruct` 는 맵 대신 배열 둘로 든다. 색 글자(`#RRGGBB`)는 `String.format` 없이 만든다.
- 접속한 플레이어에게 `isCustomNameVisible`·`isSilent`·`hasGravity` 를 물으면 "지원하지 않는 기능" 예외였다. CoreProtect 가 플레이어가 죽을 때마다 여기서 실패했다 → 실제 값을 준다.

## 6. 명령 목록 보내기

되살아나거나 차원을 옮길 때마다 명령 목록을 region 스레드에서 만들고, 이벤트를 받는 플러그인이 있으면 다른 스레드의 처리기까지 기다렸다(플러그인 14개에서 한 번에 약 20ms).
이제 Paper 처럼 별도 스레드에서 만들고 이벤트만 전역 스레드에서 부른다. `PlayerCommandSendEvent` 는 언제나 전역 스레드다(전에는 region 틱에서 시킨 때만 그 region 스레드).
두 스레드가 만들므로 나중에 시작한 목록이 이미 나갔으면 앞의 것은 버린다(`Player#sendCommandTree`).

플러그인 14개(EssentialsX·LuckPerms·WorldEdit·WorldGuard·GriefPrevention·TAB·ViaVersion·CoreProtect 등)와 움직이고 캐고 놓고 말하는 봇 15명, 150초 데운 뒤 40초. 컨테이너가 시간대에 따라 1.4배쯤
느려져서 **같은 시간대에 잰 값끼리만** 견준다. 단위는 1초에 쓴 CPU ms.

| 20:00~20:16 UTC | 전체 | 네트워크 스레드 | 게임 스레드 | 틱 P50 · P95 |
|---|---|---|---|---|
| 5절 고치기 전 | 2,013 | 562 | 228 | 6.6 · 15.5ms |
| 5절만 | 1,818 | 362 | 205 | 6.5 · 32.8ms |
| 5·6절 + 청크 좌표 표(다른 PR) | 1,802 | 353 | 204 | 6.6 · 15.5ms |
| Paper | 1,646 | 261 | 268 | 4.0 · 8.7ms |

틱 P95 는 표본이 100틱뿐이라 실행마다 13~33ms 로 흔들린다 — 이 표로는 6절의 효과를 말할 수 없다. 표본으로는 게임 스레드의 명령 목록 몫이 262 중 19에서 0이 됐다.

**고칠 것이 없던 것**(ns, Paper · Furnace): 예약 작업 2만 개를 매 틱 돌리기 하나당 272 · 583, 등록 1,234 · 2,446, 취소 42,151 · 339. `hasPermission` 25~105 · 171~233,
`getEffectivePermissions` 1,398 · 515, 명령 이름 탭 완성 42,307 · 1,953, 인자 탭 완성 104 · 681, 명령 실행 101 · 71. 켜는 시간은 플러그인 14개에서 Paper 34~49초, Furnace 24~29초(호환 껍데기를 새로 만드는
첫 실행은 53~58초).

**남은 차이**(부를 때마다 몇 µs 라 이번에는 두었다): `Inventory#contains` 477 · 6,429, `getContents` 575 · 4,158, `ItemStack#serialize` 1,063 · 19,717, `Entity#setVelocity` 27 · 4,454(바로 패킷을 보내는 값 포함).
