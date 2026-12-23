# 남은 엔티티 메서드 — 대조와 함정 (2026-12-23)

- **취소된 피해는 밀지도 않는다.** Paper `Explosion.explode` 는 피해를 주기 전에 `Entity.lastDamageCancelled` 를 끄고, 준 뒤에 켜져 있으면 그 대상을 건너뛴다(밀림 이벤트도 없다). 서버는 이 규칙이 없어 보호 구역 플러그인이 폭발 피해를 막아도 플레이어가 날아갔다. 기록은 이벤트를 부르는 자리에서 한다. `PluginGameEvents` 안에서 하면 시험용 `GameEvents` 가 빠진다.
- **`World#createEntity`·`World#addEntity` 는 월드에서도 던지고 있었다.** `RegionAccessor` 의 기본 메서드(생성 중 영역용 거절)를 `CraftWorld` 가 덮지 않았기 때문이다. `World#spawn` 과 같은 서버 길(`PaperSpawnEntities`)로 만들고 그 NBT 로 월드 밖 엔티티를 만든다. 번개와 끈 매듭은 저장하지 않는 종류라 `save` 가 아니라 `saveWithoutId` 를 쓴다.
- **다른 월드에서 만든 엔티티를 `addEntity` 에 넘기면** Paper 는 월드에 없는 엔티티의 차원 이동을 거절해 null 이 되고 `NullPointerException` 이 난다. 그대로 옮겼다.
- **`setPosRaw` 는 Paper 에서 충돌 상자도 옮긴다**(걸린 엔티티 빼고). 바닐라 이름만 보고 자리만 옮기면 상자가 옛 자리에 남는다. NMS 로 부르는 길만 고쳤다. 서버 안쪽 `setPosRaw(x, y, z)` 는 부른 쪽이 상자를 따로 놓는다.
- **월드 밖 습격(`new Raid(…)`)은 서버 습격 객체를 하나 만들지만 목록에 넣지 않는다.** 그래서 저절로 틱을 돌지 않고 저장되지도 않는다(바닐라와 같다). 이런 습격이 낸 Bukkit 이벤트의 `Raid` 는 번호로 찾으므로 월드 목록의 습격과 번호가 겹치면 그쪽을 가리킬 수 있다.
- **엔드 기둥 수정:** Paper 는 `Paper.GeneratedByDragonFight` 표시를 달고, 되살리기 의식 밖에서 무적으로 남은 수정을 틱에서 되돌린다(`fix-invulnerable-end-crystal-exploit` 기본 켜짐).
- **일부러 막아 둔 것:** `Entity#restoreFrom` 은 Bukkit 객체를 새 엔티티로 옮겨 다는데 여기 Bukkit 객체는 서버 엔티티 하나에 묶여 있다. 값만 옮기면 플러그인이 쥔 객체가 조용히 옛 엔티티를 가리키므로 던지게 둔다.
- `CraftPlayerProfile.asBukkitMirror(GameProfile)` 는 속성 표를 그대로 비춘다. 이름이나 UUID 를 바꾸면 Paper 는 새 프로필을 만들어 속성을 옮기므로 그때부터 원래 프로필과 따로 논다.
- 남긴 것과 까닭: `PlayerAdvancements` 의 저장·보이기 안쪽(서버가 한다), `PlayerList.tick`(부르면 핑 갱신이 두 번 나간다), 로그인 중 쿠키 응답(서버 연결 처리기가 받는다), 플러그인이 `new CustomBossEvent` 로 만든 보스바의 Bukkit 객체, `EntitySelector.addEntities`(서버가 읽은 선택자는 종류를 들고 있지 않아 모든 종류로 잘못 찾는다).
- 월드 밖 엔티티의 상태 메서드 분류표(`DetachedEntityHandle.POLICY`)는 생물 것만 있었다. `createEntity` 로 화살이나 표시 엔티티를 만들고 값을 바꾸면 던졌으므로 나머지 종류도 `DetachedStatePolicies` 에 하나씩 적었다. 폭발·튀김·다른 엔티티에 붙이기는 넣기 전에는 `UnsupportedFeature` 를 던진다(Paper 는 빈 자리에서 그대로 터진다).
