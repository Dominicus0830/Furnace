# region 틱 걸개 (2026-12-22, API 빈칸 점검 묶음 라)

Furnace 는 region 마다 따로 틱한다. 이 문서는 플러그인이 그 틱에 끼어들거나 영역 하나의 진행을 바꾸는 길을 정리한다. Paper·Folia 에는 없는 Furnace 전용 API 다.

## 1. region 틱 시작·끝 이벤트

- `RegionTickStartEvent`, `RegionTickEndEvent` (`org.domi.furnace.api.event.server`).
- 그 region 을 돌리는 스레드에서 부른다. 차례: region 작업 큐·지연 작업(region 스케줄러) → **시작** → 월드 진행(예약 틱·습격·청크·엔티티·블록 엔티티) → 플레이어 처리·자동 저장 걸음 → **끝**.
- `/tick freeze` 중에도 부른다. `RegionTick#worldTicking()` 이 거짓이다. sprint lockstep 으로 쉬는 차례, 백업·빈 서버 일시정지로 붙잡힌 차례에는 부르지 않는다.
- 보기 `RegionTick` 은 그 틱 안·그 region 스레드에서만 답한다(끝난 뒤·다른 스레드는 `IllegalStateException`). `world()`·`regionId()`·`worldTicking()` 은 언제든 읽힌다.
- 처리기 안에서는 그 region 이 가진 청크의 블록·엔티티를 곧바로 만진다(`entity.stateNow()` 등, region 작업과 같은 규칙). 다른 region 은 스케줄러로 넘긴다.
- 여러 region 이 동시에 같은 처리기를 부른다. 처리기가 공유하는 상태는 스레드 안전하게 둔다.
- 구독자가 없으면 서버는 flag 읽기 하나만 하고 예전 길만 돈다.

## 2. 엔티티별 늘 활성

- `Entity#setAlwaysTickActive(boolean)`(비동기), `EntityState#setAlwaysTickActive`(주인 스레드).
- 엔티티 활성 범위(Spigot·Paper EAR)에서 그 엔티티를 뺀다. 시뮬레이션 거리 밖의 엔티티를 돌게 하지는 않는다. 저장하지 않는다.
- 활성 범위 설정이 꺼져 있으면(바닐라) 아무 뜻이 없다.

## 3. 틱 구역 (`Furnace#tickZones()`)

- 청크 사각형 하나에 구역을 만들고 `setFrozen`·`setRandomTickSpeed` 로 바꾼다. 주인 플러그인 몫이며 꺼지면 서버가 지운다. 저장하지 않는다.
- **얼리기**는 그 구역만 바닐라 `/tick freeze` 와 같다(`TickRateManager.isEntityFrozen`·`runsNormally` 기준).
  - 멈춤: 청크 틱 전체(무작위 틱·눈·얼음·번개·자연 스폰·inhabitedTime), 블록·유체 예약 틱, 블록 엔티티, 엔티티(사라짐 검사 포함). 엔티티는 지금 서 있는 청크로 판정한다.
  - 계속: 플레이어, 플레이어가 탄(승객의 승객까지) 엔티티, 블록 이벤트, 변경 방송, 빛, 엔티티 추적.
  - 다른 점: 게임 시간은 차원 값이라 멈추지 않는다. 얼린 동안 때가 지난 예약 틱은 풀리면 한꺼번에 돈다. 청크가 틱 범위를 벗어났다 돌아올 때 바닐라가 하는 것과 같다.
- **무작위 틱 속도**: 구역 청크만 게임 규칙 대신 그 값으로 `tickChunk` 를 돈다(0..4096). 겹치면 나중에 만든 구역 값.
- 바꾼 값은 그 구역을 가진 region 의 다음 틱부터 걸린다.

### 진행(step)과 활성 범위

- `TickZone#step(N)`: 얼린 구역을 region 의 틱으로 N 번 돌리고 다시 얼린다(`/tick step` 의 구역판). `stopStepping()` 으로 곧바로 멈춘다. 월드 전체 `/tick freeze` 중에는 세지 않는다.
- `TickZone#setEntityActivationRange(blocks)`: 그 구역 안 엔티티는 종류별 설정 대신 이 거리로 활성을 판정한다. 0 은 늘 활성, `FOLLOW_CONFIG`(-1)는 설정. 활성 범위 기능이 꺼져 있으면 뜻이 없다. 겹치면 나중에 만든 구역이 이긴다.

### 스레드 설계

- 장부(`TickZonesImpl`)는 한 객체 잠금 안에서만 바꾼다. 바꿀 때마다 그 차원의 불변 사본 `TickZoneSet` 을 새로 만들어 `World` 의 volatile 칸에 건다.
- region 틱은 머리에서 그 칸을 한 번 읽고, 그 틱 동안 그 사본만 본다. 잠금이 없고, 한 틱 안에서 구역이 바뀌어 보이는 일도 없다.
- 효과 없는 구역은 사본에 넣지 않는다. 효과가 없으면 사본은 `EMPTY` 이고, region 틱은 예전 술어를 그대로 넘긴다.
- 구역 조회는 구역 수에 비례한다(청크마다 구역 목록 훑기). 수백 개 이하를 생각한 모양이다.

## 시험

`RegionTickHooksTest`(이벤트 차례·스레드·닫힘·정지·처리기 예외·늘 활성), `TickZonesTest`(사본 규칙·API 검사·주인 정리·얼린 구역 안팎 엔티티·예약 틱·inhabitedTime, 풀면 남은 예약이 돎).

## 엔티티별 추적 거리·갱신 간격

- `Entity#setTrackingRange(int blocks)` / `EntityState#setTrackingRange`: 이 엔티티를 플레이어에게 보내는 거리. `-1` 은 서버 기본(종류·설정), `0` 은 보내지 않음. 방송 거리 비율은 곱해지고 플레이어 시야 거리를 넘지 않는다.
- `setTrackingInterval(int ticks)`: 위치·속도 갱신 간격. `0` 은 종류 기본.
- 둘 다 저장되지 않는다. 부르지 않으면 바닐라·Paper 와 똑같이 돈다.
