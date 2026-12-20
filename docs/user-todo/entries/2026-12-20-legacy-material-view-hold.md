# 옛 플러그인(api-version 없음) Material 보기 — 보류 (코디네이터 확정, 도미니코 위임)

- 현대 보기(LEGACY_* 상수·`ItemStack#getData/setData`)는 PR 1200 으로 끝. 옛 플러그인용 보기(변환기가 Material 필드를 LEGACY_* 로 바꾸고, 인자·반환·데이터 값을 옛↔현대로 변환)는 1~3단계가 한 묶음이어야 안전해서 일부만 켤 수 없다.
- 러너 표본 100개 중 api-version 없는 플러그인 0개 → 수요가 생길 때까지 보류. 설계: `docs/roadmap/legacy-plugin-material-view-2026-12-19.md`(PR 1205 에 포함), 받은 표 `research-2026-12-19-legacy-*.tsv`.
- 안 하면: api-version 없는 옛 플러그인은 `Material.WOOL` 같은 옛 이름에서 NoSuchFieldError.
