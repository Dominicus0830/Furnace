# 서버 가상 호출로 보내는 엔티티 메서드 — 바닐라 대조·함정 (2026-12-22)

- **빠져 있던 바닐라 동작:** `Player.giveExperienceLevels` 의 레벨업 소리(`entity.player.levelup`)가 서버에 없었다. 레벨이 5의 배수가 되고 마지막 소리에서 100틱이
  지났을 때 `(레벨 > 30 ? 1 : 레벨/30) * 0.75` 크기로 본인까지 듣는다. 패킷은 `PlayerVitals` 잠금 밖에서 낸다.
- **추상 메서드에 손 몸통 금지:** 바닐라에서 추상인 메서드를 명세에 `@hand` 로 적으면 생성기가 멈춘다("a body would change the class shape"). 하위 재선언에 생성기가 몸통을 쓰는
  방식(`ServerVirtuals`)으로 푼다.
- **`stopRiding` 과 `removeVehicle` 은 다르다:** 살아 있는 엔티티의 `stopRiding` 은 내릴 자리로 옮기고, `removeVehicle` 은 탑승만 끊는다.
- **플레이어 읽기의 함정:** `PlayerVitals.load` 는 `TicksFrozen`·`FallDistance`·`Glowing`·`Invulnerable` 이 없으면 0·거짓으로 되돌린다. `readAdditionalSaveData` 에는
  이 키가 없으므로 지금 값으로 채워야 한다.
- **`attackStrengthTicker`:** 바닐라에서 플레이어 틱만 올린다. 다른 생물은 쓴 값이 그대로 남는 칸이다.
- **명세 줄 자리:** `isSwimming` 처럼 여러 클래스에 있는 이름을 앵커로 쓰면 다른 클래스에 줄이 들어간다("does not declare member" 로 멈춘다).
