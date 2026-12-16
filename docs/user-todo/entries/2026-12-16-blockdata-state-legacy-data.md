# BlockState 옛 숫자 데이터·사본 가정 확인

- `BlockState#getRawData` 는 항상 0, `setRawData` 는 0 이 아니면 UnsupportedFeature 다. 서버에 1.13 이전 숫자 데이터 표가 없다. Paper 는 일부 블록(계단 방향 등)에 0 이 아닌 값을 준다. 안 하면: 옛 숫자 데이터를 읽는 플러그인만 다르다. 추천: 그대로 둔다(옛 API, 제거 예정).
- `BlockState#getDrops(tool, entity)` 는 놓인 칸의 지금 블록 드롭이다(스냅숏을 고친 값은 반영 안 됨, 가정).
- `BlockState#isCollidable` 는 종류 기본 상태 기준이다.
