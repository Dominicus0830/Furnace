# 허공에 만든 지옥문이 비어 있던 버그 (2026-12-27)

- **증상:** 네더 쪽에 문을 놓을 땅이 없으면 바닐라처럼 y 70 에 발판과 틀을 만드는데, 안의 지옥문 6칸이 없었다. 도착한 사람은 돌아갈 문이 없는 틀 안에 서 있었다.
- **까닭:** 놓을 칸을 `LinkedHashMap` 에 모아 한꺼번에 적용한다. 발판을 깔 때 같은 칸에 공기를 먼저 적어 두어, 문이 그 앞자리를 물려받아 틀보다 먼저 놓였다. 뒤이은 흑요석의 이웃 갱신이 아직 틀이 덜 된 문을 지웠다.
- **고침:** 같은 칸을 다시 놓으면 맨 뒤로 보낸다(`PortalForcer.putLast`). 호환 계층의 `BlockStateListPopulator.setBlock` 도 먼저 지우고 넣는다.
- **찾은 길:** `NetherTravelShellTest` 가 네더 시드가 무작위라 가끔만 떨어졌다(PR 1747 의 vanilla-gates, 월드 made2). 시험은 `PortalCancelTest.portalOnFloatingPlatformKeepsItsPortalBlocks`.
- 1.21.x 도 같은 코드일 수 있다(고치지 않음).
