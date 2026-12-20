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
3. **데이터**(`data`, Paper `TrialSpawnerData`) — **완료(3·4단계 PR)**: 또 하나의 할당 보기(`TrialSpawnerData` 는 ref 줄 — class 줄이면 "손 shim 의 인스턴스 필드"로
   봐 나머지 Paper 몸통이 죽는다). `cooldownEndsAt`·`nextMobSpawnsAt`·`totalMobsSpawned` 는 bound, `detectedPlayers`·`currentMobs` 는 살아 있는 UUID 집합 보기
   (`NmsUuidSetView` — 읽기는 서버 집합 사본, 바꾸기는 새 내용을 서버에), `nextSpawnData` 는 Paper SpawnData 코덱 + 쓰기 통과 태그(`NmsLinkedSpawner.watched` —
   Paper getOrCreateNextSpawnData 는 칸에 넣은 뒤 다시 읽어 돌려주고 setEntityId 가 그 태그를 고친다), `ejectingLootTable` 은 이름 ↔ ResourceKey.
   서버가 쓰지 않는 칸(spin·oSpin·displayEntity)과 위치 시드 캐시 dispensing 은 보기 자기 필드(명세 선언 줄).
4. **상태·감지** — **완료(3·4단계 PR)**: stateAccessor 는 블록 엔티티 보기 자신, entitySelector 는 Paper 가 늘 넘기는 SELECT_FROM_LEVEL(서버엔 칸 없음 —
   NamedFieldsSpecTest 의 VIEW_ONLY), playerDetector 는 서버 PLAYERS·INCLUDING_CREATIVE_PLAYERS ↔ Paper NO_CREATIVE_PLAYERS·INCLUDING_CREATIVE_PLAYERS.
   그 밖의 감지(시험용 SHEEP·플러그인 람다)는 서버가 못 해서 UnsupportedNmsCall.
   플러그인이 new 로 만든 TrialSpawner·TrialSpawnerData 는 묶이지 않아 자기 필드로 돈다(Paper 생성자·코덱이 살아난다).
   던지는 메서드 5,097 → 5,079.

## 남은 것
- spawnMob(Entity.spawnedViaMobSpawner 필드), tickServer·tickAndGetNext(spawnMob 에 막힘), applyOminous·resetAfterBecomingOminous(Mob.dropPreservedEquipment),
  emitParticles(TrialSpawnerState.particleEmission) — 엔티티 갈래의 뿌리.
- 월드 밖 블록 엔티티의 보기(저장 꼴 편집 — 스포너 블록 4단계와 같은 길).
