# 플레이어 발전 과제 shim(`ServerPlayer.advancements`·`CriteriaTriggers`) — 2026-12-18

## 무엇을 풀었나
- 전체 껍데기 막힘 그래프에서 `ServerPlayer.advancements` 가 남은 서버 뿌리 중 가장 컸다(뿌리 셈 100 — 트리거 `trigger` 42종 + 부르는 쪽 약 55:
  `ItemStack.hurtAndBreak`, `TamableAnimal.tame`, `AbstractVillager.notifyTrade`, `Raid.absorbRaidOmen`, `ServerPlayer.triggerRecipeCrafted`, `AdvancementCommands` …).
- 결과(로컬 `fullShellsJar`): 연결 줄 1171 → 1213(+42), 몸통 복사 21398 → 21453(+55), 채움 기준선 regressed=0, 이 뿌리에 매달린 멤버 0.

## 길: 트리거마다 서버로 넘기기(설계 메모의 B)
Paper 는 `PlayerAdvancements.criterionData` 리스너 표를 트리거가 훑고 술어(LootContext·EntityPredicate)를 NMS 몸통으로 평가한다.
Furnace 는 진행·술어 판정을 이미 서버(`server.advancement.PlayerAdvancements`)가 게임 진행과 같은 코드로 하므로, NMS 쪽은 **인자만 옮긴다**.
1. **트리거 연결 줄** `links-1.21.1/8-server-commands-stats.links`: `<트리거>.trigger(ServerPlayer, …)` 42개 → `NmsAdvancements.<대상>`.
   트리거 이름은 그 객체의 등록 이름(`BuiltInRegistries.TRIGGER_TYPES`)으로 정한다 — `PlayerTrigger` 한 클래스가 location·slept_in_bed·tick… 여러 이름을 가지기 때문.
2. **API 다리** `ChunkInternals.advancementTrigger(player, trigger, AdvancementTriggerArgs)`: 인자는 API 값(엔티티·아이템·블록 상태 번호·좌표·피해 원인 이름).
   서버 쪽(`ChunkInternalsImpl.AdvancementTriggerBridge`)이 부른 스레드에서 전리품 보기(`KillCredit.lootOf`·`ServerCore.toLootStack`)로 떠서
   `Player.triggerAdvancement` 로 플레이어 주인 스레드에서 판정한다(주인이면 바로, 아니면 그 플레이어 다음 틱).
3. **상대 엔티티 주인**: 엔티티 값은 그 엔티티 주인 스레드에서 떠야 하므로, 부른 스레드가 주인이 아니면 플레이어가 아닌 첫 엔티티의 주인으로 넘겨 기다린다(`NmsEntities.call`).
   플레이어 핸들은 `NmsEntities.call` 금지(주인 판정이 늘 거짓) — 플레이어 값은 서버 쪽에서 바로 뜬다.
4. **`PlayerAdvancements` 손 조각**: 플레이어마다 한 보기(`NmsAdvancements.playerAdvancements`, 표는 보기를 약하게 들어 나간 플레이어가 남지 않음).
   award·revoke → API `Advancements.progress`, flushDirty·setSelectedTab·save → 서버.

## 2차(진행 객체·리스너 표·다시 읽기)
- `getOrStartProgress(holder)` → `NmsAdvancementProgress`(Paper `AdvancementProgress` 하위 클래스, 과제 id 마다 보기 하나). 부를 때마다 서버 진행 한 장
  (`Advancements.Progress.snapshot()`: 기준 이름·달성 시각·요구사항 묶음)을 떠서 바닐라와 같은 답(isDone·getPercent·getProgressText·compareTo·serializeToNetwork·toString)을 낸다 — 살아 있는 객체.
- `AdvancementProgress`·`CriterionProgress` 는 패킷 빈 틀 대신 `ref` 줄(paper-values.spec)로 — Paper 값 클래스가 그대로 산다. Comparable 구현 클래스라 틀에 `compareTo` 를 적어야 컴파일된다.
- `criterionData`: Paper 처럼 공개 `IdentityHashMap` — `SimpleCriterionTrigger` 의 add/remove/trigger Paper 몸통이 산다(플러그인 트리거의 리스너는 Paper 그대로 돈다).
- `stopListening`: 등록된 트리거마다 `removePlayerListeners`(Paper 몸통) + 서버 리스너 떼기. `reload(manager)`: 떼고 서버가 저장 파일을 지금 과제 표로 다시 읽는다(인자는 쓰지 않음).
- 결과: 몸통 복사 21557 → 21587(+30), 채움 회귀 0.

## Paper 와 다른 점
- `criterionData` 는 비어서 시작한다: 바닐라 과제의 리스너는 서버가 들고 트리거 연결 줄이 서버로 바로 보낸다.
- 진행 객체 `grantProgress`·`revokeProgress` 는 서버 award·revoke(보상·알림 포함)로 간다 — 진행 객체만 바꾸는 길이 서버에 없다. `update` 는 아무 일도 안 한다(서버 정의가 정함).
  `getCriterion` 은 그때 시각을 든 새 CriterionProgress.
- 월드 밖 플레이어(플러그인이 만든 가짜 `ServerPlayer`): 서버 발전 과제가 없어 award·revoke 가 거짓, 진행은 빈 진행, 트리거는 아무 일도 안 한다(Paper 는 저장 안 되는 메모리 진행).
- 등록되지 않은 트리거 객체(플러그인이 `new` 만 한 것)는 아무 일도 안 한다(바닐라도 리스너가 없으니 같다).
- `PlayerList.getPlayerAdvancements`·`MinecraftServer.getAdvancements`(ServerAdvancementManager)는 아직 별도 뿌리(수명주기 다리와 겹침).

## 시험
`o3/AdvancementsShellTest`(전체 껍데기): 바닐라 데이터팩을 싣고 접속 → 리다이렉트·`getAdvancements` 같은 객체, award/revoke 왕복,
consume_item(사과만 받은 balanced_diet), changed_dimension(끝 → end/root, 지옥 → enter_the_nether), slept_in_bed, region 안 tame_animal, 진행 객체(같은 객체·살아 있음·글·비율·날짜·toString), 리스너 떼기 뒤 트리거 안 먹음·다시 읽기 뒤 다시 먹음.
