# 플러그인이 만든 월드 생성기·구조물 시작점 (2026-12-22)

설계: `docs/compat/plugin-world-generation-2026-12-22.md`.

- 손 조각에 같은 이름 메서드가 있으면 Paper 몸통이 빠진다. 서버 것과 플러그인 것이 다른 몸통이어야 하면 `@NmsPaperBody("이름")` 을 단 private 메서드로 갈라 둔다.
- **구조물 시작점의 플러그인 데이터 이름은 `StructureBukkitValues`** 다. 서버는 `BukkitValues` 로 적고 있었다(Paper 와 월드를 오가면 잃는다). 옛 이름은 읽기만 한다.
- `StructureReferences` 의 "없음"(−1)은 청크가 만들어진 뒤에도 남아 있었다. 시작 청크를 만들거나 불러올 때 0 을 들여 "있음"이 된다.
- 레지스트리 구조물의 `biomes()`·`step()`·`terrainAdaptation()`·`spawnOverrides()` 는 설정 칸이 null 이라 NullPointerException 이었다. 이제 서버 구조물 정의에서 처음 물을 때 채운다.
- 레벨을 받아 칸만 읽는 정적 판정(`StructurePiece.reorient`, `TreeFeature.isAirOrLeaves`·`validTreePos`)은 서버 이식 줄로 이으면 플러그인이 감싼 레벨을 거절한다.
  Paper 몸통이 그 레벨을 그대로 읽게 이식 줄과 서버 클래스(`StructureRules`·`TreeRules`)를 지웠다.
- `World#getChunkAt` 는 청크를 붙잡아 두지 않는다. 시험에서 NMS 로 이어 읽으려면 `setChunkForceLoaded` 뒤 `isChunkLoaded` 를 기다린다.
