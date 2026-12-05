# 블록 변화 이벤트 공장 — NMS 블록 몸통이 부르는 Paper CraftEventFactory (2026-12-05)

## 무엇
- 손 `CraftEventFactory` 에 Paper 몸통 그대로: callEntityChangeBlockEvent(2), callBlockFadeEvent, handleBlockSpreadEvent(2, sourceBlockOverride 포함),
  handleBlockGrowEvent(2), handleBlockFormEvent(엔티티 없는 2), callRedstoneChange, callBlockIgniteEvent(칸·엔티티·원인 3).
  몸통 복사(CraftBukkit 은 범위 밖)로는 못 채우는 자리라 손으로 옮겼고, 이걸 부르는 NMS 블록 메서드가 Paper 몸통으로 복사된다(+82).
- 손 `CraftBlockStates`: getBlockState(LevelAccessor, BlockPos[, flag])·getBlockState(Block). 사본은 CraftBlock.getState 와 같고 플래그만 더 든다.
  서버 월드(Level)만 — 월드 생성 영역은 CraftBlock.at 처럼 UnsupportedNmsCall.
- 시험 `NmsBlockChangeEventsTest`: 자람·생김·퍼짐은 취소 안 됐을 때만 서버 칸이 바뀜, 사라짐·레드스톤·불붙음·엔티티 칸 바꿈은 이벤트만.

## 함정
- 손 클래스 안의 열거형 switch 는 합성 `$1` 클래스를 만든다 → Paper 의 같은 이름 익명 클래스(`CraftEventFactory$1`, Guava Function)와 겹쳐
  서명 관문 "type-missing" 새 차이. Paper 이름이 이미 쓰는 `$숫자` 가 있는 클래스에서는 enum switch 대신 if 로.
- 남은 것: EntityBlockFormEvent·MoistureChangeEvent·BellRingEvent·TNTPrimeEvent 는 호환 API 에 클래스가 없어 그 공장 메서드는 아직 던진다.
  getBlockState(LevelReader, BlockPos, BlockState, CompoundTag)(구조물 놓기용, 뿌리 23)도 아직.
