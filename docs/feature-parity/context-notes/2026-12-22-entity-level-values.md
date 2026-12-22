# 게임 규칙·날갯짓·차원 이동 표시 (entity-level-values) — 2026-12-22

- `isChangingDimension` 은 `ServerPlayer.isInvulnerableTo` 에서 피해 종류를 가리지 않는다. 그래서 확인 전에는 `/kill` 도 듣지 않는다.
- 이 표시를 켜는 곳은 `ServerPlayer.changeDimension` 하나다. 플러그인 월드 이동은 `PlayerList.respawn` 이라 켜지 않는다.
- `Entity.applyMovementEmission` 의 `flap` 진동은 `isFlapping` 을 덮은 몹만 낸다. 서버에는 벌만 있었다. 닭·앵무새는 `flyDist > nextFlap`, 박쥐·팬텀·벡스는 틱 나머지, 알레이는 공중에 있는 매 틱이다.
- 앵무새 `flapSpeed` 는 탈것(어깨가 아니라 보트 같은 것)에 탔을 때도 땅처럼 줄고, 닭은 탈것을 보지 않는다.
- DFU 대역(`src/dfu`)에 `DynamicLike`·`OptionalDynamic` 을 더했다. `Dynamic` 은 진짜처럼 `DynamicLike` 를 상속한다.
- 명세 `ref` 블록에는 상수(`이름 = 식`)를 쓸 수 없다. 정적 필드 하나만 채울 클래스는 `class` 로 적는다(`GrassColor`).
- `ref` 로 적은 열거형 중 바닐라가 추상인 것(상수마다 몸통)은 서명 관문에 "shim 만 final" 로 걸린다. 기준선에 `AxisCycle` 과 같은 이유로 한 줄 넣는다. 서명 관문은 클라우드에서도 표가 캐시에 있으면 7초면 돈다: `:vanilla-extract:signatureGate`.
