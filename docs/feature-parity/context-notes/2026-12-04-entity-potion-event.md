# EntityPotionEffectEvent — 월드 안 엔티티(2026-12-04)

Paper 1.21.1 `LivingEntity` 효과 경로와 `CraftEventFactory.callEntityPotionEffectChangeEvent` 를 javap·디컴파일(읽기만)로 대조해 옮겼다.
발화 자리 목록은 `furnace/plans/entity-events-2026-11-27/paper-call-sites.md`(프로젝트 파일).

## Paper 규칙(옮긴 것)
- 걸기: 같은 종류가 있으면 **복사본**에 `update` 해 덮을지(override)를 정하고 이벤트(ADDED/CHANGED)에 싣는다. 취소면 false, 플러그인이 override 를 바꾸면 그대로 따른다.
- 지우기 하나: REMOVED, override 참. 전부 지우기: 효과마다 CLEARED, 취소된 효과는 남는다. Paper 반환값은 "하나라도 있었는가"라 Furnace `removeAllEffects` 는 **있던 수**(취소 포함)를 돌려준다.
- 끝남: `tickEffects` 안에서 EXPIRATION/REMOVED. 취소하면 지속 0 으로 남아 다음 틱에 또 온다.
- 효과를 돌리는 동안(`isTickingEffects`) 들어온 걸기·지우기는 큐에 모였다가 루프 뒤 그 원인으로 처리된다(걸기는 바로 true, 지우기는 false/null).
- 원인 없는 NMS 꼴은 UNKNOWN, Bukkit `addPotionEffect`·`removePotionEffect`·`clearActivePotionEffects` 는 PLUGIN. Furnace API(`LivingEntityState`·`Player` 효과 메서드)의 원인 없는 꼴도 PLUGIN, 원인 꼴이 새로 생겼다.
- 리스폰: Paper `ServerPlayer.reset` 이 `removeAllEffects(DEATH)` — 리스폰 패킷 전에 효과마다 이벤트·제거 패킷·effects_changed. 취소된 효과는 리스폰 뒤에도 남고 `sendActivePlayerEffects` 로 다시 보낸다(`ConnectionHandler.finishRespawn`).
- 토템: `removeAllEffects(TOTEM)` 뒤 세 효과를 TOTEM 으로.

## Furnace 쪽 결정
- **숨은 효과(Paper≠바닐라):** Paper 는 덮지 않을 때 `update` 를 부르지 않아 "약하고 긴" 효과가 숨은 효과로 남지 않는다. Furnace 는 바닐라처럼 남긴다(플러그인이 override 를 끈 경우만 건너뛴다). → `docs/user-todo/entries/2026-12-04-entity-potion-event.md`.
- **몹 죽음:** Paper 는 `removeAllEffects(DEATH)` 로 `onEffectRemoved`(속성·알림)까지 돈다. Furnace 는 이벤트만 내고 바닐라처럼 비운다(사라지는 엔티티라 보이지 않는다). 구독이 없으면 아무것도 바뀌지 않는다.
- **플레이어 잠금:** `PlayerVitals` 는 잠금 안에서 틱을 돈다. 플러그인 코드를 잠금 안에서 부르지 않으려고, 구독이 있고 효과가 끝났을 때만 잠금을 풀고 이벤트를 낸 뒤 남은 aiStep(낙하 초기화·냉각·허기)을 다시 잠가 돈다(`tickAfterEffectsLocked`). 구독이 없으면 예전과 같은 한 덩어리다.
- **나쁜 징조 → 습격 징조:** 바닐라는 `applyEffectTick` 이 false 를 돌려 끝남으로 지운다 — Furnace `Raids.tickOmens` 의 지우기를 원인 EXPIRATION 으로 냈다. 순서는 Furnace 그대로(습격 징조 걸기 → 나쁜 징조 지우기). Paper 는 끝남 이벤트가 먼저고 습격 징조는 큐로 뒤에 온다(가정: 이벤트 순서만 다르고 결과는 같다).

## 찾은 빈칸(이 PR 범위 밖)
- 거북 등딱지 틱(`Player.turtleHelmetTick`, 물숨쉬기 200)이 서버에 없다.
- 물약 화살·분광 화살이 플레이어에게 효과를 걸지 않는다(`AbstractArrow.doPostHurtEffects` 가 몹만).
- 플레이어의 Bukkit `addPotionEffect`·`removePotionEffect` 가 UnsupportedFeature(상태 쓰기 API 가 플레이어에 없음 — `Player` API 로 돌리면 된다).
- NMS `addEffect(효과, 엔티티, 원인, fireEvent)`·`removeEffectNoUpdate` 는 그대로 껍데기(던짐).
- 월드 밖 엔티티는 월드 밖 스레드(PR 669 후속)가 맡는다. `LivingEntityState` 에 원인 오버로드 3개가 생겼으니 기록 프록시의 쓰기 목록에 넣어야 한다.
