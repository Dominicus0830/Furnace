# 1.20.1 늘 던지던 멤버 — 블록·옛 이름·태그·생성기 쪽 (2026-12-27)

`craftbukkit/{block,legacy,generator,structure,tag,metadata}`(data·impl 제외) 75개 중 68개를 채웠다.

## 남긴 7개
> 다시 가른 뒤(12-27) `applyBiomeDecoration` 까지 모두 풀렸다. `2026-12-27-1201-throwing-recheck.md`.

| 멤버 | 까닭 |
|---|---|
| `CraftStructure(StructureTemplate)`, `CraftStructure#getHandle`, `CraftPalette(Palette)` | NMS `StructureTemplate` 이 빈 껍데기다(Furnace 는 API `Template` 을 쓴다). 바닐라 내부 쪽에서 NMS 템플릿이 생겨야 한다 |
| `CraftSignSide(SignText)`, `#applyLegacyStringToSignSide` | NMS `SignText` 가 빈 껍데기다(위와 같음) |
| `CustomChunkGenerator#applyBiomeDecoration` | `WorldConfiguration$FeatureSeeds` 의 상속 모양이 Paper 와 달라 생성기 규칙이 필요하다 |
| `CapturedBlockState#checkTreeBlockHack` | 나무 벌집에 벌 넣기 — 블록 엔티티 shim 에 벌 객체를 넣는 길이 없다 |

## 함정
- Paper `CraftLegacy` 는 켤 때 DataFixer 로 표를 만든다. 옛 표(`from-legacy.tsv`)는 블록 상태가 없어 NMS 길에는 못 쓴다. 새 표 셋은 `paper-server-mojmap.jar` +
  paper-api 를 `Bootstrap` 뒤 리플렉션으로 `Bukkit.server` 대역을 끼우고 `CraftLegacy` 를 불러 뽑았다(Paper 의 LogUtils 가 바닐라 logging jar 보다 앞이어야 한다).
- `legacy-data.tsv` 는 1.21.1 이름(`short_grass`)이라 1.20.1 의 `grass` 가 0 이었다. 새 표와 모든 상태가 같은지 `NmsBlockAreaGapsTest` 가 본다.
- enum `switch` 를 `CraftSkull` 에 두면 Paper 의 `CraftSkull$1` 과 이름이 겹친다.
