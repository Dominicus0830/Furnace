# 2026-12-05 데이터 컴포넌트 종류 잇기·지움 다리·묶이지 않은 손잡이 (레지스트리 연결 2차)

## 한 것
- **데이터 컴포넌트 종류**: Paper 정적 초기화 조각이 `DataComponents.register` 로 만든 종류(음식·도구·발사체 등)를 shim 레지스트리의 같은 이름 자리에 잇는다
  (`NmsDataComponentTypes.bootstrapValue` → `DataComponents.furnaceConnect`). 값은 받은 종류의 DFU 코덱을 서버 레지스트리 문맥
  (`RegistryOps` + `RegistryAccess.SERVER`)의 NBT 로 돌려 저장 꼴 SNBT 로 서버 컴포넌트와 주고받는다(`NmsComponentCodecs`). 코덱이 없는 종류(바닐라
  transient)는 `codec()` 이 null 이고 값 읽기·쓰기는 지원 안 함 오류. 손 종류·Raw 종류도 `codec()` 을 준다(SNBT 변환 코덱).
- **지움 다리(erasure bridge)**: Paper 의 Mojang 이름 jar 는 javac 다리 메서드의 `ACC_BRIDGE` 표시를 잃고 `ACC_SYNTHETIC` 만 남는다. 껍데기에는 다리가 없어서
  옮긴 몸통이 있어도 상위 형(Guava `CacheLoader.load(Object)`, DFU `Encoder.encode(Object,…)`, `Comparator.compare(Object,Object)` 등)으로 부르면
  AbstractMethodError 였다. 몸통 복사가 클래스를 다시 쓸 때, 그 클래스에 있는 메서드(옮긴 몸통·던지는 껍데기)를 하나만 부르는 Paper 다리 꼴 합성 메서드를
  함께 옮긴다 — 1,025개.
- **createIntrusiveHolder**: 바닐라 클래스 초기화 자리면 묶이지 않은 손잡이(`Holder.Reference.furnaceIntrusive`), 그 밖은 바닐라 얼린 레지스트리 문구
  "This registry can't create intrusive holders". 블록·아이템 생성자 복사의 다음 막힘은 손 shim 에 없는 `builtInRegistryHolder` 필드(감싸개 필드 몫).

## 함정
- 다리 판별을 `ACC_BRIDGE` 로 하면 하나도 안 잡힌다(위 Mojang 이름 jar). 몸통 꼴(인자 싣기·checkcast·부르기 하나·돌려주기)로 본다.
- 바닐라 대조에서 처음 드러났다: 캐시 인코딩 종류(`cacheEncoding`)는 `EncoderCache$1.load(Object)` 다리로 들어간다.

## 검증
- `RegistryOracleTest`(full-shells) 에 아이템 기본 컴포넌트 대조를 더했다: 바닐라 아이템 기본값을 바닐라 코덱으로 쓴 SNBT ↔ shim 스택 값(서버 기본값)을 Paper 종류
  코덱으로 읽고 다시 쓴 SNBT. 같음 52, 다름 0, shim 이 아직 못 씀 31(도구 — `HolderSet.canSerializeIn` 껍데기), Paper 종류 아님 8,237(손·Raw 종류).
- 몸통 복사 메서드 14,306 → 14,438, 정적 값 5,305 → 5,423. 레지스트리 정답기 완전 26 → 27.

## 남은 것
- 손 상수 종류(최대 개수·이름·설명 등)와 Raw 로 남은 종류(조각이 다른 뿌리로 막힘: 마법 부여 `Enchantment` 계층, `ItemStack.CODEC` 의 components 필드,
  `CustomData.SERIALIZE_CUSTOM_AS_SNBT` ThreadLocal 등).
- `HolderSet.canSerializeIn` (도구 규칙 쓰기).
