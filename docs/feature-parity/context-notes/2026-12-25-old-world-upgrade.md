# 옛 판 데이터 변환(M6) 함정

- **변환 실패는 `UnsupportedDataVersionException` 의 자식이어야 한다.** `AnvilWorldSource.decode` 는 다른 RuntimeException 을 깨진 청크로 보고 **새로 생성해 덮는다**.
  올린 청크를 코덱이 못 읽는 것도 같다(`decodeOld` 가 감싼다). 엔티티 묶음은 `World.loadEntitiesAsync` 가 일반 예외를 "없음"으로 돌려 다음 저장이 덮으므로 거기서도 다시 던진다.
- `level.dat` 올림 실패는 `IncompatibleWorldException` 으로 바꿔야 `level.dat_old` 로 되돌리지 않는다.
- 발전 과제·통계는 읽기에 실패하면 빈 것으로 다시 쓰므로 `loadFailed` 로 저장을 막는다. 저장 데이터(점수판·습격·강제 청크·명령 저장소·idcounts)는 올림 실패를 삼키지 않고 던진다.
- DataConverter 원본은 보트를 나누며 `Type` 을 지우지만 바닐라 1.21.3 은 남긴다(patch 로 맞춤). `MCVersions.V1_21_3` 도 원본이 4072 라 4082 로 고쳤다.
- 바닐라와 견주기: `python3 tools/datafix/compare/run.py 1.21.1 1.21.3 --work <빈 폴더>`. 2026-12-25 결과: 청크 1,130(바닐라가 고친 것 1,013)·엔티티 묶음 7·POI 2·level.dat·저장 데이터 4·플레이어·통계·발전 과제 차이 0.
  **다음 마크 판으로 올릴 때마다 다시 돌린다**(patch 로 맞춘 곳 말고도 새 차이가 날 수 있다).
- 서버는 `furnace-datafix` 를 컴파일 때 보지 않는다. 호환 껍데기에 Paper 의 `ca.spottedleaf.dataconverter` 가 따로 있어 자기 로더(자기 것 먼저)로 올린다.

- 원본 DataConverter 의 버그 둘을 patch 에서 고쳤다: V3813 은 `banners` 없는 지도에서 NPE(바닐라는 읽는다), V2514 는 영웅 UUID 를 습격 번호로 골랐다. DataVersion 이 없는 저장 데이터는 바닐라처럼 1343 으로 보고 올리므로, 손으로 만든 빠진 것 많은 파일도 변환기를 지난다(`recipe.MapExtendTest` 가 잡았다).
