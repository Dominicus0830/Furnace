# 시련 스포너 NMS 다리 (2026-12-20)

플러그인이 `TrialSpawnerBlockEntity.trialSpawner`(또는 `getTrialSpawner()`)로 받는 Paper `TrialSpawner` 를 서버 시련 스포너에 잇는다.
Paper `TrialSpawner` 는 **final** 이라 BaseSpawner 처럼 하위 클래스 보기를 못 만든다. 그래서 몹 행동 보기와 같은 "할당 보기"를 쓴다:
생성자 없이 할당한 객체를 `NmsBoundCalls.bind` 로 서버 쪽 손잡이에 묶고, 필드는 `=> bound` 리다이렉트로 서버 필드에 간다.

## 1단계 (이 PR)
- `TrialSpawnerBlockEntity.trialSpawner` → `NmsTrialSpawners.trialSpawner`(읽기 전용, 블록 엔티티마다 같은 보기).
  Paper 의 `loadAdditional` 은 코덱으로 새 객체를 만들어 필드에 넣지만, 보기 쪽 블록 엔티티는 서버가 싣으므로 그 쓰기는 잇지 않는다(덫).
- `requiredPlayerRange`·`targetCooldownLength`·`isOminous`·`overridePeacefulAndMobSpawnRule` → `=> bound port write`.
  서버 `NamedBlockEntityFields` 가 `TrialSpawner#…` 열쇠를 블록 엔티티가 품은 서버 `TrialSpawner` 객체의 필드로 푼다(`NamedFields`).
- 월드 밖(플러그인이 new 로 만든) 블록 엔티티의 보기는 아직 서버 객체가 없어 `UnsupportedNmsCall`.
- 살아난 Paper 몸통: getTrialSpawner, isOminous, getRequiredPlayerRange, getTargetCooldownLength, overridePeacefulAndMobSpawnRule, canSpawnInLevel,
  removeOminous, TrialSpawnerState 의 두 메서드(+람다). 던지는 메서드 5,111 → 5,102.

## 남은 단계
2. **설정**(`normalConfig`·`ominousConfig`, Paper `TrialSpawnerConfig` 레코드) — **완료(2단계 PR)**: 서버 `NamedBlockEntityFields` 가 설정을 저장 꼴 API NBT 로
   주고받고(서버 `TrialSpawnerConfig.save`·`load` — 기본값은 빠진다, 바닐라 코덱 optionalFieldOf 와 같다), 보기 손잡이가 Paper 코덱(`NmsTrialCodecs`, DFU 라
   따로 떼고 CompatLinkTest 건너뛰기)으로 레코드와 오간다. 서버 값이 그대로면 같은 레코드 객체, 대입하면 서버가 실은 값과 그 레코드를 짝지어 기억한다.
   살아난 몸통: getConfig·getNormalConfig·getOminousConfig·getOminousConfigForSerialization·TrialSpawnerData.reset 등(5,102 → 5,097).
3. **데이터**(`data`, Paper `TrialSpawnerData` — 뿌리 9): 이것도 할당 보기. `cooldownEndsAt`·`nextMobSpawnsAt`·`totalMobsSpawned` 는 bound,
   `detectedPlayers`·`currentMobs`(final Set<UUID>)는 서버 집합의 살아 있는 보기, `nextSpawnData`·`ejectingLootTable` 은 코덱 변환.
   서버 키 `TrialSpawnerData#…` 를 `NamedBlockEntityFields.inner` 에 더한다.
4. **상태·감지**(`stateAccessor`·`playerDetector`·`entitySelector`): stateAccessor 는 블록 엔티티 보기 자신(Paper 와 같다),
   플레이어 감지는 서버 상수(PLAYERS·INCLUDING_CREATIVE_PLAYERS)와 Paper 상수의 짝 표.
