# 플러그인이 만든 월드 생성기와 구조물 시작점 (2026-12-22)

플러그인은 바닐라 생성기 객체를 직접 만들거나(`new NoiseBasedChunkGenerator(바이옴 원천, 노이즈 설정)`), 서버 생성기 객체로 자기가 만든 청크를 채운다.
구조물 시작점도 조각 목록을 읽거나 저장 꼴에서 다시 만든다. 지금까지는 생성기·시작점 shim 이 늘 서버 것의 손잡이라 이런 쓰임이 던졌다.

## 두 갈래
| | 서버 것 | 플러그인 것 |
|---|---|---|
| 생성기 | 서버 월드의 생성기. 단계 메서드는 서버가 그 단계를 돌리는 동안 서버 단계다 | `furnaceWorld()` 가 null. 몸통은 Paper |
| 청크를 받는 단계 | 서버 청크·생성 중 청크면 서버 단계 | 플러그인이 만든 청크면, 서버 생성기 객체로 불러도 Paper 몸통 |
| 구조물 시작점 | 서버 손잡이가 있다. 놓기·상자는 서버 코드 | 조각 묶음만 있다. 몸통은 Paper |
| 구조물 관리자 | 확인·참조 기록은 서버의 시작점 표에 묻는다 | Paper 몸통(넘긴 `StructureCheck`) |

## `@NmsPaperBody`: 한 메서드에 두 몸통
손 조각에 메서드를 쓰면 그 이름의 Paper 몸통은 껍데기에서 빠진다. 두 갈래가 필요한 메서드는 이렇게 쓴다.

```java
public int getSeaLevel() {
    if (furnaceWorld() == null) return furnacePaperGetSeaLevel();
    return NmsGeneratorSwap.seaLevel(this);
}
@NmsPaperBody("getSeaLevel")
private int furnacePaperGetSeaLevel() { throw NmsGeneratorSwap.noPaperBody("getSeaLevel"); }
```

껍데기를 만들 때 표지가 붙은 손 메서드의 몸통을, 같은 클래스의 그 이름·같은 서술자인 Paper 메서드 몸통으로 바꾼다. 다른 몸통처럼 부르는 것이 모두 살아 있어야 옮기고,
못 옮기면 손 몸통(`UnsupportedNmsCall`)이 남는다. 표지에 적은 메서드가 Paper 에 없거나 정적 여부가 다르면 빌드가 실패한다.

## 서버 시작점의 조각
`getPieces()` 는 처음 부를 때 서버 조각의 저장 꼴을 `PiecesContainer.load` 로 푼 **사본**이다. 사본의 조각을 옮긴 뒤 `placeInChunk` 를 부르면 조용히 옛 자리에 놓지 않고
`UnsupportedNmsCall` 이다. 바꾼 조각을 놓으려면 그 조각들로 새 `StructureStart` 를 만든다.
`persistentDataContainer` 는 서버 값의 살아 있는 보기라 Bukkit `GeneratedStructure#getPersistentDataContainer` 와 같은 값이다.

## 함께 고친 서버 동작
시작점의 플러그인 데이터를 청크에 저장하는 이름이 Paper 와 달랐다(`BukkitValues`, Paper 는 `StructureBukkitValues`). 이제 Paper 이름으로 저장하고, 옛 이름으로 저장된 값도 읽는다.

## Paper 와 다른 것
- 서버 월드에 끼울 생성기로 바닐라 생성기 객체를 그대로 주면(플러그인 하위 클래스가 아니라) 끼우지 않고 경고를 남긴다. 그 몸통은 생성 구역 레벨(`WorldGenRegion`)을 받아야 도는데
  서버는 그것을 만들지 않는다.
- 서버 평지 월드의 `FlatLevelSource#settings()` 는 던진다.
- 구조물 묶음 등록표(`Registries.STRUCTURE_SET`)와 그것을 쓰는 `ChunkGeneratorStructureState` 는 아직 없다. 플러그인이 만든 생성기의 `findNearestMapStructure`·`createStructures` 는 그래서 던진다.

확인: `PluginWorldgenShellTest`(노이즈 지형·높이·평지·구조물 시작점), `ChunkStructuresTest`(저장 이름), `DeferredBlockTicksTest`(블록 이벤트 버리기).
