# 구조물 틀 관리자·플러그인이 만든 청크 (2026-12-22)

설계: `docs/compat/structure-templates-2026-12-22.md`, `docs/compat/plugin-made-chunks-2026-12-22.md`.

- **바닐라 `StructureTemplate.author` 의 처음 값은 `"?"`** 다. 서버는 `""` 이었다(구조물 블록 화면에 보이는 값이라 고침). 파일에는 저장되지 않는다.
- 손 shim 에 Paper 와 같은 이름·다른 반환형 메서드를 두면 껍데기에는 Paper 서술자의 메서드가 **던지는 채로** 하나 더 생긴다. `CraftBlockEntityState#getSnapshotNBT` 가
  서버 NBT 형을 돌려주고 있어 그것을 부르는 Paper 몸통이 모두 막혀 있었다 → Paper 형으로 바꾸고 서버 형은 `furnaceSnapshotCopy` 로.
- `CraftBlockStates.getBlockState(level, pos, state, tag)` 의 결과는 놓이지 않은 상태지만 **칸은 넘긴 그대로**다(손 코드는 0,0,0 이었다).
- 단계표(`ChunkPyramid`)의 단계 작업은 서버 생성기가 대신하므로 빛·스폰만 Paper 작업이고 나머지는 부르면 `UnsupportedNmsCall` 이다. 표(의존 거리·쓰기 반경)는 전부 맞다.
- ref 명세에 `ca.spottedleaf.moonrise.` 클래스를 적을 수 있다. 정적 초기화가 있는 것은 `BodyCopies.PAPER_PURE` 에도 넣어야 몸통이 온다.
- 시험에서 월드를 읽는 것은 region 스레드에서(`onRegion`). 다른 스레드에서 읽으면 옆 요청 순서에 따라 다르게 나온다.
