# BaseSpawner 껍데기 ↔ 서버 연결 설계 (2026-12-19)

목표: 플러그인이 `MinecartSpawner.getSpawner()`(이어서 `SpawnerBlockEntity.getSpawner()`)로 받은 `BaseSpawner` 를 Paper 1.21.1 과 같게 쓴다. 기준은 Paper 1.21.1 바이트코드.

## 1. Paper 쪽 모양 (javap)
- 공개 필드 11: `spawnDelay`·`minSpawnDelay`·`maxSpawnDelay`·`spawnCount`·`maxNearbyEntities`·`requiredPlayerRange`·`spawnRange`(int 7) + `nextSpawnData`(SpawnData) + `spawnPotentials`(SimpleWeightedRandomList<SpawnData>). 비공개 `spin`·`oSpin`·`displayEntity`·`tickDelay` 는 클라이언트 몫(`getSpin`·`getoSpin`·`getOrCreateDisplayEntity`·`clientTick` 은 서버에서 의미 없음 — 바닐라 서버도 안 부른다).
- 공개 메서드: `setEntityId(EntityType,Level,RandomSource,BlockPos)`·`isNearPlayer`·`serverTick(ServerLevel,BlockPos)`·`delay`·`load`·`save`·`onEventTriggered`·`setNextSpawnData`·추상 `broadcastEvent`.
- 값 클래스: `SpawnData`(record: CompoundTag, Optional<CustomSpawnRules>, Optional<EquipmentTable>), `CustomSpawnRules`(InclusiveRange<Integer> 둘), `InclusiveRange`, `EquipmentTable`, `SimpleWeightedRandomList`·`WeightedRandomList`·`WeightedEntry`(+`Wrapper`)·`Weight`. 얇은 껍데기 세계에는 이 클래스가 없다(전부 spec `ref` 로 열어야 한다).

## 2. 서버 쪽 모양
`server.block.entity.BaseSpawner` — 정수 7개(패키지 비공개 필드), `SpawnData(NbtCompound entity, int[4] lightLimits, NbtCompound customRulesRaw, Object equipment)`, 후보는 `List<Weighted(SpawnData,int weight)>`. 수레는 `MinecartSpawner.spawner()`, 블록 엔티티는 스포너 블록 엔티티의 같은 객체. 서버 `serverTick` 은 바닐라 난수 순서를 따른다(손대지 않는다).

## 3. 결정
1. **정수 7개**: 서버가 틱마다 바꾸는 값(`spawnDelay`)이라 껍데기 사본 금지 → 필드 리다이렉트 `=> NmsEntityFields.spawnerInt read=owner write`. 연결된 객체면 서버 값(주인 스레드에서), 플러그인이 `new BaseSpawner(){…}` 로 만든 객체면 손 클래스가 가진 Paper 기본값(20·200·800·4·6·16·4) 칸에 읽고 쓴다. 두 갈래를 한 접근자가 가른다(서버 쪽 `OnSpawner` 편집 레코드 한 개, op 문자열).
2. **메서드**: `isNearPlayer`·`setEntityId`·`delay`·`serverTick`·`onEventTriggered`·`setNextSpawnData`·`load`·`save` 는 연결된 객체면 서버 `BaseSpawner` 로, 아니면 Paper 몸통(손 클래스가 같은 필드를 읽게 하면 그대로 돈다). `broadcastEvent` 는 추상이라 하위 클래스 몫.
3. **객체 필드 `nextSpawnData`·`spawnPotentials`**: 읽을 때 서버 값을 껍데기 값으로 변환한다(`SpawnData`↔`SpawnData`: NbtCompound↔CompoundTag, `int[4]`↔`CustomSpawnRules`, 장비 원본↔`EquipmentTable`; `List<Weighted>`↔`SimpleWeightedRandomList`). 쓸 때는 반대로 변환해 서버에 넣는다. 껍데기 `CompoundTag` 는 사본이라, 플러그인이 `getEntityToSpawn().putString("id",…)` 처럼 읽은 태그를 고치면 서버에 안 닿는다 → 변환 때 태그를 **쓰기 통과 지도**(`HashMap` 하위 — 바뀔 때마다 서버 `setNextSpawnData` 로 통째 되씀, 중첩 묶음도 같은 방식)로 감싼다. 이 부분이 이 연결의 가장 큰 일이라 마지막 단계로 둔다.
4. **연결 단위**: 스포너마다 같은 껍데기 객체(`NmsLinkedSpawner extends BaseSpawner`, 서버 스포너와 1:1, 수레/블록 엔티티 약한 지도) — 플러그인이 `getSpawner() == getSpawner()` 를 기대한다.
5. **월드 밖 수레**: 서버 객체가 없다 → `furnaceDetachedOp` 와 같은 갈래(만들 때 기록·넣을 때 재생). 단계 1 은 월드 안 수레, 월드 밖은 기록·재생을 같이 한다.

## 4. 단계
1. 정수 7개 + 메서드 + `MinecartSpawner.getSpawner`(월드 안/밖) + 시험.
2. 값 클래스 `ref`·변환(`SpawnData`·`CustomSpawnRules`·`EquipmentTable`·가중 목록) + `nextSpawnData`·`spawnPotentials` 읽기·쓰기.
3. 쓰기 통과 태그 지도.
4. `SpawnerBlockEntity.getSpawner`(같은 껍데기, 블록 엔티티 편집 통로).

## 5. 확인할 함정
- `NamedFieldsSpecTest`·필드 짝 증명 관문: 서버 정수 필드가 패키지 비공개라 `OnSpawner` 로 가야 한다(직접 `=> server` 줄 불가).
- 서버 `SpawnData` 에는 `equipment` 가 원본 객체로만 있어 `EquipmentTable` 변환은 서버 쪽 해석 구조 확인이 먼저다.

## 6. 진행(2026-12-20)
- 1·2단계: PR 1178·1210. **3단계**(PR 1224): `NmsWatchedTags`(쓰기 통과 `CompoundTag`) — `nextSpawnData`·`spawnPotentials` 가 돌려준 `entityToSpawn` 태그를 고치면(중첩 묶음 포함) 서버 스포너에 통째로 되쓴다. 서버 값이 그대로면 같은 `SpawnData` 객체, 바뀐 뒤의 옛 객체는 끊어진 사본(되쓰지 않는다). 한계: `ListTag` 안 묶음 수정, `put` 한 뒤 플러그인이 계속 쥔 원래 묶음 수정은 반영 안 됨.
- **4단계**: `SpawnerBlockEntity.getSpawner()` — 같은 `NmsLinkedSpawner`(`Host` 로 수레·블록 엔티티 공용). 월드의 보기는 `ChunkInternals.blockSpawnerOpNow` 로 서버 블록 엔티티의 스포너에(주인 region), 떨어진 것은 `NmsDetachedSpawners` 가 든 저장 꼴을 읽고 고친다(정수 칸·다음 스폰 데이터·후보·save/load; 근처 플레이어·틱·지연·종류·이벤트는 UnsupportedNmsCall). 넣으면(`addAndRegisterBlockEntity`) 서버로 간다. 다음 스폰 데이터를 바꾸면 서버가 블록 갱신을 보낸다(바닐라 setNextSpawnData 와 같음).
