# region 스레드 빌림·빌려 주기 함정 (2026-12-05)

- 빌린 region 을 틱 끝까지 쥐면, 같은 틱의 다음 작업이 그 region 의 진행(작업·장벽)을 기다릴 때 멈춘다 → 빌림 구간은 `Region.runTask` 작업 하나 끝에 닫는다.
- `getThreadInfo(…, lockedSynchronizers=true)` 는 JVM 이 힙 전체를 훑어 AQS 주인을 찾는다 — 큰 힙·부하에서 한 번에 1초를 넘겼다(전체 시험에서 한도 초과). 모니터만 잰다.
  (AQS 를 재면 전역 스레드는 늘 `ThreadPoolExecutor$Worker` 를 쥐고 있어 그것도 빼야 했다.)
- 스레드 정보는 Regionizer 잠금 안에서 재지 않는다(재는 동안 그 차원 워커가 다 선다). 기다리는 쪽 모두가 아니라 넘겨받으려는 쪽만, 서로 만질 때만 잰다.
- `waitsOnLockOf(other, me)` 를 Regionizer 잠금을 쥔 채 보면, 그 잠금을 잠깐 기다리는(1ms 폴링으로 늘 겨루는) 스레드를 서로 기다림으로 오판한다 — 잠금을 놓고, 두 번 연달아 맞을 때만.
- 반복 시험(`@RepeatedTest(15)`)으로만 드러났다: 한 번 통과로 끝내지 말 것.
