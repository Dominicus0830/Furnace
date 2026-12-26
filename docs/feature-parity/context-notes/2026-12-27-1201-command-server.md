# 1.20.1 명령·서버 묶음 (2026-12-27)

장부 1,346줄(net/minecraft/commands, server, server/commands·packs·dedicated, world/scores·flag·phys)을 1.20.1 바닐라와 견줬다.

## 고친 차이
- 선택자 `@n`·메시지 256자 제한은 1.20.5 부터라 뺐다. 선택자 권한은 읽을 때가 아니라 찾을 때 본다.
- 제안은 `_` 로만 나눠 맞춘다(`.` 아님). `/setworldspawn` 은 오버월드 밖에서도 된다(Paper: 그 월드 스폰만).
- 죽거나 지워진 엔티티를 팀·점수에서 뺀다(바닐라 `onDestroyed`). 서버가 부른 적이 없었다 — **1.21.x 에도 같은 버그**(안 고침).
- `trade_rebalance` 기능 팩은 1.20.2 부터라 뺐다. 기능 팩은 `/datapack disable` 로 끌 수 있다(1.20.1 에는 거절이 없다).

- `/place jigsaw` 는 안 올라온 청크도 읽어 가며 놓는다(`World.withLoadedArea`: 올리고, 한 region 것이 되면 거기서 돌린다). 명령이 바닐라처럼 청크를 읽어야 하면 이것을 쓴다.

## 남긴 차이
- 호환 계층 `net/minecraft/world/flag/FeatureFlags` shim 에는 `TRADE_REBALANCE` 가 남아 있다(내부 이름 묶음 몫).

## 시험 함정
- `@BeforeAll` 로 만든 서버는 첫 시험 뒤 IO 풀이 닫혀(IoPoolDrainExtension) 새 청크를 못 만든다. 새 청크가 필요한 시험은 시험 안에서 서버를 만든다.
