# 구조물 틀 관리자와 레벨 감싸개 (2026-12-22)

플러그인이 `StructureTemplateManager` 로 구조물 틀을 찾고·만들고·채우고·저장하는 길을 Paper 몸통으로 연다. 서버의 구조물 블록, `/place template`, Bukkit
`StructureManager`, 구조물 생성과 **같은 틀 한 벌**을 쓴다.

## 두 종류
| | 저장소 | 몸통 |
|---|---|---|
| 서버 것(`ServerLevel#getStructureManager`) | `structureRepository` 가 서버 저장소의 보기(`NmsTemplateRepository`) | Paper |
| 플러그인이 만든 것 | 자기 표 | Paper |

자원 관리자는 부를 때마다 지금 켜진 데이터 팩으로 간다(`NmsCurrentResources`). 바닐라가 `onResourceManagerReload` 로 새 관리자를 넣어 주는 것과 결과가 같다.

## 틀 하나가 두 객체인 문제
바닐라에는 `StructureTemplate` 객체가 하나지만 여기에는 서버의 템플릿과 NMS 객체가 따로 있다. 둘을 짝지어 맞춘다.

- 저장소에 있는 동안 같은 서버 템플릿에는 늘 같은 NMS 객체를 준다.
- NMS 객체를 고치면 서버가 그 이름을 **다음에 읽기 직전에** 들인다(`TemplateStore#outside`). 고칠 때마다 들이지 않으므로 플러그인이 목록을 바로 고쳐도 된다.
- 서버 쪽에서 고친 것은 저장소에서 꺼낼 때 같은 NMS 객체에 다시 읽어 넣는다. 둘 다 고쳤으면 NMS 쪽이 남는다.
- 고쳤는지는 팔레트·엔티티 객체와 그 수, 크기, 작성자, 영속 데이터로 안다.

## Paper 와 다른 것
- 팔레트 안의 칸 하나를 **같은 자리에서** 바꿔 끼운 것(`blocks().set(i, …)`)은 알아채지 못한다. 칸을 더하거나 빼거나, `load`·`fillFromWorld` 를 부르면 안다.
- NMS `fillFromWorld` 는 바닐라 블록 상태만 담는다. 이 서버의 사용자 블록 표시는 서버의 저장 길(Bukkit·Furnace API·구조물 블록)로 담아야 남는다.

## 레벨 감싸개
`TransformerGeneratorAccess`·`DelegatedGeneratorAccess` 와 블록 변형기(`CraftStructureTransformer`)는 Paper 몸통이다. 변형기가 없으면 모두 안쪽 레벨로 넘어간다.

변형기에는 생성 영역(`LimitedRegion`)이 필요하다. 플러그인이 레벨과 청크로 직접 만들면(`new CraftLimitedRegion(level, chunkPos)`) `NmsDecorationRegion` 이 그 레벨을
영역으로 보인다. 이 영역의 `getBlockState` 는 블록 엔티티 내용까지 담고, `update` 는 그 레벨에 쓴다. 서버의 구조물 생성은 `CompatStructures` 가 같은 이벤트를 부르며,
서버 생성기가 준 영역의 `getBlockState` 는 아직 던진다(T-218).

확인: `StructureTemplatesShellTest`.
