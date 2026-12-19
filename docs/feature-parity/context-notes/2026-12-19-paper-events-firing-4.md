# Paper 이벤트 발사 다리 4부 (2026-12-19)

## PlayerBedFailEnterEvent
- Paper `BedBlock.useWithoutItem` 는 바닐라와 순서가 다르다(javap): 머리 칸으로 고른 뒤 **사용 중이면** `!canSetSpawn` 일 때만 폭발, 아니면 마을 사람 깨우기·occupied 메시지. **사용 중이 아니면** (차원과 상관없이) `startSleepInBed` 를 부르고(PlayerBedEnterEvent 가 NOT_POSSIBLE_HERE 로 먼저 불린다) 문제가 있으면 `PlayerBedFailEnterEvent(플레이어, FailReason[문제 순번], 침대 칸, willExplode=!bedWorks, 문제 메시지)`. 취소면 끝, willExplode 면 explodeBed, 아니면 이벤트 메시지를 액션바로(문제 메시지가 있었을 때만). FailReason 순서는 BedSleepingProblem 과 같다.
- Furnace 는 바닐라대로 `!canSetSpawn` 이면 바로 터뜨렸다 → Paper 순서로 고침(`BedBlock.useWithoutItem`, 폭발 코드는 `explodeBed` 로 뺌). 네더·엔드에서 안 쓰는 침대는 PlayerBedEnterEvent → FailEnter(willExplode 기본 true) → 폭발 순.
