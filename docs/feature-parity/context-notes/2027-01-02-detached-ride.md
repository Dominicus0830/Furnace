# 월드에 넣기 전 엔티티가 월드의 탈것에 타기

- 걸린 곳: 아직 월드에 없는 아기 좀비의 `finalizeSpawn` 이 가까운 닭에 타려다(5%×5%) `UnsupportedNmsCall`. RegenShellTest 가 가끔 실패한 까닭.
- 지금: 월드 밖 승객의 `startRiding(월드 탈것)` 은 적어 두고, 넣은 직후·스폰 이벤트 전에 서버가 태운다(`EntityEdit.StartRidingBeforeAdd`, 탑승 이벤트 없음 — Paper 는 valid 가 아닌 승객에 내지 않는다).
- 닭이 없어 새로 만드는 갈래(월드 밖 닭에 태운 뒤 닭을 먼저 `addFreshEntity`)도 같은 길로 탄다. 그 전에는 좀비가 안 탄 채 들어갔다.
- 남긴 차이: 넣기 전에는 월드 탈것의 승객 목록에 보이지 않는다.
- 시험 서버에는 바닐라 데이터가 없어 약탈자의 드문 관통 쇠뇌(1/300)도 RegenShellTest 를 흔들었다. 시험 probe 에서 그 한 가지만 넘긴다.
