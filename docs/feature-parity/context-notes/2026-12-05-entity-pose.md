# 엔티티 자세: Paper setPose·fixedPose·EntityPoseChangeEvent (2026-12-05)

- 서버 `Entity.setPose` 는 Paper 와 같다: `fixedPose` 면 그대로, 같은 자세면 아무것도 안 하고, 아니면 EntityPoseChangeEvent(취소 없음, 엔티티는 바뀌기 전 자세) 뒤 바꾼다.
  구조물 생성 중 몹(DetachedMobLevel = Paper `generation`)은 이벤트가 없다. `fixedPose` 는 저장하지 않는다(Paper 와 같다).
- 이어진 곳: API `Entity#setPose(pose, fixed)`·`fixedPose()`, `EntityState#pose/setPose/fixedPose`(소유 스레드 동기판), Bukkit `Entity#getPose/setPose/hasFixedPose`·`org.bukkit.entity.Pose`·
  `EntityPoseChangeEvent` 다리, NMS `Entity#setPose`(손)·`fixedPose`(=> server).
- 플레이어 차이(그대로 둠): 서버 플레이어 자세는 매 틱 계산식이라 고정 = 보이는 자세 고정(poseOverride — 판정 상자·자기 화면은 그대로), 고정 안 함 = 고정 풀기.
  플레이어 자세 계산 바뀜에는 아직 EntityPoseChangeEvent 를 내지 않는다. NMS 로 접속한 플레이어의 setPose·fixedPose 는 UnsupportedNmsCall.
- 함정: 호환 단위 시험은 일반 shim(껍데기 없음)으로 컴파일된다 — 몸통 복사로만 살아 있는 `getPose` 는 시험 코드에 없다(자세 칸 접근자로 읽는다).
  Bukkit 처리기를 HandlerList.register 로만 붙이면 서버→Bukkit 다리가 구독하지 않는다(서버 이벤트 구독으로 보고, 다리는 EventBridgeTest·RecorderPlugin).
