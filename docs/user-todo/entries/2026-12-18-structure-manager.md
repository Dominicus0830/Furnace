# 2026-12-18 Bukkit 구조물 관리자(getStructureManager) — Paper 와 다른 점

결정할 것은 없다(알림). Paper 와 같은 몸통으로 옮겼고, Furnace 구조 때문에 남는 차이만 적는다.

1. **청크를 동기로 불러오지 않는다.** Paper 의 `Structure#place`·`fill` 은 영역 청크가 안 올라와 있으면 그 자리에서 불러온다.
   Furnace 는 동기 불러오기가 없어(블록 쓰기와 같다) `IllegalStateException`("… is not loaded") 을 던진다.
   예: 플레이어에게서 먼 곳에 구조물을 놓으려면 먼저 `World#getChunkAtAsync` 로 올리거나 청크 티켓을 건다.
2. **영역이 한 region 이어야 한다.** 올라와 있는 청크라도 서로 떨어진 두 region 에 걸치면 `IllegalStateException`. 사이 청크를 올리면 합쳐진다.
3. **한 번에 놓는 크기 상한 19×19 청크**(/place template 와 같은 상한). Paper 는 상한이 없다.
4. **변형기(BlockTransformer)의 `TransformationState#getWorld()`** 는 그 칸의 블록 상태만 담고 블록 엔티티 내용(상자 안 아이템 등)은 비어 있다.
   생성 중 영역에서 블록 엔티티를 읽는 길이 아직 없다(기존 T-218, LimitedRegion#getBlockState 와 같은 한계). 변형기가 있으면 원점 청크 둘레 ±2 청크도 올라와 있어야 한다.
5. 주 스레드(전역)에서 부르면 Furnace 의 빌림 구간으로 그 region 을 잠깐 빌려 곧바로 한다. 비동기 스레드에서 부르면 `ThreadOwnershipException`.

안 하면? 위 경우 플러그인이 예외를 받는다. 흔한 쓰임(플레이어 근처에 놓기·저장)은 그대로 된다.
