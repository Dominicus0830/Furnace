# cloud(Incendo) NATIVE_BRIGADIER 길 지원 (2026-12-16)

## 원인
cloud-bukkit/cloud-paper 2.x 는 NMS 를 반사로 찾는다.
- `BuiltInRegistries.REGISTRY`(루트 레지스트리)에서 `command_argument_type` 을 `get`.
- `ArgumentTypeInfos` 의 첫 선언 필드(BY_CLASS)를 읽어 레지스트리 항목과 `==` 인 클래스를 찾음.
- 인자 인스턴스는 `getDeclaredConstructors()[0]` 로 만든다.
Furnace 는 루트가 비었고 `command_argument_type`·BY_CLASS 가 없어 NPE 였다.

## 고친 것
- 손 `BuiltInRegistries`: ROOT 레지스트리에 모든 레지스트리를 넣음(번호는 만든 순서, 바닐라 등록 순서 아님).
- `command_argument_type` 54개를 Paper `ArgumentTypeInfos.bootstrap` 바이트코드 순서대로 등록(`command-argument-types.tsv`, gametest 둘 제외). info 객체는 Paper 몸통(`SingletonArgumentInfo.contextFree/contextAware`)으로 반사 생성.
- 손 `ArgumentTypeInfos`: 첫 필드 BY_CLASS.
- 호환 `BrigadierCommands.convert`: NMS 인자 클래스를 `NativeArgumentTypes` 로 Furnace 서버 인자(VanillaArg)로 바꿈. 알 수 없으면 기존 오류 유지.
- API `VanillaArg` 에 VEC2·BLOCK_PREDICATE 추가, 서버 `VanillaArgs` 연결.

## 의도한 차이 (값은 Furnace API 값)
- NMS 인자가 만드는 값은 NMS 객체가 아니라 Furnace API 값(cloud 는 자기가 파싱해서 영향 없음).
- BLOCK_PREDICATE 값은 불투명.
- ResourceKey·Resource·ResourceOrTag 계열은 RESOURCE_LOCATION 으로 낮춤.

## 시험
`CloudNativeBrigadierTest`(full-shells), `CommandTreeApiTest.vec2AndBlockPredicateAreVanillaArguments`. 진짜 cloud jar 로 끝까지 도는 시험은 아직 없음.
