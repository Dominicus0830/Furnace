# 옛 플러그인(api-version 없음)의 Material 보기 — 3단계 설계 (2026-12-19)

수요: 러너 표본 100개 중 api-version 없는 플러그인 0개(`research-2026-12-19-legacy-plugins.tsv`)라 우선순위는 맨 뒤. PR 1200 에서 현대 보기(LEGACY_* 상수 463개, `values()` 는 현대만, `ItemStack#getData`)까지 끝냈다.

## Paper 1.21.1 동작(바이트코드 확인)
- 변환기(`Commodore`)가 옛 플러그인에는 `Material` 필드 읽기를 `LEGACY_<이름>` 으로 바꾸고, 없으면 `AuthorNagException`.
- `Material.values/valueOf/ordinal/name/toString/getMaterial/matchMaterial` 은 `CraftLegacy` 정적 메서드로 돌린다. 옛 보기 `values()` = 463개, `LEGACY_` 접두어 없음.
- Material 을 받고 돌려주는 API 는 `CraftMagicNumbers`/`CraftLegacy.fromLegacy` 로 옛↔현대를 바꾼다.

## 3단계
1. 판별·정적 메서드: plugin.yml 에 api-version 이 없는 플러그인 표시 → `NmsClassTransformer` 에 옛 모드. Material 필드 이름 바꿈, 정적 메서드 → `LegacyView`(옛 보기 이름 표 `legacyview-values.tsv`, 순서 `craftlegacy-values.tsv`).
2. 인자·반환 변환: Material 을 받는/돌려주는 `org.bukkit.**` 호출을 옛↔현대로 바꾼다(호환 계층 Material 키 쓰는 곳 약 100곳, 변환기 쪽은 인자·반환 자리마다 스택 조작).
3. 데이터 값: `fromLegacy(MaterialData[,itemPriority])`·옛 블록 상태(`fromLegacyData`)를 `craftlegacy-fromlegacy.tsv` 로.

## 받은 표(공유 폴더 맨 위)
- `research-2026-12-19-legacy-material-to-legacy.tsv`: 현대 1,480개 → toLegacy (리소스 `furnace-compat-legacy/to-legacy.tsv` 로 들어감)
- `research-2026-12-19-legacy-material-constants.tsv`: LEGACY_* 463개 (id·최대 수량·내구도·데이터 클래스)
- `research-2026-12-19-legacy-craftlegacy-fromlegacy.tsv`: 7,408줄(옛 id·data → 옛 Material, fromLegacy, itemPriority, 블록 상태)
- `research-2026-12-19-legacy-craftlegacy-legacyview-values.tsv`, `…-values.tsv`: 옛 보기·CraftLegacy 순서 463개
- `research-2026-12-19-legacy-plugins.tsv`: 표본 100개의 api-version 조사

## 지금 근사인 곳
- `LegacyMaterials.fromLegacy` 는 데이터 0 근사(3단계에서 표로 교체).
- `EnumSet.allOf(Material.class)`·`EnumMap` 은 LEGACY 상수를 포함(Paper 는 `ImposterEnumSet`).
