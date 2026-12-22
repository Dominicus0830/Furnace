# 주 스레드 코드가 바쁜 region 을 기다리는 한도 1초 → 틱이 끝날 때까지 (기록, 2026-12-22)

- 바뀐 기본값: Bukkit 동기 작업·명령·이벤트(옛 "주 스레드" 코드)가 다른 region 을 만질 때, 그 region 의 틱이 1초를 넘으면 포기하고 플러그인에 예외를 주던 것을
  **틱이 끝날 때까지 기다려 성공**하게 바꿨다. Paper 에서는 같은 코드가 늘 성공한다(주 스레드가 그 틱을 몸소 돌리므로). 2026-11-08 기록(`2026-11-08-legacy-sync-region-access.md`)의 1초는 이제 region 스레드끼리만 쓴다.
- 예: ItemsAdder 가 접속 직후 청크를 읽는 작업 70건이 예외로 죽던 것이 0건이 됐다.
- 서로 기다리는 경우는 예전처럼 곧바로 포기한다. 알아챌 수 없는 경우를 위한 안전망 60초(`-Dfurnace.primaryBorrowWaitMillis`).
- 근거: 도미니코의 "Paper 가 실패하는 것도 안전하면 성공시키기" 선호(2026-12-05 동기 이벤트 결정)와 프로젝트 목표. 할 일 없음(기록용). 되돌리려면 `-Dfurnace.primaryBorrowWaitMillis=1000`.
- 설계: `docs/roadmap/primary-sync-chunk-reads-2026-12-22.md`.
