# Bukkit 에서 못 하던 서버 기능

바닐라와 결과가 달라지는 것은 모두 부르거나 켜야만 동작한다.

| 하고 싶은 것 | 방법 | 알아 둘 것 |
|---|---|---|
| 특정 청크만 저장 안 하기 | `World#setChunkSaving(x, z, false)` | 블록·엔티티·POI 를 안 쓴다. 서버가 켜져 있는 동안만 기억한다. 저장 안 하는 청크로 옮긴 엔티티는 다시 올릴 때 사라질 수 있다 |
| 월드마다 다른 틱 속도 | `World#setTickRate(1~10000)`, `resetTickRate()` | 그 월드의 region 틱과 접속자 화면 속도만. 시간·날씨와 전역 스케줄러는 서버 속도 |
| 속성 상한 올리기 | `server().attributeLimits().raise(plugin, Attribute.MAX_HEALTH, 4000)` | 올리기만 된다. 클라이언트는 바닐라 상한으로 잘라 보여 준다. 플러그인이 꺼지면 빠진다 |
| 플레이어마다 청크 전송 속도 | `Player#setChunkSendLimit(틱당 수)` | 느리게만 할 수 있다. 0 이면 서버 설정 |
| 플러그인끼리 값 함께 쓰기 | `server().sharedData()` | 키는 `이름:키`, 쓰기는 넣은 플러그인만, 꺼지면 지워진다, 저장하지 않는다 |
| 종료 코드 정해 끄기 | `server().shutdown(3)` | `/stop` 과 같은 순서로 끈 뒤 그 코드로 끝난다. 다시 켜기는 실행 스크립트가 한다 |
| 프록시 안내문 바꾸기 | `furnace.properties` `proxy-required-message` | Velocity·BungeeCord 둘 다 |
| 시드 알아내기 어렵게 | `furnace.properties` `hide-hashed-seed=true` | 클라이언트가 받는 해시만 섞는다. 구조물 위치로 추측하는 것은 못 막는다 |
| 스폰 보호 지나가기 | 권한 `furnace.spawnprotection.bypass` | 권한 플러그인으로 준 사람만. 안 주면 바닐라처럼 OP 만 |

## 다른 플러그인의 사용자 아이템 알아보기

따로 저장소를 쓰지 않아도 된다. 사용자 아이템 키는 스택에 있으므로 `server().itemBehaviors().keyOf(stack)` 로 어느 플러그인이 만든 것이든 읽는다
(Bukkit 플러그인은 PDC `furnace:custom_item`).

## 만들지 않은 것

- 월드마다 다른 데이터 팩: 바닐라 조합법·태그·레지스트리가 서버 전체 하나라 할 수 없다. 켜져 있는 서버에서 새 팩 읽기는 `server().dataPacks()` 로 된다.
- 로그를 날짜별로 나누기: 이미 된다(바닐라처럼 `logs/날짜-번호.log.gz`).
