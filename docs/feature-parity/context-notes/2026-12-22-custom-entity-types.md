# 2026-12-22 사용자 엔티티 종류 API(CustomEntities) — 구조와 함정

- 구조: 사용자 엔티티는 바닐라 바탕 종류의 서버 엔티티 그대로다. 플러그인 동작은 NMS 하위 클래스 걸개(T-237)와 같은 자리 `Entity.overrides`(서버 `EntityHooks`)에 `CustomEntityHooks` 로 붙는다(TICK·HURT 비트). 클라이언트는 바탕 종류만 본다 — 새 패킷·레지스트리 없음.
- 저장: 종류 키 `furnace:custom_type`, 동작 데이터 `furnace:custom_data` 를 영속 데이터(`BukkitValues`)에 쓴다. `EntityHooks#beforeSave` 가 `saveWithoutId` 에서 영속 데이터를 쓰기 직전에 불린다. Paper 로 월드를 옮겨도 PDC 로 남는다.
- 다시 달기: `ChunkLevel.addFreshEntity` 가 afterInsert 다음·스폰 이벤트 전에 키가 있고 걸개가 없으면 `GameEvents#customEntityAdded` → 등록돼 있으면 `attach(저장 데이터)`. 불러오기·차원 이동(저장→불러오기 복사)이 모두 이 길이다. region 사이 이동(adoptEntity)은 같은 객체라 그대로.
- 플러그인 꺼짐: 등록(Reg.live)만 끄고, 붙은 걸개는 다음 입구(틱·피해·저장)에서 스스로 떨어지거나 같은 키가 다시 등록돼 있으면 새 동작으로 바꿔 단다(마지막 저장 데이터로). 다른 스레드에서 엔티티를 만지지 않으려는 것. 꺼진 플러그인의 코드는 부르지 않는다.
- 바닐라 동일: 사용자 엔티티가 없으면 바뀐 것은 입구의 null 검사·영속 데이터 키 조회 하나뿐이다.
- 함정: 시험에서 region 스레드 안에서 `world.submitAtChunk(...).join()` 하면 같은 region 을 기다려 멈춘다 — 레벨은 엔티티의 `level()` 로 얻는다.
