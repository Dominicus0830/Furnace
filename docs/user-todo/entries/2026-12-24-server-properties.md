# server.properties 를 Paper 1.21.1 과 맞춤 (2026-12-24)

Paper 1.21.1(빌드 133)을 직접 켜서 생긴 server.properties 와 비교했다.

## 바뀐 동작 (한 번 확인해 주세요)
- **엔티티 보이는 거리**: furnace.properties 의 `entity-view-distance=8` 이 server.properties `entity-broadcast-range-percentage` 를 눌러
  플레이어가 서로 128블록보다 멀리 보이지 않게 했다. 자동으로 적혀 있던 8 줄은 다음에 켤 때 주석이 된다(원본은 .bak).
  8 이 아닌 값을 직접 적은 서버는 그 값이 그대로 남는다. 기본 설정에서는 보이는 거리가 전과 같다.
- **gamemode**: Paper 처럼 켤 때마다 server.properties 값을 적용한다. `/defaultgamemode` 로 바꾼 값은 다시 켜면 server.properties 값으로 돌아간다.
- **debug=false** 줄이 server.properties 에 생긴다(Paper 에 있는 항목).

## 그대로 둔 것
- `sync-chunk-writes`: 파일에 적히는 기본값이 Paper 는 true, Furnace 는 false 다. Paper 도 특별한 실행 옵션 없이는 끄고 돌아가서
  실제 동작은 같다. 2026-10-28 결정 유지.
- `text-filtering-config`: Furnace 는 적용하지 않고 켤 때 경고한다.
