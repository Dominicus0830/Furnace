# 월드 밖 NMS 엔티티끼리의 탑승 (2026-12-04)

근거: Paper 1.21.1 패치 소스 `Entity#startRiding(entity, force)`·`removePassenger`·`ejectPassengers`, `CraftEntity#addPassenger/removePassenger/eject/teleport`.

## 확인한 Paper 규칙
- Bukkit `addPassenger` 는 늘 `startRiding(vehicle, true)`(강제). 강제 경로의 거절은 ① 이미 그 탈것, ② `couldAcceptPassenger()`(1.21.1 은 `Entity` 한 곳에만 있고 늘 참), ③ 탈것 사슬에 자기가 있음. `canRide`·`canAddPassenger`(종류별 규칙)는 강제 없을 때만 본다.
- `VehicleEnterEvent`·`EntityMountEvent`·`VehicleExitEvent`·`EntityDismountEvent` 는 전부 `if (this.valid)` 안에서만 낸다. **월드 밖 엔티티는 valid 가 아니라 탑승·내림 이벤트가 없다**(앞선 노트의 "가정"을 바로잡는다).
- 승객이 이미 타 있으면 먼저 내리고(`stopRiding`) 태운다. `ejectPassengers` 는 뒤에서부터. `teleport`: 승객이 있으면(탈것) 거짓, 타 있으면 내린 뒤 옮긴다.
- `saveWithoutId`: 탄 승객은 `Passengers` 목록에 승객마다 `saveAsPassenger` 한 NBT(저장 안 하는 것은 빼고)를 탄 순서로. 탄 엔티티 자신의 `save` 는 거짓.

## 구현
- 서버 변경 없음. 월드 밖 엔티티끼리의 연결(`vehicle`·`passengers`)은 이미 shim 의 `Detached` 에 있었고(loadEntityRecursive), 넣을 때 서버가 묶음째 강제로 태운다(자세도 그때 서기로 맞춘다). 이번에 Bukkit 길(`DetachedEntityHandle` 의 RIDE 정책)과 shim `startRiding(force)`·`stopRiding`·`ejectPassengers` 가 같은 표를 바꾼다. 두 엔티티의 목록을 함께 바꾸므로 전역 잠금 `Detached.LINKS` 하나로 묶는다(그 안에서 다른 잠금을 잡지 않는다).
- `Compat.entity(핸들)` 가 아직 월드에 없는 핸들이면 그 엔티티의 Bukkit 객체를 그대로 준다(`getPassengers().get(0) == 만든 객체`).

## 남은 빈칸(분명한 오류)
- 강제 없는 `startRiding(v)`(NMS 직접 호출): `canRide`(웅크리기·`boardingCooldown`)·`canAddPassenger`(종류별) 규칙이 서버에 있어 월드 밖에서는 아직 못 한다 — `UnsupportedNmsCall`.
- 월드 밖과 월드 안 엔티티 사이의 탑승: 같은 이유로 `UnsupportedFeature`.
- 내릴 때 Paper 가 승객에 거는 `boardingCooldown = 60` 은 월드 밖에서는 기록하지 않는다(강제 태우기에는 영향 없음, 넣은 뒤 60틱 동안 강제 없는 태우기만 달라질 수 있다).
- 월드 밖에서 태운 승객의 `getPose`는 넣을 때 서버가 서기로 맞추므로 넣기 전에는 이전 자세로 보인다.
