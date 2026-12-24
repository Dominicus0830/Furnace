# 저장 파일·패킷을 바닐라에 맞춤 (장면 대조가 찾은 차이)

- 속성: 바닐라 `AttributeMap` 은 `getAttribute` 한 것만 인스턴스를 만든다. 저장·전송은 그것뿐이고 `getAttributeValue` 는 만들지 않는다. Furnace 는 `AttributeInstance.present` 로 흉내 낸다. 틀(`createAttributes`) 뒤 `supplierDone()`. 새 코드가 바닐라의 `getAttribute` 자리를 옮길 때는 `materialize()` 를 부른다(값 쓰기는 저절로 된다). 플러그인이 보는 `snapshot()` 은 전부 그대로.
- 플러그인이 `getAttribute` 만 한 속성은 Paper 처럼 만들지 않는다(무시해도 되는 차이).
- 효과 수정자는 바닐라가 permanent 라 플레이어 파일에도 저장한다. 장비·달리기·위치 효과는 transient.
- 모든 생물·플레이어가 `Brain:{memories:{}}` 를 적는다.
- `DoubleTag`/`FloatTag.valueOf` 는 -0.0 을 0.0 으로 바꾼다.
- 각도 변환: 바닐라의 `atan2(..) * 180F / (float) Math.PI` 는 double 상수 57.2957763671875 로 곱한다. Java 로 `x * 180.0F / (float) Math.PI` 를 쓰면 90.0 대 89.99999 로 갈린다. `x * (double) (180.0F / (float) Math.PI)` 로 쓴다.
- 옛 Furnace 파일(속성 전부, Brain 없음)은 읽은 속성을 전부 그대로 다시 저장한다(`SaveFileVanillaTest`).

- 패킷: 페어링 속성도 만들어진 것만. 배열 값 메타데이터(갑옷 거치대 자세 = `Rotations`)는 내용으로 견줘야 기본값이 안 나간다. 바닐라 `handleUseItemOn` 은 블록 갱신 패킷만 보낸다(블록 엔티티는 청크 방송이 한 번 보낸다) — 플러그인이 취소했을 때만 블록 엔티티까지.

## 고치지 않고 남긴 것
- `previousPlayerGameType`: 바닐라 1.21.1 `changeGameModeForPlayer` 는 이전 모드를 바꾸지 않아 파일에 안 적지만, Paper 는 직전 모드를 넘긴다(Paper 133 바이트코드 확인). 플러그인 `getPreviousGameMode` 가 보는 값이라 Paper 를 따른다.
- 바닐라 `ServerPlayer.updatePlayerAttributes` 의 창조 모드 거리 수정자(블록 +0.5, 엔티티 +2.0)가 Furnace 에 없다. 플러그인이 보는 값이 바뀌므로 따로 판단.
