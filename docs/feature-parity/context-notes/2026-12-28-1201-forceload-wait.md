## 2026-12-28 /forceload 가 청크를 기다리지 않던 것 (forceload-wait, 1.20.1)

650명 비교 시험(regions5)의 3판 중 2판에서 봇이 받은 블록 변경이 초당 약 3,000(나머지 26,568, Paper 약 27,000)이라 "옵저버 시계가 멈추나"를 봤다.
시계는 멈추지 않는다. **마을이 덜 지어졌다.**

- 바닐라 `ServerLevel.setChunkForced` 는 새로 붙잡은 청크를 그 자리에서 `getChunk` 로 올린다. 그래서 `/forceload add` 바로 다음의 `/fill`·`/setblock` 이 늘 닿는다.
  Furnace 는 불러오기만 걸고 끝나, 다음 명령이 "That position is not loaded" 로 실패했다. 함수 안의 실패는 콘솔에 안 나온다(바닐라도 같다).
- 클라우드 재현(봇 33명, 마을 5곳, 고치기 전 17f6ac664): 3판 모두 바닥·시계가 빠졌고(시계가 선 마을 3·0·0곳) 주민 30마리 중 17마리가 떨어져 죽었다.
  데스크탑 기록 3판의 죽은 주민 수도 모두 17, Paper 는 0 이다.
- 고친 뒤 2판: 다섯 마을 모두 바닥·시계가 있고 죽은 주민 0. 옵저버는 25초에 83주기(6틱에 한 번) 돌았다 — 쉬지 않는다.

고친 것:
- `/forceload add` 는 청크가 모두 올라오고 한 region 것이 될 때까지 명령 컨텍스트를 멈춘다(`World.whenAreaTogether`). 전역 스레드는 막지 않는다. 못 올리면 예전처럼 끝난다.
- Bukkit `World#setChunkForceLoaded` 도 주 스레드 구간에서는 올린 뒤 돌아온다. region 스레드에서 부르면 예전처럼 걸기만 한다(자기 region 의 로드를 기다리면 스스로 막는다).
- `tools/bench-compare` 의 towns·planet 은 함수 뒤에 바닥·시계가 있는지 보고, 없으면 그 판을 실패로 남긴다.

견주지 말 것: 2026-12-28 까지 잰 Furnace 의 towns·towns350·regions5·planet 값. 마을이 덜 지어져 Furnace 쪽 일이 가벼웠을 수 있다(러너 판은 확인 못 함).
city·redstone·hoppers 같은 평지 장면은 forceload 뒤 봇이 들어오고 몇 초를 기다린 다음 짓는다 — 같은 틈이 있지만 겪었다는 증거는 없다.

1.21.1 기준 브랜치의 `setChunkForced` 도 같은 모양이라 같은 버그가 있다(코드로만 확인, 안 고침). 1.21.3·1.21.4 는 보지 않았다.
