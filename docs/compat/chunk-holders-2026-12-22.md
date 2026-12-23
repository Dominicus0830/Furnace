# 청크 스케줄러·청크 자리·거리 관리자 (2026-12-22)

Paper(Moonrise)의 `ChunkTaskScheduler`·`ChunkHolderManager`·`NewChunkHolder` 와 바닐라 `DistanceManager`·`GenerationChunkHolder` 를 서버 청크에 잇는다.
이 셋에 막혀 있던 몸통(청크 자리 조회, 티켓, 관심 지점 묶음, 포털 찾기 등)은 Paper 것을 그대로 복사해 쓴다.

## 정한 것

| 무엇 | 어떻게 |
|---|---|
| 자리(`NewChunkHolder`·`ChunkHolder`) | 물을 때마다 만드는 보기. 값은 서버 청크에서 읽는다. 서버에 올라온 청크는 늘 다 만든 청크라 생성 중 단계가 없다. |
| 티켓 수준 | 청크 단계에서 거꾸로 낸다: 다 불러옴 33, 블록 틱 32, 엔티티 틱 31. |
| 티켓 걸기·풀기 | 이미 있는 `NmsTickets`(Furnace 청크 티켓, 거는 플러그인이 주인). `DistanceManager` 의 메서드는 Paper 몸통이 `ChunkHolderManager` 를 부른다. |
| 불러오기 | 이미 있는 `NmsChunkLoads`. 올라온 청크는 늘 그 청크의 주인 스레드에서 넘긴다. |
| 이 청크를 받은 플레이어 | 서버가 접속마다 가진 보낸 청크 목록. 전에는 시야 거리로 어림했다. 월드의 청크 구독이 답하므로 아무 스레드에서나 묻고 기다리지 않는다(`Player#hasSentChunk`). |
| 관심 지점 묶음(`PoiChunk`) | 만들 때의 사본. 구역에 쓴 것은 바뀔 때마다 그 차이만 서버로 옮긴다. 안 올라온 청크는 `poi/` 저장을 읽고, 바꾸면 거기에 쓴다. |
| 자연 스폰 둘레 | 접속 중인 플레이어로 그때그때 센다(반경 8, 관전자는 게임 규칙을 따른다). |

## 일부러 하지 않는 것

- `tick`·`processUnloads`·`autoSave`·`processTicketUpdates` 는 할 일이 없다. 서버가 스스로 올리고 내리고 저장한다.
- 우선순위는 값만 검사한다(이미 있는 `ChunkSystem` 과 같다).
- 접속하지 않은 플레이어 객체를 자연 스폰 둘레에 넣는 것은 거절한다(`UnsupportedNmsCall`).
- 작업 줄·잠금·작업자(`workers`, `schedulingLockArea` 등)는 두지 않는다. 서버의 것과 달라 이어도 뜻이 없다.

## Paper 와 다른 점

- 플레이어 시야나 스폰 때문에 올라온 청크에는 티켓이 보이지 않는다. 티켓 문구는 `no_ticket` 이다.
- 불러오는 중인 자리는 주지 않는다.
- 플러그인이 구역(`PoiSection`)을 오래 쥐고 있으면 그 사이 서버가 바꾼 값은 보이지 않는다.
