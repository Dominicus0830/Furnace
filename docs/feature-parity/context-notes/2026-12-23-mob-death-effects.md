# 몹이 죽을 때 빠져 있던 것 (2026-12-23)

Paper `LivingEntity.die`·`tickDeath` 바이트코드와 서버를 견주다 찾았다.

- **위더 장미**: `createWitherRose` 가 서버에 없었다. 마지막으로 때린 쪽(`getKillCredit`, 드롭 앞에서 잰다)이 위더면 몸 칸에 심고, `mobGriefing` 이 꺼졌거나
  빈칸이 아니거나 설 수 없거나 이벤트가 취소되면 아이템으로 떨군다.
  **플레이어는 장미가 없다.** Paper 는 `createWitherRose` 를 `this.dead` 로 막는데 `ServerPlayer.die` 는 `dead` 를 켜지 않는다(바닐라는 심는다). Paper 를 따른다.
- **엔티티 이벤트 60**: `tickDeath` 20틱째에 보내는 흰 연기가 몹에게는 없었다(플레이어만 있었다).
- **DYING 자세**: `die` 끝에서 켠다. `Entity#getPose` 와 자세 이벤트가 Paper 와 같아진다. 플레이어의 `die` 는 자세를 바꾸지 않는다.
- **마지막 사망 위치의 차원**이 오버월드로 박혀 있어 네더·엔드에서 죽으면 회복 나침반이 틀렸다.
- **EntityBlockFormEvent**: 눈 골렘의 눈·차가운 걸음의 얼음·위더 장미가 이제 묻는다. Furnace 이벤트는 `BlockFormEvent.entity()`, Bukkit 은 하위 이벤트(처리기 목록은 같다).
  눈 골렘은 바닐라처럼 `block_place` 게임 이벤트도 낸다.

남은 차이: 엔티티가 아이템을 떨굴 때의 `EntityDropItemEvent` 는 서버에 자리가 없어 장미 아이템에도 부르지 않는다.
