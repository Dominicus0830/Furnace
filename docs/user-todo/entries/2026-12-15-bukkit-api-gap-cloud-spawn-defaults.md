**코디네이터 확정(도미니코 위임, 2026-12-15): Paper 가 맞다 — 새 객체 기본값으로 고쳤다(다음 PR).**

# World#spawnEntity 로 만든 효과 구름의 기본값이 Paper 와 다르다 (2026-12-15, Bukkit API 격차 묶음 1)

- 발견: `World.spawnEntity`(Furnace `WorldHandle.spawnOn`)는 /summon 과 같이 종류 id 만 든 NBT 로 엔티티를 만든다. 효과 구름은 NBT 에 Radius·Duration 이 없으면 0 으로 읽어서 반경 0·지속 0 으로 시작한다. Paper `spawnEntity` 는 새 객체를 만들어 반경 3.0·지속 600·대기 20 으로 시작한다.
- 이번 PR 은 getter·setter 만 채웠고, 이 기본값 차이는 고치지 않았다(시험도 기본값 단언을 뺐다).
- 안 하면: 플러그인이 구름을 만들고 `setRadius` 없이 쓰면 보이지 않는다.
- 추천: 스폰 경로가 몹 말고도 "새 객체 기본값" 을 쓰도록 구름만 `Entities.load` 뒤에 기본값을 채우는 방식(코디네이터 확정 가능).
