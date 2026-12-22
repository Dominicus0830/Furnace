# 전리품 표 API (`Furnace#lootTables()`)

- `roll`·`fill`: 데이터 팩 표 굴리기·상자 채우기(바닐라 난수 순서).
- `register(plugin, "ns:path", json)`: 표를 코드로 만들거나 덮는다. JSON 은 데이터 팩 `loot_table` 파일과 같은 모양.
- `modify(plugin, "ns:path", json -> 새 json)`: 있는 표를 고친다. `/reload` 때 다시 부르므로 순수 함수여야 한다.
- `unregister(plugin, "ns:path")`: 그 플러그인 몫을 되돌린다. 플러그인이 꺼지면 모두 되돌린다.
- 여러 플러그인이 같은 표를 건드리면 건 차례대로 겹친다(`register` 는 앞 내용을 덮는다).
- 몹 드롭·블록 드롭·상자·`/loot` 가 그 표를 찾을 때 바뀐 내용을 본다. 아무것도 걸지 않으면 데이터 팩 그대로다.
