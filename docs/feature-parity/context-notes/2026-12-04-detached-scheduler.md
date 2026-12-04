# 월드 밖 NMS 엔티티의 스케줄러 · readNbt/editNbt (2026-12-04)

## 스케줄러 — Paper 규칙(`io.papermc.paper.threadedregions.EntityScheduler` 바이트코드 확인)
- 작업은 엔티티 틱 수(`tickCount`)로 센다. `executeTick` 이 엔티티가 틱을 돌 때만 불리므로 **월드 밖 엔티티는 예약만 되고 돌지 않는다**. 넣으면 그 엔티티의 첫 틱부터 돈다(지연은 넣은 때부터).
- `retire()` 는 엔티티가 서버에서 영영 사라질 때(`setRemoved`, 플레이어·차원 이동 제외) 불린다. 남은 작업의 `retired` 콜백을 **부른 스레드에서 바로** 부르고, 그 뒤 예약은 거절(`execute` 거짓, `run*` null)이다. 넣지 않고 지운 엔티티도 `setRemoved` 를 타므로 retire 된다.

## 구현 (`DeferredEntityTasks`)
- 넣기 전 예약은 엔티티별 대기열에 쌓고(`CompatPaperSchedulers.EntityImpl` 이 아직 월드에 없는 핸들이면 그리로), 넣기가 끝나면(`Detached.endAdd(true)`) 서버 엔티티의 스케줄러로 넘긴다. 취소한 것은 넘기지 않는다. 넘기기 전 `cancel()`·`isCancelled`·`state` 는 대기열의 손잡이가, 넘긴 뒤는 서버 작업이 답한다.
- 지운 엔티티(`discard`·`remove`·이벤트 취소로 버려짐·`DetachedEntityHandle` 의 remove)는 `retireTasks()` 가 retired 콜백을 한 번만 부른다. 콜백 예외는 기록만 한다.
- 서버 변경 없음.

## readNbt / editNbt
Furnace API(`Entity#readNbt`·`editNbt`)이고 Paper(Bukkit) 쪽에는 월드 밖 엔티티에 대응하는 호출이 없다. NMS 쪽 `Entity#save`·`load` 는 이미 월드 밖에서 된다(2026-12-04-detached-nbt-pdc.md). 호환 계층 코드는 이 API 메서드를 월드 밖 핸들에 부르지 않으므로 그대로 분명한 오류로 둔다.
