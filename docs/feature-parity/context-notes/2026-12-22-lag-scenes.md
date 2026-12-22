# 렉 많은 장면 줄이기 (2026-12-22)

원인·결과 표·함정은 `docs/roadmap/lag-scenes-2026-12-22.md` 에 있다. 벤치는 `LagSceneBench`(furnace-server/src/bench): 장면을 `이름[:종류]:수[:너비]` 로 주고 `-Dfurnace.bench.hash=true` 면 끝에 빛·블록·엔티티·난수 해시를 찍는다. 고치기 전·뒤를 견줄 때는 틱 수를 고정하고 시간 한도(capSec)에 걸리지 않게 한다.
