# 종류마다 재정의하는 엔티티 메서드를 서버 가상 호출로 보내기 (2026-12-22)

## 문제
바닐라 엔티티는 `addAdditionalSaveData`(88곳)·`readAdditionalSaveData`(96곳)·`aiStep`(42곳)·`customServerAiStep`·`baseTick`·`jumpFromGround` 를 종류마다
재정의한다. Paper 몸통을 복사하려면 그 종류의 모든 필드가 껍데기 세계에 있어야 해서 거의 다 던지고 있었다. 그런데 그 일은 서버 엔티티의 같은 재정의가 이미 한다.

## 해법
어느 클래스의 것이든 몸통은 "서버 엔티티의 가상 메서드 한 번"이다. 종류는 서버의 가상 호출이 고른다.

1. **몸통이 있는 메서드**(`baseTick`·`aiStep`·`jumpFromGround`·`customServerAiStep`·`stopRiding(Z)`·`removeVehicle`): 손 몸통은 맨 위 클래스에만 둔다.
   `ShellMerge` 가 하위 재선언을 빼므로 하위 클래스도 이것을 물려받는다.
2. **바닐라에서 추상인 메서드**(저장·읽기): 맨 위에 손 몸통을 둘 수 없어 생성기(`ServerVirtuals`)가 재선언마다 `Entity.furnaceAddAdditional·furnaceReadAdditional`
   부름을 몸통으로 쓴다.
3. **Paper 몸통과 섞지 않는다**: 복사한 하위 몸통이 상위로 올라가다 서버 호출을 만나면 같은 일을 두 번 한다. 위 두 방식 모두 하위 몸통 복사를 막는다.

조작은 `EntityEdit.SaveAdditional`·`ReadAdditional`·`VirtualCall`·`StopRiding(취소 못 함, 끊기만)`. 월드 밖 엔티티의 저장·읽기는 샌드박스 엔티티에서 하고, 읽기는
기록했다가 월드에 넣을 때 다시 돌린다.

## 플레이어
서버 플레이어는 서버 `LivingEntity` 의 하위가 아니고 저장이 한 덩어리다.

- 저장: 전체 저장에서 `Entity#saveWithoutId` 가 적는 키를 뺀다.
- 읽기: 접속 때 읽는 길(`PlayerDataReload`)을 쓴다. 그 길은 낙하 거리 같은 공통 키도 읽어 없으면 기본값으로 되돌리므로, 공통 키는 지금 값으로 채워 넣는다.
- `aiStep`·`jumpFromGround`·`baseTick`: 서버 플레이어의 틱은 이 단위로 나뉘지 않는다. `UnsupportedNmsCall` 로 던지고, `Player` 의 재선언도 껍데기로 남겨
  "됨"으로 세지 않는다(`ServerVirtuals.staysShell`).
- 필드: 서버 표 `PlayerNamedFields` 가 바닐라 필드 이름을 서버 값에 잇는다. 플레이어의 `fallDistance`·`tickCount`·`portalCooldown`·`invulnerable`·
  `absorptionAmount` 등 전에는 던지던 엔티티 공통 필드도 여기서 된다. 서버가 스스로 정하는 값(방향·땅 닿음)의 쓰기는 이름을 밝혀 던진다.

## 결과 (로컬)
- 던지는 메서드 3,431 → 3,125(−306). 그중 하위 재선언을 뺀 것이 52개라 전체 수도 57,494 → 57,442 로 줄었다.
- 시험: `o3/EntityVirtualsShellTest`(`ShimEntityVirtualsProbe`).

## 남은 것
- `die`·`actuallyHurt`(전투 기록 `combatTracker`), `finalizeSpawn` 몇 종류, `mobInteract` 몇 종류, `registerGoals`(목표 필드).
- 접속한 플레이어의 `stuckSpeedMultiplier`·`xRotO`·`yBodyRot` 등 서버 플레이어가 들지 않는 값.
