# 죽음 처리·엔티티 이벤트·번호 바꾸기 (2026-12-22, ⑨ 묶음)

Paper 몸통 약 50개가 세 자리 때문에 막혀 있었다: `LivingEntity#die`, `Entity#setId`, `Entity.packetPositionCodec`.

## 1. `LivingEntity#die(DamageSource)`
- 몸통을 옮기지 않고 서버의 죽음 처리 한 번으로 보낸다(`EntityEdit.Die` → 서버 `LivingEntity.dieFrom`, 접속한 플레이어는 `PlayerVitals.dieFrom`).
  손 몸통은 맨 위 `LivingEntity` 에만 있고, 하위 클래스가 다시 선언한 `die`(주민·습격 몹·늑대·플레이어 …)는 서버 쪽 가상 호출이 고른다.
- 원인·직접 엔티티·위치는 부른 이가 준 것만 보인다. 다른 피해를 처리하는 도중에 불러도 바깥 피해의 정보가 섞이지 않고, 끝나면 되돌린다.
- 체력은 건드리지 않는다. 이미 죽은 몹이면 아무 일도 없다. 플레이어는 Paper `ServerPlayer.die` 에 그 검사가 없어 부른 만큼 돈다.
- 월드 밖 엔티티는 `UnsupportedNmsCall`.

### 함께 고친 것
1. **NMS `setHealth(0)`**: Bukkit `setHealth(0)` 으로 보내 곧바로 generic 원인으로 죽였다. 바닐라·Paper 의 NMS 쪽은 값만 바꾸고 죽음은 `die` 가 맡는다.
   그대로 두면 `setHealth(0); die(원인)` 순서로 부르는 코드에서 원인이 바뀌고, 플레이어는 사망 이벤트가 두 번 났을 것이다. NaN 은 Paper 처럼 최대 체력이다.
2. **플러그인이 직접 죽인 몹의 사망 소리**: Paper 는 사망 이벤트 뒤 `playDeathSound` 에서 소리를 내므로 피해를 거치지 않은 죽음(`setHealth(0)`, `die`)에도 소리가 난다. 서버는 피해로 죽을 때만 냈다.

## 2. 엔티티 이벤트
`handleEntityEvent` 25개가 몸통 그대로 살아난다. 3번은 바닐라 순서대로 체력 0 → `die(generic)` 이다. 나머지는 클라이언트 모양 값이라 보기나 서버 칸에 적힌다.

## 3. 번호 바꾸기와 `recreateFromPacket`
- `setId` 는 아직 월드에 없는 엔티티만 바꾼다. 월드에 넣은 뒤에도 그 번호다. 플러그인이 만든 가짜 플레이어도 되고 Bukkit `getEntityId` 도 같은 번호를 준다.
- 월드에 있는 엔티티와 접속한 플레이어는 거절한다(`UnsupportedNmsCall`). 서버의 추적 표가 번호로 찾는다. 같은 번호를 다시 쓰는 것은 된다.
- `packetPositionCodec` 은 클라이언트가 이동 패킷을 풀 때만 쓰는 기준 자리라 엔티티 보기가 든다. Paper 서버도 처음 값에서 바꾸지 않는다.

## 4. 남긴 것
- `Warden#handleEntityEvent`(포효 애니메이션 값), `Player#handleEntityEvent`(`completeUsingItem`).
- 플레이어 떨구기는 피해로 죽을 때와 같이 접속 처리기를 한 번 거친다. `die` 바로 다음 줄에서 인벤토리를 보면 아직 차 있을 수 있다(Paper 는 곧바로 빈다).

## 5. 시험
- `EntityDeathShellTest`(`ShimEntityDeathProbe`): 소·주민·돼지·늑대·플레이어에게 Paper 몸통을 실제로 부르고, 추가 패킷으로 네 종류를 되만든다.
- `MobDeathEffectsTest.dieFromCarriesItsSourceAndCanBeCancelled`, `PlayerVitalsTest.rawHealthAndDirectDeathAreSeparate`(서버).
