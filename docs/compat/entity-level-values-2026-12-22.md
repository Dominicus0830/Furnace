# 엔티티·레벨의 남은 작은 값 (2026-12-22)

⑥ 묶음. 앞 묶음은 `entity-common-fields-2026-12-22.md`. 풀린 메서드는 로컬 측정으로 70개(막힌 몸통 2,672 → 2,602)다.

## 게임 규칙(`GameRules`)
같은 날 다른 묶음이 규칙 표와 `register` 까지 다시 써서 그쪽을 쓴다(`docs/feature-parity/context-notes/2026-12-22-rules-loot-tables.md`).

## 서버에 새로 생긴 것
| 값 | 서버 | 관측 |
|---|---|---|
| `ServerPlayer.isChangingDimension` | `Player.changingDimension` | 포털을 건넌 뒤 클라이언트가 위치를 확인할 때까지 피해 없음, 포털 대기 시간 멈춤 |
| 닭·앵무새 `flap…nextFlap` | `Chicken`·`Parrot` 의 같은 이름 | `flap` 진동, 앵무새 날갯짓 소리 |
| `isFlapping` | 박쥐·알레이·팬텀·벡스 | `flap` 진동 |

플러그인 다른 월드 텔레포트(`PlayerList.respawn`)는 Paper 도 `isChangingDimension` 을 켜지 않아 켜지 않는다.

## 나머지
- `ServerLevel.setDefaultSpawnPos` 는 Bukkit `setSpawnLocation` 과 같은 서버 길로 간다.
- `Zombie.babyModifier` 는 Paper 생성자가 만드는 값(0.5, 기본값 배수)이다. 서버 `setBaby` 도 같은 값이다.
- `Parrot.MOB_SOUND_MAP` 36개, `Attribute.sentiment`(설명 글자 색), 풀·잎 색 표(서버는 0 으로 시작)는 값만 채웠다.

## 시험
`EntityLevelValuesShellTest`(전체 껍데기), 서버 `DimensionChangeTest`·`MobGameEventsTest`.
