# 블록 감싸개 필드 4차 — 묶음·나무·녹 단계·머리 종류, 등록 손잡이 (2026-12-05)

- 블록 정의 인자(서버 `blocks/definitions_1.21.1.txt` 의 JSON, 바닐라 블록 보고서 그대로)로 생성자 필드를 잇는다:
  `block_set_type` → Door·TrapDoor·Button·BasePressurePlate `type`, `wood_type` → FenceGate·Sign `type`,
  `weathering_state` → WeatheringCopper* 7종 `weatherState`, `kind` → AbstractSkullBlock `type`.
  - 위더 해골·플레이어 머리·피글린 벽 머리는 코덱에 `kind` 가 없다(하위 클래스 생성자가 상수를 넘김, Paper 바이트코드) → 블록 이름으로.
- 등록 손잡이 `builtInRegistryHolder` 리다이렉트를 Block·Item·BlockEntityType 에도(EntityType 과 같은 NmsRegistryHolders).
  손 shim(Item)은 거울 필드를 직접 선언해야 한다(ShimSpecBuildTest.redirectAccessorsMatchTheSpec).
- 레코드도 ref 틀이 된다(BlockSetType·WoodType): 머리는 성분 목록, 성분 필드·접근자·표준 생성자·equals/hashCode/toString 은 javac 몫이라
  틀에 다시 쓰지 않는다. 성분 형식도 shim 에 있어야 해서 SoundType·BlockSetType$PressurePlateSensitivity 도 ref.
  같은 이름 필드·메서드가 있는 레코드 멤버는 서술자로 적는다(`name()Ljava/lang/String;`).
- 블록 코덱(codec())은 생성자를 참조하는 디코드 람다 때문에 복사되지 않는다(Block.<init> 사슬이 리다이렉트 거울 PUTFIELD 로 막힘) —
  정답기는 코덱 대신 필드를 읽는 바닐라 접근자(type()·getType()·getAge())로 견준다: 블록 131개 바닐라와 같음.
- 복사 수는 작다(+37): 이 필드를 읽는 몸통 대부분이 아직 다른 뿌리(생성자 사슬·소리)에 막혀 있다.

## 5차: 블록 소리 종류(BlockBehaviour.soundType)
- 서버 블록 소리 표(`blocks/soundtypes_1.21.1.txt`, BlockSounds)를 API `BlockStateInternals.blockSoundType`(크기·높이·다섯 소리 글)로 내고,
  `NmsBlockFields.soundType` 이 같은 꼴의 바닐라 SoundType 상수(껍데기 정적 값, 반사로 한 번 모음)를 준다 — 바닐라 몸통이 `==` 로 견주므로 새 객체가 아니라 상수.
- 정답기 `BlockStateOracleTest.soundTypes`: 블록 1,060개 기본 상태의 getSoundType() 상수 이름이 바닐라와 같음. 복사 18,163 → 18,177.

## 6차: 갑옷 아이템(ArmorItem.material·type)
- 아이템 표가 ShimCtor 로 만든 갑옷 아이템의 재질·종류를 Items 등록 이름 규칙으로: 재질 = 이름 앞(golden_→gold, turtle_helmet→turtle,
  wolf_armor→armadillo), 손잡이는 armor_material 부트스트랩 레지스트리(RegistryAccess.SERVER), 종류 = 이름 끝(늑대·말 갑옷은 BODY).
- 정답기 `BlockStateOracleTest.armorItems`: 갑옷 아이템 30개 getMaterial()·getType() 바닐라와 같음. 복사 18,177 → 18,191.
