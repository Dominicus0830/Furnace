# 몹·발사체 값 잇기에서 걸린 것 (2026-12-22)

- **`isEffect` 와 `visualOnly` 는 다르다.** Paper `LightningBolt.tick` 은 `life == 2` 의 불·피뢰침·구리·진동을 `isEffect` 로 막고, `visualOnly` 는 불과 피해만 막는다.
- **접속한 플레이어 값은 플레이어가 틱에 들어간 뒤에만 읽힌다.** 껍데기 시험은 `join` 뒤 `awaitPlayersTicking()` 을 불러야 한다. `tick(3)` 만으로는 region 스레드에서도 주인 검사에 걸린다.
- 서버 기본 이름 표의 열쇠는 **칸을 선언한 클래스** 이름이어야 한다(`LivingEntity#deathLootTable`, `Mob#…` 은 못 찾는다).
- 서명표 껍데기(얇은 세계)에는 `ItemCost(ItemLike, int)`, `MerchantOffer` 짧은 생성자, `ServerLevel.getGameTime` 이 없다. 시험은 긴 생성자나 반사로 부른다.
- `=> client` 인스턴스 필드는 접근자(`get$…`)가 생기지 않는다. 시험은 필드를 바로 본다.
- `tools/compat/entity-data-spec.py` 는 손으로 넣은 줄을 표시 구역 뒤로 옮긴다. 줄을 넣은 뒤 `--check` 가 낡았다고 하면 그냥 돌리면 된다.
- 좀비 주민 치료 시간: Paper 는 지난 벽시계 틱을 곱하고(`getConversionProgress` × 경과 틱) Furnace 는 틱마다 센다. 서버가 밀리지 않으면 같다.
