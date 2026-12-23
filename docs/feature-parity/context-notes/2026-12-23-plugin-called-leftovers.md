# 2026-12-23 표본 플러그인이 부르는 남은 메서드

러너의 정적 표(남은 메서드 × 표본 100개)를 jar 의 호출 자리와 껍데기 jar 로 하나씩 맞췄다.

## 채운 것
- `CraftAdvancement#getHandle`(DiscordSRV 가 반사로 부른다)·`AdvancementHolder#toBukkit`.
- `LivingEntity.activeEffects`(GSit): 읽기 전용 보기. 바닐라는 맵에 직접 쓸 수 있지만 속성·패킷을 건너뛰는 길이라 거절한다.
- `MapItemSavedData.bannerMarkers`: 읽기 전용 보기. 1.21.1 에서 이 필드를 읽는 표본 호출은 찾지 못했다(표의 ImageFrame 것은 다른 판 모듈의 난독화 이름으로 보인다 — 가정).
- `TagParser#parseTag`: 틀린 SNBT 에 바닐라처럼 `CommandSyntaxException`. Brigadier 를 쓰는 플러그인이 없는 서버만 전처럼 `UnsupportedNmsCall`.

## 표에는 있지만 부를 때 던지지 않는 것(정적 표의 한계)
- 인터페이스·상위 클래스 몸통이 던져도 실제 객체가 덮는 것: `WritableRegistry#bindTags·resetTags`, `Level#getEntities`, `ContainerEntity#lootableData`,
  `NmsBoundView#furnaceBoundCall`(플러그인이 만든 `RegionFile` 은 묶이지 않는다).
- `Tag#toString`: invokeinterface 는 `Object#toString` 으로 풀린다.
- `ChunkMap#scheduleChunkLoad`: Dynmap 의 호출은 `ChunkStorage#read`(Spigot 이름 `d`)다. private 메서드라 플러그인이 직접 부를 수 없다.
- `CraftEntity#update`: GrimAC 의 `"update"` 문자열은 1.9 미만에서 다른 클래스를 찾는 데 쓴다. 두 메서드는 여전히 던진다.
- 분기에서만 던지는 나머지: 바닐라도 던지는 것(`ListTag` 형 섞기, 종류 없는 창 `getType`)이거나 표본이 그 분기에 들어가지 않는 것.
