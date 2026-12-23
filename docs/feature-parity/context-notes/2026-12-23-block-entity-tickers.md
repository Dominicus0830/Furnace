# 신호기 틱·시련 스포너 틱커·스폰 알 색 (2026-12-23)

- `BeaconBlockEntity.tick`(과 `BeaconBlock#getTicker`)·`TrialSpawnerBlock#getTicker` 는 Paper 몸통을 shim 위에서 돌리지 않고 서버 블록 엔티티의 틱 한 번(`tickByPlugin`)을 부른다.
  Paper 몸통을 그대로 돌리면 서버의 `lastCheckY`·광선 구간과 shim 쪽 목록이 갈라진다.
- Paper 와 다른 점: `tick` 에 넘긴 `level`·`pos`·`state` 는 안 쓰고 블록 엔티티 자신의 것을 쓴다(바닐라 틱커도 그 값만 넘긴다). 월드에 놓인 적 없는 객체는 `UnsupportedNmsCall`.
- 스폰 알 색은 서버 표(`items/spawn_egg_colors`, 첫 기동 때 바닐라 jar 에서 뽑는다)를 `backgroundColor`·`highlightColor` 필드 읽기에 연결했다. 색 값은 새로 적지 않았다(시험의 ALLAY 두 값은 기존 `UnsafeSerializeApiTest` 와 같은 값).
- 함정: 서버 값으로 리다이렉트한 필드는 shim 객체를 반사로 읽으면 늘 0 이다. 시험은 `NmsBlockEntityFields.named` 로 읽는다.
