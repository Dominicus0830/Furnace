# 불에 타 죽은 동물의 고기 (furnace_smelt 전리품 함수)

- 증상: 불이 붙은 채 죽은 돼지·소·닭·양·대구가 익은 고기 대신 날고기를 떨어뜨리고, 콘솔에 "Couldn't smelt … no smelting recipe" 경고가 찍혔다. 제련 결과를 쓰는 데이터팩 전리품 표도 같았다.
- 원인: `LootWorld.smeltingResult` 의 기본값이 null 인데 서버(`ServerCore.lootWorldFor`)가 재정의하지 않아 `minecraft:furnace_smelt` 가 늘 "조합법 없음"으로 끝났다.
- 고침: 화로와 같은 조회(`RecipeManager.findCooking("minecraft:smelting", …)`)에 연결했다. 바닐라 `SmeltItemFunction` 처럼 결과 아이템의 컴포넌트를 살리고 개수는 원래 스택 것을 쓴다(그래서 아이템 id 가 아니라 스택을 주고받게 바꿈).
- 확인: 평지 서버에서 동물을 불붙여 죽인 뒤 떨어진 아이템을 `/execute if entity` 로 셈. 다섯 종류 모두 바닐라 1.21.1 과 같음(익은 것만 있음), 경고 0줄.
- 함정: `server.properties` 의 `spawn-animals=false` 이면 바닐라는 이미 있는 동물도 바로 지운다. 바닐라와 견줄 때 켜 둘 것(안 그러면 소환한 동물이 떨구지도 않고 사라진다).
