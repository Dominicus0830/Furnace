# 다른 차원으로 옮기기·지움 표시·사망 이벤트 (2026-12-22, 엔티티·레벨 열한째 묶음)

## 옮기기

`Entity#changeDimension`·`teleportTo(다른 레벨)` 과 `ServerPlayer#changeDimension` 을 서버의 차원 이동에 이었다. 이벤트·승객·리드는 서버가 포털에서 쓰는 길과 같다.

- **닿는 것은 조금 뒤다.** 목적지 구역이 다른 스레드에 있어서, 부른 쪽이 돌아온 뒤에 도착한다. `postDimensionTransition` 은 도착한 뒤 목적지 구역에서 부른다.
  Paper 는 돌아오기 전에 이미 도착해 있다.
- **객체가 바뀌지 않는다.** Paper 는 새 엔티티 객체를 주고 옛 객체를 지운다. 여기서는 같은 객체가 옮겨 간 엔티티를 가리키므로 받은 값을 그대로 쓰면 된다.
- 종류마다 다른 뒷일은 서버 엔티티가 스스로 한다(`Entity.beforeDimensionChange`·`afterDimensionArrival`). 그래서 진짜 포털로 갈 때도 같다.

| 종류 | 바닐라가 하는 일 |
|---|---|
| 주민·떠돌이 상인 | 떠나기 전에 거래를 닫는다 |
| 아이템 | 도착하면 둘레의 같은 아이템과 합친다 |
| TNT | 도착하면 `usedPortal`. 터질 때 네더 포털 칸을 부수지 않는다. 명령으로 옮긴 TNT 는 아니다 |

앞의 둘과 TNT 는 서버에 빠져 있던 동작이다.

## 지움 표시

- `Entity#setRemoved(이유[, 원인])`: 하위 종류의 `remove` 를 거치지 않는다. 원인을 줄 때만 이벤트를 낸다.
- 이 객체로 지운 뒤 `getRemovalReason()` 을 물으면 "엔티티가 없다"고 던졌다. 이제 지운 이유를 준다.
- 방금 지운 엔티티를 원인으로 단 게임 이벤트도 받는다(부서진 갑옷 거치대의 `entity_die`).

## 사망 이벤트

- NMS 몸통(`ArmorStand#kill`·`brokenByPlayer`, `LivingEntity#dropAllDeathLoot`)이 부르는 `CraftEventFactory.callEntityDeathEvent` 는 `NmsDeathEvents` 다.
  서버가 스스로 죽이는 엔티티의 사망 이벤트는 여기를 거치지 않는다.
- **사망 소리:** Paper 의 `shouldPlayDeathSound`·`setDeathSound`·갈래·크기·높이 열 개가 Bukkit 에도 없던 빈칸이었다. Furnace 이벤트에 `DeathSound` 를 넣고 이었다.
  몹과 플레이어 모두 바꾸거나 끌 수 있다.

## 어깨의 몹

접속한 플레이어의 칸(`SynchedEntityData`) 보기는 틱마다 새로 뜬다. 어깨 칸을 그 보기로 읽으면, 내려놓은 앵무새가 같은 틱에 아직 어깨에 있는 것으로 보여 한 마리가 더
생긴다. 그래서 어깨 메서드 네 개는 서버의 지금 값을 바로 읽고 쓴다. 나머지 플레이어 칸 쓰기는 전처럼 던진다.

`ServerLevel#addWithUUID`·`addDuringTeleport` 도 열었다. 플레이어를 `addDuringTeleport` 로 넣는 것은 던진다.

## 함께 고친 몹 소리

사망 소리를 견주다 찾았다. 1.21.1 바이트코드의 재정의를 모두 훑어 빠진 것을 넣었다.

- 크기: 소·늑대·오징어 0.4, 엔더 드래곤 5.0(전에는 1.0)
- 갈래: 가스트·팬텀·엔더 드래곤은 적대, 떨어진 아이템·경험치 구슬은 환경, 번개는 날씨
- 때리는 소리: 판다·아홀로틀·살인 토끼
- 주변 소리: 피글린은 쉴 때만, 죽은 척하는 아홀로틀은 내지 않는다. 브리즈는 클라이언트가 스스로 내므로 서버는 보내지 않는다(전에는 두 번 들렸다)

## 남긴 것

- `Entity#restoreFrom` 과 하위 넷: Paper 는 옛 객체와 새 객체가 함께 있는 동안 부른다. 여기는 객체가 하나라 같은 자리를 만들 수 없다.

시험: `DimensionShellTest`(`ShimDimensionProbe`), `DimensionArrivalTest`, `MobSoundParityTest`, `MobDeathEffectsTest`, `BukkitDeathDropsTest`.
