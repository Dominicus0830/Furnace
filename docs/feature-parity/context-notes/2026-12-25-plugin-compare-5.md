# 플러그인 기능 비교 5차 (남은 42개, 2026-12-25)

도구는 `tools/plugin-compare`. 이번에 비교 항목에 플러그인 채널(custom_payload)을 더했고, 각본에 `register`·`payload` 걸음을 넣었다.

## 고친 것 (모두 일반 호환 수정)
- 웅크리고 클릭: interact 패킷의 "웅크림" 값을 바닐라처럼 플레이어에 반영(ClickMobs 류가 `isSneaking()` 을 본다).
- 탈 때 위치: 플레이어가 아닌 탈것도 타는 즉시 위치를 맞춘다(GSit 눕기).
- `PlayerData`: 겉모습 설정·어깨 위 엔티티 칸을 채웠다.
- Spigot 이름 필드: 같은 난독 이름이 상위 클래스에도 있을 때 형까지 보고 고른다.
- PDC: 콜론 없는 키를 그대로 읽고 쓴다, `getRaw()` 지도 추가(NBTAPI).
- DataFixers: 3953(1.21) 도 받는다.
- 플러그인 설정 YAML: Bukkit 처럼 목록 `-` 를 키와 같은 칸에 쓴다.
- 옛 `org.bukkit.util.Consumer` 서술자 호출을 `java.util.function.Consumer` 로 바꾼다(Paper Commodore 와 같은 규칙).
- `Command.broadcastCommandMessage(String)` 가 예외 대신 Component 판을 부른다.
- 플러그인 명령은 바닐라 명령만 덮는다. Paper 의 Bukkit 서버 명령(tps·mspt·version·plugins·reload·timings)은 `플러그인:이름` 으로만 올라간다(Brigadier 등록 경로도).
- 내림 이벤트 안에서 플러그인이 플레이어를 옮기고 탈것을 지우면 옮긴 자리에서 내린다(GSit 계단에서 일어서기).

## 남은 차이
- `World#getSpawnLocation`: 네더·엔드도 오버월드 스폰을 돌려준다. Paper 는 월드마다 따로 갖는다(dynmap 표시에서 보임).
- 아주 옛 아이템(1.12.2, 데이터 버전 1343)은 변환하지 않는다. 변환기 하한이 1452(1.13)라 NBTAPI 의 LegacyItemTest 하나가 실패한다.
