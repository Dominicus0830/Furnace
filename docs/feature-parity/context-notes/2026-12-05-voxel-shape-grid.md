# 모양 격자(VoxelShape·Shapes) — 바닐라 몸통 잇기 (2026-12-05)

## 무엇
- 전체 껍데기 세계의 `net/minecraft/world/phys/shapes/` 몸통은 **Paper 가 아니라 바닐라 jar(server-mojmap.jar)** 에서 옮긴다
  (`BodyCopies.VANILLA_BODIED`, 입력 `-Dfurnace.copies.vanillaJar`). Paper 판 VoxelShape·Shapes 는 moonrise 충돌 라이브러리
  (`ca/spottedleaf/...`)에 묶여 shim 세계에서 옮길 수 없다. 12-05 완화 원칙(서버에 없는 계산은 바닐라 동작 그대로)의 적용.
- 손 `VoxelShape`·`Shapes` 는 두 세계를 다 산다(혼합):
  - 껍데기 jar 가 있으면 모양은 바닐라 격자(`shape` 필드, Paper 처럼 public). `Shapes.BLOCK` 은 바닐라처럼 `CubeVoxelShape`,
    `EMPTY` 는 `ArrayVoxelShape` — 손 코드가 껍데기 생성자를 직접 못 부르므로(ref 줄은 생성자 금지) MethodHandles 로 만든다.
  - 껍데기 없는 축소 빌드(일반 `test`)는 서버 상자 목록을 들고 isEmpty·꽉 찬 블록만. `getCoords` 는 바닐라처럼 추상이고
    상자 목록 모양은 `UnsupportedNmsCall` 로 던진다.
- `VoxelShape#getCoords` 를 손 클래스에 추상으로 선언해야 옮긴 몸통(get·min·max·toAabbs·move·면 모양·SliceShape)이 산다 —
  Paper 껍데기에는 "던지는 구체 메서드"로 있어 그걸 부르는 몸통이 전부 막혔다.
- `AxisCycle` 은 추상 열거형(상수마다 몸통)이라 손 연결(`links-1.21.1/9-…links`, `NmsShapeLinks`)로 잇는다. Links·FullShells 가
  추상 열거형 멤버의 연결 몸통을 허용하도록 바꿨다.

## 함정
- 정적 모양 표(채움 표 X 줄)는 상자 목록이라 `Shapes.joinUnoptimized` 로 만든 모양은 격자 경계 좌표가 바닐라와 다르다(빈 칸이 남는 꼴,
  예: 큰 흘림잎 줄기 STEM_SHAPES 의 y 좌표 [0, 0.8125, 1] vs [0, 0.8125]). 상자는 같다. `Fills.unoptimizedJoins` 가 그런 필드를 표로
  채우지 않고 몸통 복사의 Paper 정적 조각(초기화 해시가 같은 클래스라 바닐라와 같은 코드)에 맡긴다.
- 모양 정답기(ShapeTableOracleTest)는 이제 상자뿐 아니라 격자(구체 클래스·축 좌표)와 연산(move·면 모양·optimize·or·joinIsNotEmpty)까지
  견준다. 정적 조각이 채운 함수 값(Util.memoize)은 값으로 못 견주니 "견주지 않음"으로 센다(같음으로 세지 않는다).
- **Paper 에서 추상인 메서드**를 생성·손 shim 이 던지는 몸통으로 채운 경우(예: 레일 getShapeProperty — 하위 레일 클래스가 구현)도
  진짜 추상처럼 "받는 쪽 구현이 정한다"로 본다(`BodyCopies.paperAbstract`). 이전에는 그걸 부르는 몸통이 전부 "던지는 껍데기 호출"로
  막혔다. 받는 쪽이 껍데기면 거기서 던지는 것은 추상 메서드 규칙과 같다.
- ref 틀 열거형(SupportType·AxisCycle)은 서명 관문에 "shim 만 final" 줄이 필요하다.

## 숫자(실측)
- 몸통 복사 메서드(PR 790 합친 기준) 15,025 → 16,255(+1,230). 옛 기준에서 따로 잰 몫: 모양 격자 +152, Paper 추상 규칙 +870. 정적 값 5,427 → 5,552. shapes 패키지 안 막힘 0.
- RegistryOracleTest 완전 28→35, 구멍 51→33, 다름 0.
- ShapeTableOracleTest: 411 필드 중 같음 408(격자·연산 포함), 함수 값 2 견주지 않음, 값 없음 1, 다름 0.
- BlockStateOracleTest cacheValues 132,862칸 다름 0, StateDefinition·Registry·Entity 정답기 통과.

## 남은 것
- 블록별 모양 캐시 인스턴스 필드(FireBlock·VineBlock·MultifaceBlock·PipeBlock·WallBlock·CrossCollisionBlock 의 shapesCache·shapeByIndex,
  BaseRailBlock#getShapeProperty 던짐 23)가 블록 getShape 몸통을 막는다 — 블록 감싸개 필드 몫.
- 엔티티 충돌(Entity#collectColliders 등)은 Paper moonrise 몸통이라 막힘.
