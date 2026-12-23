# 블록 모양·구조물·바이옴 원천을 바닐라와 같은 클래스로 (2026-12-23)

| 플러그인이 하는 일 | 되는 것 | 알아 둘 점 |
|---|---|---|
| `VoxelShape`·`CollisionUtil` 의 충돌 계산 | Paper 가 더한 빠른 계산(격자 합치기, 상자 캐시, 선분 자르기)까지 Paper 와 같은 코드로 | 전에는 손으로 옮긴 일부만 있었다 |
| `Registries.STRUCTURE` 에서 구조물 꺼내기 | `JigsawStructure`·`NetherFortressStructure` 같은 진짜 클래스. `instanceof` 와 설정 읽기가 된다 | 생성은 전과 같이 서버가 한다. Paper 몸통으로 조각을 뽑아도 서버와 같은 자리·상자다(34종, 청크 102곳 대조) |
| `Registries.TEMPLATE_POOL`·`NOISE`·`DENSITY_FUNCTION`·`NOISE_SETTINGS`·`MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST` | 서버가 읽은 정의가 그대로 들어 있다. 데이터 팩이 바꾸거나 더한 것도 보인다 | 전에는 `Missing registry` 로 던졌다 |
| `Registries.CHAT_TYPE` 과 `ChatType.bind(…)` | 바닐라 채팅 종류와 데이터 팩이 더한 것. 보낸 사람 이름을 넣은 채팅 글을 만든다 | 전에는 `Missing registry: chat_type` 으로 던졌다 |
| `Registries.WORLD_PRESET`·`FLAT_LEVEL_GENERATOR_PRESET`·`ENCHANTMENT_PROVIDER`·`LEVEL_STEM` | 바닐라 내장 값, 차원 줄기는 도는 월드의 차원 종류와 생성기 | |
| `ChunkGenerator.getBiomeSource()` | `MultiNoiseBiomeSource`·`TheEndBiomeSource`·`FixedBiomeSource`·`CheckerboardColumnBiomeSource` | 플러그인 바이옴 공급자가 있는 월드는 그 밑의 원래 원천이다 |
| 데이터 팩이 새 노이즈 설정으로 차원을 정의한 월드의 `randomState()`·`generatorSettings()` | 팩의 설정으로 계산한다 | 전에는 `unknown noise settings` 로 던졌다 |
| `TagType.skip` 과 NBT 건너뛰기, `Axis`·`Divisor`, `OwnableEntity.level()` | Paper 와 같다 | |

## 바이옴 원천에 묻기

기후가 두 바이옴에서 똑같이 먼 칸이 드물게 있다(네더 4,000칸 가운데 1칸). 바닐라는 그 스레드가 바로 앞에 고른 바이옴을 남기므로 묻는 차례에 따라 답이 다르다.
그 월드의 기후 표본기(`randomState().sampler()`)로 물으면 서버 생성기가 고른 바이옴을 준다. 요새 자리를 정할 때도 이 값을 쓰므로 플러그인이 보는 요새 자리와 실제 자리가 같다.
플러그인이 만든 표본기로 물으면 Paper 몸통이 그 표본기로 계산한다.

## 열거형

- 상수마다 몸통이 있는 열거형(`SupportType`, `DragonRespawnAnimation` 등 8개)은 Paper 처럼 추상 클래스가 된다. 상수 하나를 만들다 던지면 까닭을 기록하고 열거형 초기화가 실패한다.
- 손으로 쓴 열거형이 Paper 와 같은 필드를 모두 들면 Paper 생성자도 그대로 옮긴다. 상수를 리플렉션으로 더하는 플러그인만 부른다.

## 남은 것

- 필드가 모자란 손 열거형(`Rotation`, `Mirror`, `Tilt`, `VaultState`, `EquipmentSlot` 등)의 생성자는 던진다. 상수를 새로 만드는 플러그인만 만난다.
- 서버 생성기는 바닐라 노이즈 설정 `caves`·`floating_islands` 를 자료로 갖고 있지 않다. 레지스트리에는 바닐라 코드의 값으로 들어 있지만, 데이터 팩 차원이 이 둘을 쓰면 서버가 그 정의를 거절한다.
- 월드 프리셋·평지 프리셋·마법 부여 공급자 레지스트리에는 데이터 팩이 바꾼 것이 보이지 않는다. 서버도 이 셋을 읽지 않는다.
